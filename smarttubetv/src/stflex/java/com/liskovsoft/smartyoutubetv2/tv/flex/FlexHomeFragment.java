package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.FocusFinder;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.BrowseProcessorManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Home: a banner about the video in focus, then the rows picked in Customize home.<br/>
 * SmartTube's presenter delivers YouTube's home feed. The other rows are loaded here.
 */
public class FlexHomeFragment extends Fragment implements VideoSection {
    /** Rows appear in order. A slow one holds back those below it for this long at most. */
    private static final long WAIT_MS = 3_000;
    private static final int REFRESH_AFTER_MS = 30_000;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<Slot> mSlots = new ArrayList<>();
    private final Set<Integer> mShownIds = new HashSet<>();
    private final Runnable mFlushAll = this::flushAll;
    private final VideoGroupPresenter mRowsPresenter = new RowsPresenter();
    private FlexRowsFragment mRows;
    private FlexBannerView mBanner;
    private FlexNoticeView mNotice;
    private FlexRowsLoader mLoader;
    private BrowseProcessorManager mProcessor;
    private boolean mStarted;
    private boolean mWaitOver;
    private boolean mFeedDone;
    private boolean mFocusWanted;
    private boolean mBannerEnabled;
    private long mPausedAtMs;
    private BrowseSection mSection;
    private ErrorFragmentData mError;
    private static boolean sReload;

    /** The rows were changed from another screen. */
    static void reloadOnReturn() {
        sReload = true;
    }

    private static class Slot {
        final String key;
        final List<VideoGroup> waiting = new ArrayList<>();
        boolean resolved;
        int shown;
        int lastId;

        Slot(String key) {
            this.key = key;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.flex_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mBanner = view.findViewById(R.id.flex_banner);
        mBanner.setOnPlay(video -> getBrowsePresenter().onVideoItemClicked(video));
        mBanner.setOnMore(this::showMenu);
        mBanner.setSideMenu(new FlexPrefs(requireContext()).isSideMenu());

        FlexBrowseFragment browse = getBrowseFragment();
        if (browse != null) {
            mNotice = new FlexNoticeView(requireContext(), browse.getNoticeListener());
            ((ViewGroup) view).addView(mNotice);
        }

        mRows = new FlexRowsFragment();
        getChildFragmentManager().beginTransaction()
                .replace(R.id.flex_rows, mRows)
                .runOnCommit(this::flush)
                .commitAllowingStateLoss();

        placeRows();
    }

    private void placeRows() {
        mBannerEnabled = false;
        for (FlexPrefs.Row row : new FlexPrefs(requireContext()).getRows()) {
            mBannerEnabled |= row.enabled && FlexPrefs.ROW_BANNER.equals(row.key);
        }

        FlexUpdate update = mNotice != null ? FlexUpdate.getFound(requireContext()) : null;
        int noticeHeight = update != null ? FlexUi.dp(getContext(), FlexNoticeView.HEIGHT_DP) : 0;
        int gap = update != null ? FlexUi.dp(getContext(), 8) : 0;

        mBanner.setVisibility(mBannerEnabled ? View.VISIBLE : View.GONE);
        int bannerHeight = Math.max(getResources().getDimensionPixelSize(R.dimen.flex_banner_min), getBannerHeight() - noticeHeight);
        mBanner.setHeight(bannerHeight, bannerHeight < getResources().getDimensionPixelSize(R.dimen.flex_banner_two_lines));

        View rows = requireView().findViewById(R.id.flex_rows);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) rows.getLayoutParams();
        boolean side = new FlexPrefs(requireContext()).isSideMenu();
        int top = mBannerEnabled ? bannerHeight :
                getResources().getDimensionPixelSize(side ? R.dimen.flex_no_banner_side : R.dimen.flex_top_bar);
        params.topMargin = top + noticeHeight + gap;
        rows.setLayoutParams(params);

        if (mNotice != null) {
            mNotice.setVisibility(update != null ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams place = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, noticeHeight);
            int margin = getResources().getDimensionPixelSize(R.dimen.flex_margin) - FlexUi.dp(getContext(), 10);
            place.setMargins(margin, top, margin, 0);
            mNotice.setLayoutParams(place);
            if (update != null) {
                mNotice.show(update);
            }
        }
    }

    /** An update was found, or put off */
    void updateNotice() {
        if (getView() != null) {
            placeRows();
        }
    }

    private boolean hasNotice() {
        return mNotice != null && mNotice.getVisibility() == View.VISIBLE;
    }

    /**
     * Bigger cards get their room from the banner.
     */
    private int getBannerHeight() {
        int cardHeight = GridFragmentHelper.getCardDimensPx(requireContext(), R.dimen.card_width, R.dimen.card_height,
                MainUIData.instance(getContext()).getVideoGridScale()).second;
        float row = cardHeight * 1.1f + FlexUi.dp(getContext(), 136); // grown by focus, plus its title and text
        int height = (int) (getResources().getDisplayMetrics().heightPixels - row);
        return Math.max(getResources().getDimensionPixelSize(R.dimen.flex_banner_min),
                Math.min(getResources().getDimensionPixelSize(R.dimen.flex_banner), height));
    }

    VideoGroupPresenter getRowsPresenter() {
        return mRowsPresenter;
    }

    private BrowsePresenter getBrowsePresenter() {
        return BrowsePresenter.instance(getContext());
    }

    @Override
    public void update(VideoGroup group) {
        int action = group.getAction();

        if (action == VideoGroup.ACTION_REPLACE && group.getPosition() == -1) {
            start(group.getSection());
        } else if (action != VideoGroup.ACTION_APPEND) { // progress changed, video removed
            if (hasRows()) {
                mRows.update(group);
            }
        } else if (isShown(group)) { // next page of a row
            mRows.update(group);
        } else {
            addFeedRow(group);
        }
    }

    private void start(BrowseSection section) {
        clear();

        if (getContext() == null || section == null) {
            return;
        }

        mStarted = true;
        mSection = section;
        mLoader = new FlexRowsLoader(getContext(), section);
        mProcessor = new BrowseProcessorManager(getContext(), video -> getBrowsePresenter().syncItem(video));
        placeRows();

        for (FlexPrefs.Row row : new FlexPrefs(getContext()).getRows()) {
            if (row.enabled && !FlexPrefs.ROW_BANNER.equals(row.key) && FlexRowsLoader.title(getContext(), row.key) != null) {
                mSlots.add(new Slot(row.key));
            }
        }

        mHandler.postDelayed(mFlushAll, WAIT_MS);

        for (Slot slot : new ArrayList<>(mSlots)) {
            if (!isFeed(slot)) {
                mLoader.load(slot.key, row -> onRowLoaded(slot, row));
            }
        }
    }

    private static boolean isFeed(Slot slot) {
        return FlexPrefs.ROW_RECOMMENDED.equals(slot.key) || FlexPrefs.ROW_SHORTS.equals(slot.key);
    }

    private void onRowLoaded(Slot slot, VideoGroup row) {
        if (!mSlots.contains(slot)) { // home was reloaded meanwhile
            return;
        }
        if (row != null) {
            slot.waiting.add(row);
        }
        slot.resolved = true;
        flush();
    }

    private void addFeedRow(VideoGroup group) {
        String key = group.isShorts() ? FlexPrefs.ROW_SHORTS : FlexPrefs.ROW_RECOMMENDED;

        for (Slot slot : mSlots) {
            // A group that's still waiting its turn already holds its new page
            if (slot.key.equals(key) && !slot.waiting.contains(group)) {
                slot.waiting.add(group);
            }
            if (isFeed(slot)) {
                slot.resolved = true;
            }
        }
        flush();
    }

    /**
     * The home feed has ended, with or without rows.
     */
    void onFeedDone() {
        if (!mStarted || mFeedDone) {
            return;
        }

        mFeedDone = true;
        for (Slot slot : mSlots) {
            if (isFeed(slot)) {
                slot.resolved = true;
            }
        }
        flush();
    }

    private void flushAll() {
        mWaitOver = true;
        flush();
    }

    private void flush() {
        if (mRows == null || !mRows.isReady() || !mStarted) {
            return;
        }

        int position = 0;
        boolean pending = false;

        for (Slot slot : mSlots) {
            if (!slot.resolved && !mWaitOver) {
                pending = true;
                break;
            }
            pending |= !slot.resolved;

            for (VideoGroup group : slot.waiting) {
                int before = mRows.getRowCount();
                boolean fromFeed = isFeed(slot);
                group.setPosition(position + slot.shown);
                mRows.update(group);
                // SmartTube may merge a short row into the one before it
                slot.shown += mRows.getRowCount() - before;
                slot.lastId = group.getId();
                mShownIds.add(group.getId());
                if (!fromFeed) {
                    mProcessor.process(group);
                }
            }
            slot.waiting.clear();
            position += slot.shown;
        }

        if (mRows.getRowCount() > 0) {
            FlexBrowseFragment browse = getBrowseFragment();
            if (browse != null) {
                browse.showProgressBar(false);
            }
            if (mFocusWanted) { // until it worked: a reload can come first
                mHandler.post(this::focusRows);
            }
        } else if (!pending) {
            showEmpty();
        }
    }

    private void showEmpty() {
        FlexBrowseFragment browse = getBrowseFragment();
        if (browse != null) {
            browse.showProgressBar(false);
            browse.replaceWithError(mError != null ? mError :
                    YouTubeServiceManager.instance().getSignInService().isSigned() ?
                    new CategoryEmptyError(getContext(), null) : new SignInError(getContext()));
        }
    }

    private FlexBrowseFragment getBrowseFragment() {
        return getParentFragment() instanceof FlexBrowseFragment ? (FlexBrowseFragment) getParentFragment() : null;
    }

    private boolean hasRows() {
        return mRows != null && mRows.isReady();
    }

    private boolean isShown(VideoGroup group) {
        return mShownIds.contains(group.getId());
    }

    @Override
    public void clear() {
        mHandler.removeCallbacksAndMessages(null);
        if (mLoader != null) {
            mLoader.dispose();
        }
        if (mProcessor != null) {
            mProcessor.dispose();
        }
        mSlots.clear();
        mShownIds.clear();
        mError = null;
        mStarted = false;
        mWaitOver = false;
        mFeedDone = false;
        if (hasRows()) {
            mFocusWanted |= mRows.getView() != null && mRows.getView().hasFocus();
            mRows.clear();
        }
        if (mBanner != null) {
            mBanner.show(null);
        }
    }

    /**
     * Home reports itself as empty only once nothing is left to wait for.
     * Otherwise SmartTube would replace it with an error as soon as its own feed ends.
     */
    @Override
    public boolean isEmpty() {
        return !mStarted;
    }

    @Override
    public int getPosition() {
        return hasRows() ? mRows.getPosition() : -1;
    }

    @Override
    public void setPosition(int index) {
        if (hasRows()) {
            mRows.setPosition(index);
        }
    }

    @Override
    public void selectItem(Video item) {
        // NOP, same as SmartTube's rows
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mBanner != null) {
            mBanner.setActive(false);
        }
        mPausedAtMs = SystemClock.elapsedRealtime();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBanner != null) {
            mBanner.setActive(mBannerEnabled);
        }
        if (sReload) {
            sReload = false;
            if (mStarted) {
                mHandler.post(() -> getBrowsePresenter().refresh());
                return;
            }
        }
        if (mPausedAtMs > 0 && SystemClock.elapsedRealtime() - mPausedAtMs > REFRESH_AFTER_MS) {
            refreshContinue();
        }
    }

    /**
     * Back from the player: bring in what was just watched, unless that would move the row in focus.
     */
    private void refreshContinue() {
        int position = 0;

        for (Slot slot : mSlots) {
            if (FlexPrefs.ROW_CONTINUE.equals(slot.key)) {
                boolean inFocus = slot.shown > 0 && mRows.getSelectedPosition() == position;
                if (slot.resolved && !inFocus && mLoader != null && hasRows()) {
                    int index = position;
                    mLoader.load(slot.key, row -> {
                        boolean reached = slot.shown > 0 && hasRows() && mRows.getSelectedPosition() == index;
                        if (mSlots.contains(slot) && slot.waiting.isEmpty() && !reached) {
                            if (slot.shown > 0) {
                                removeRow(slot, index);
                            }
                            if (row != null) { // everything may be finished by now
                                slot.waiting.add(row);
                                flush();
                            }
                        }
                    });
                }
                return;
            }
            position += slot.shown;
        }
    }

    /**
     * SmartTube's menu for a video. In Catch me up it also offers to leave the channel out.
     */
    private void showMenu(Video item) {
        VideoGroup row = item.getGroup();
        String name = item.getAuthor();
        for (Slot slot : mSlots) {
            if (FlexPrefs.ROW_CATCH_UP.equals(slot.key) && row != null && slot.shown > 0 && slot.lastId == row.getId()
                    && item.channelId != null && name != null) {
                AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
                dialog.appendSingleButton(UiOptionItem.from(getString(R.string.flex_catch_up_leave_out, name), option -> {
                    FlexCatchUp.set(getContext(), item.channelId, name, false);
                    dialog.closeDialog();
                    removeChannel(row, item.channelId);
                }));
            }
        }
        getBrowsePresenter().onVideoItemLongClicked(item);
    }

    private void removeChannel(VideoGroup row, String channelId) {
        List<Video> videos = new ArrayList<>();
        for (Video video : row.getVideos()) {
            if (channelId.equals(video.channelId)) {
                videos.add(video);
            }
        }
        if (videos.size() == row.getVideos().size()) { // nothing left
            getBrowsePresenter().refresh();
        } else if (hasRows()) {
            VideoGroup removed = VideoGroup.from(videos);
            removed.setId(row.getId());
            removed.setAction(VideoGroup.ACTION_REMOVE);
            mRows.update(removed);
        }
    }

    private void removeRow(Slot slot, int index) {
        int before = mRows.getRowCount();
        VideoGroup removed = VideoGroup.from(mSection, index); // empty, so it only clears the old row
        removed.setId(slot.lastId);
        removed.setAction(VideoGroup.ACTION_REPLACE);
        mRows.update(removed);
        slot.shown += mRows.getRowCount() - before;
        mShownIds.remove(slot.lastId);
    }

    /**
     * Shown only if every row turns out empty.
     */
    void setError(ErrorFragmentData error) {
        mError = error;
    }

    boolean focusRows() {
        if (!hasRows() || mRows.getRowCount() == 0 || mRows.getVerticalGridView() == null) {
            mFocusWanted = true;
            return false;
        }
        mFocusWanted = false;
        return mRows.getVerticalGridView().requestFocus();
    }

    /**
     * @return the view to focus next, or null to leave home
     */
    View searchFocus(View focused, int direction) {
        boolean inBanner = mBanner != null && mBanner.hasFocus();
        boolean inNotice = hasNotice() && mNotice.hasFocus();

        if (direction == View.FOCUS_UP && !inBanner) {
            return !inNotice && hasNotice() ? mNotice.getFocusTarget() : mBannerEnabled ? mBanner.getFocusTarget() : null;
        }
        if (direction == View.FOCUS_DOWN && (inBanner || inNotice)) {
            return inBanner && hasNotice() ? mNotice.getFocusTarget()
                    : hasRows() && mRows.getRowCount() > 0 ? mRows.getVerticalGridView() : focused;
        }
        if ((inBanner || inNotice) && (direction == View.FOCUS_LEFT || direction == View.FOCUS_RIGHT)) {
            // Along the buttons first. Left of them may be the menu.
            View next = FocusFinder.getInstance().findNextFocus(inBanner ? mBanner : mNotice, focused, direction);
            return next != null ? next : direction == View.FOCUS_RIGHT ? focused : null;
        }
        return null;
    }

    /**
     * @return where focus goes from the menu: the banner is right below the top one, the rows are where the side one was left
     */
    View getMenuTarget(boolean side) {
        View banner = mBannerEnabled && mBanner != null && !side ? mBanner.getFocusTarget() : null;
        if (banner == null && !side && hasNotice()) {
            return mNotice.getFocusTarget();
        }
        return banner != null ? banner : hasRows() && mRows.getRowCount() > 0 ? mRows.getVerticalGridView() : null;
    }

    @Override
    public void onDestroyView() {
        mHandler.removeCallbacksAndMessages(null);
        if (mLoader != null) {
            mLoader.dispose();
        }
        if (mProcessor != null) {
            mProcessor.dispose();
        }
        mStarted = false;
        mBanner = null;
        mNotice = null;
        mRows = null;
        super.onDestroyView();
    }

    /**
     * Passes everything on to SmartTube, and tells the banner what's in focus.
     */
    private class RowsPresenter implements VideoGroupPresenter {
        @Override
        public void onVideoItemSelected(Video item) {
            getBrowsePresenter().onVideoItemSelected(item);
            if (mBanner != null) {
                mBanner.show(item);
            }
        }

        @Override
        public void onVideoItemClicked(Video item) {
            if (mBanner != null) {
                mBanner.stopVideo(); // the player needs the decoder
            }
            getBrowsePresenter().onVideoItemClicked(item);
        }

        @Override
        public void onVideoItemLongClicked(Video item) {
            showMenu(item);
        }

        @Override
        public void onScrollEnd(Video item) {
            VideoGroup group = item != null ? item.getGroup() : null;
            MediaGroup source = group != null ? group.getMediaGroup() : null;
            if (source != null && source.getNextPageKey() != null) { // Continue watching has no next page
                getBrowsePresenter().onScrollEnd(item);
            }
        }

        @Override
        public boolean hasPendingActions() {
            return getBrowsePresenter().hasPendingActions();
        }
    }
}
