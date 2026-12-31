package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.channeluploads.ChannelUploadsFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A playlist's or channel's videos in a grid, with a name on top.
 */
public class FlexUploadsFragment extends ChannelUploadsFragment {
    private static final int HEADER_DP = 138;
    private static final int MENU_CLOSE_MS = 400;
    private FlexHeaderView mHeader;
    private FlexPage mPage;
    private TextView mHome;
    private TextView mRearrange;
    private TextView mClean;
    private TextView mChoose;
    private FlexMover mMover;
    private FlexCleaner mCleaner;
    /** How often each video is in the playlist, and the pages that were counted */
    private final Map<String, Integer> mCopies = new LinkedHashMap<>();
    private final Set<MediaGroup> mCounted = Collections.newSetFromMap(new IdentityHashMap<>());
    /** The playlist that's being shown, if it's the person's own */
    private String mOwnId;
    private String mAskedId;
    private boolean mCanAdd;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View grid = super.onCreateView(inflater, container, savedInstanceState);
        mHeader = new FlexHeaderView(requireContext(), false);
        mHome = mHeader.addButton(R.string.flex_add_home, this::toggleHome);
        mRearrange = mHeader.addButton(R.string.flex_rearrange, () -> mMover.setOn(!mMover.isOn()));
        mClean = mHeader.addButton(R.string.flex_clean, () -> mCleaner.setOn(!mCleaner.isOn()));
        mChoose = mHeader.addButton(R.string.flex_clean_choose, () -> mCleaner.showActions());
        mPage = new FlexPage(requireContext(), mHeader, FlexUi.dp(requireContext(), HEADER_DP), grid, this::isOnTop);
        GridHost host = new GridHost();
        mMover = new FlexMover(mPage, host);
        mCleaner = new FlexCleaner(mPage, host);
        mPage.setKeys(event -> mMover.onKey(event) || mCleaner.onKey(event));
        mAskedId = null;
        mOwnId = null;
        showButtons();
        return mPage;
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        showHeader(null);
    }

    private boolean isOnTop() {
        int position = mMover != null && mMover.isHolding() ? mMover.getHeldPosition() : getPosition();
        return getBrowseGrid() == null || position < Math.max(1, getGridPresenter().getNumberOfColumns());
    }

    @Override
    public void clear() {
        if (mMover != null) {
            mMover.reset();
            mCleaner.reset();
        }
        mCopies.clear();
        mCounted.clear();
        super.clear();
        if (mPage != null) {
            mPage.slide(false);
            mHeader.setArt(null, null);
            showHeader(null);
        }
    }

    @Override
    public void update(VideoGroup group) {
        if (mMover != null && group != null && group.getAction() == VideoGroup.ACTION_REPLACE) {
            mMover.reset();
            mCleaner.reset();
            mCopies.clear();
            mCounted.clear();
        }
        countCopies(group);
        super.update(group);
        if (mMover != null && group != null && group.getAction() != VideoGroup.ACTION_SYNC) {
            findOwner();
        }
        if (mHeader != null && group != null && group.getAction() != VideoGroup.ACTION_SYNC) {
            showHeader(group);
        }
    }

    private void showHeader(VideoGroup group) {
        Video channel = ChannelUploadsPresenter.instance(getContext()).getChannel();
        String title = channel != null && FlexOwnRows.title(channel) != null ? FlexOwnRows.title(channel) : group != null ? group.getTitle() : null;
        mHeader.setTitle(title);
        if (group != null && group.getVideos() != null && !group.getVideos().isEmpty()) {
            Video first = group.getVideos().get(0);
            mHeader.setArt(first.hasVideo() ? "https://i.ytimg.com/vi/" + first.videoId + "/hq720.jpg" : first.getCardImageUrl(),
                    first.getCardImageUrl());
        }
        showTotal();
        mCanAdd = channel != null && (channel.hasPlaylist() || channel.hasChannel() || channel.hasReloadPageKey());
        showButtons();
        if (mCanAdd) {
            mHome.setText(FlexOwnRows.isOnHome(requireContext(), channel) ? R.string.flex_remove_home : R.string.flex_add_home);
        }
    }

    private void toggleHome() {
        Video channel = ChannelUploadsPresenter.instance(getContext()).getChannel();
        if (channel != null) {
            boolean on = FlexOwnRows.toggle(requireContext(), channel);
            mHome.setText(on ? R.string.flex_remove_home : R.string.flex_add_home);
        }
    }

    // region Rearranging

    /** Only the person's own playlists can be changed */
    private void findOwner() {
        String playlistId = null;
        String videoId = null;
        List<Video> videos = ((VideoGroupObjectAdapter) getAdapter()).getAll();
        for (Video video : videos) {
            if (video.videoId != null && video.getPlaylistId() != null) {
                playlistId = video.getPlaylistId();
                videoId = video.videoId;
                break;
            }
        }
        if (playlistId == null || videos.size() < 2) {
            mAskedId = null;
            mOwnId = null;
            showButtons();
        } else if (!playlistId.equals(mAskedId)) {
            mAskedId = playlistId;
            mOwnId = null;
            showButtons();
            String asked = playlistId;
            FlexPlaylistOrder.canChange(playlistId, videoId, can -> {
                if (can && asked.equals(mAskedId) && mPage != null) {
                    mOwnId = asked;
                    showButtons();
                }
            });
        }
    }

    private void showButtons() {
        boolean cleaning = mCleaner.isOn();
        show(mHome, mCanAdd && !cleaning);
        show(mRearrange, mOwnId != null && !cleaning);
        mRearrange.setText(mMover.isOn() ? R.string.flex_move_done : R.string.flex_rearrange);
        show(mClean, mOwnId != null && !mMover.isOn());
        mClean.setText(cleaning ? R.string.flex_clean_done : R.string.flex_clean);
        show(mChoose, cleaning);
    }

    private static void show(View view, boolean show) {
        view.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** From what YouTube sent, as SmartTube leaves out doubles */
    private void countCopies(VideoGroup group) {
        MediaGroup page = group != null ? group.getMediaGroup() : null;
        if (page == null || page.getMediaItems() == null || !mCounted.add(page)) {
            return;
        }
        for (MediaItem item : page.getMediaItems()) {
            if (item != null && item.getVideoId() != null) {
                Integer count = mCopies.get(item.getVideoId());
                mCopies.put(item.getVideoId(), count == null ? 1 : count + 1);
            }
        }
    }

    /** How many videos and how long, for playlists */
    private void showTotal() {
        List<Video> videos = ((VideoGroupObjectAdapter) getAdapter()).getAll();
        long length = 0;
        for (Video video : videos) {
            length += Math.max(0, FlexTime.lengthMs(video));
        }
        if (videos.isEmpty() || videos.get(0).getPlaylistId() == null || length == 0) {
            mHeader.setDetails(null);
            return;
        }
        String more = isComplete() ? "" : "+";
        String count = getResources().getQuantityString(R.plurals.flex_videos_more, videos.size(), videos.size() + more);
        mHeader.setDetails(count + " \u2022 " + FlexTime.format(requireContext(), length) + more);
    }

    private boolean isComplete() {
        List<Video> videos = ((VideoGroupObjectAdapter) getAdapter()).getAll();
        VideoGroup group = videos.isEmpty() ? null : videos.get(videos.size() - 1).getGroup();
        return group == null || group.getNextPageKey() == null;
    }

    /** SmartTube's menu for a video, and in the person's own playlists also what it takes to move it */
    @Override
    protected VideoGroupPresenter getMainPresenter() {
        VideoGroupPresenter presenter = super.getMainPresenter();
        return new VideoGroupPresenter() {
            @Override
            public void onVideoItemSelected(Video item) {
                presenter.onVideoItemSelected(item);
            }

            @Override
            public void onVideoItemClicked(Video item) {
                presenter.onVideoItemClicked(item);
            }

            @Override
            public void onVideoItemLongClicked(Video item) {
                if (mOwnId != null && mMover != null && !mCleaner.isOn()) {
                    addToMenu(R.string.flex_move, () -> mMover.moveOne(item));
                    if (((VideoGroupObjectAdapter) getAdapter()).indexOf(item) > 0) {
                        addToMenu(R.string.flex_move_top, () -> mMover.moveToTop(item));
                    }
                }
                presenter.onVideoItemLongClicked(item);
            }

            @Override
            public void onScrollEnd(Video item) {
                presenter.onScrollEnd(item);
            }

            @Override
            public boolean hasPendingActions() {
                return presenter.hasPendingActions();
            }
        };
    }

    private void addToMenu(int nameResId, Runnable action) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
        dialog.appendSingleButton(UiOptionItem.from(getString(nameResId), option -> {
            dialog.closeDialog();
            mPage.postDelayed(() -> { // once this page is back in front
                if (mPage != null && mOwnId != null) {
                    action.run();
                }
            }, MENU_CLOSE_MS);
        }));
    }

    private class GridHost implements FlexCleaner.Host {
        @Override
        public VerticalGridView getGrid() {
            return getBrowseGrid();
        }

        @Override
        public VideoGroupObjectAdapter getVideos() {
            return (VideoGroupObjectAdapter) getAdapter();
        }

        @Override
        public int getColumns() {
            return Math.max(1, getGridPresenter().getNumberOfColumns());
        }

        @Override
        public String getPlaylistId() {
            return mOwnId;
        }

        @Override
        public void loadMore() {
            ChannelUploadsPresenter presenter = ChannelUploadsPresenter.instance(getContext());
            if (!presenter.hasPendingActions() && getVideos().size() > 0) {
                presenter.onScrollEnd((Video) getVideos().get(getVideos().size() - 1));
            }
        }

        @Override
        public void reload() {
            int position = getPosition();
            ChannelUploadsPresenter.instance(getContext()).refresh();
            setPosition(position);
        }

        @Override
        public String getName() {
            Video channel = ChannelUploadsPresenter.instance(getContext()).getChannel();
            String name = channel != null ? FlexOwnRows.title(channel) : null;
            return name != null ? name : getString(R.string.flex_pick_playlist);
        }

        @Override
        public boolean isComplete() {
            return FlexUploadsFragment.this.isComplete();
        }

        @Override
        public Map<String, Integer> getCopies() {
            return mCopies;
        }

        @Override
        public void onRemoved(List<Video> videos) {
            for (Video video : videos) {
                mCopies.remove(video.videoId);
            }
            VideoGroup removed = VideoGroup.from(new ArrayList<>(videos));
            removed.setAction(VideoGroup.ACTION_REMOVE);
            FlexUploadsFragment.super.update(removed);
            showTotal();
            if (getVideos().size() == 0) {
                mOwnId = null;
                mCleaner.setOn(false);
                mHeader.requestFocus();
            }
        }

        @Override
        public void onChanged() {
            if (mPage != null) {
                showButtons();
                if (getBrowseGrid() != null && getBrowseGrid().hasFocus()) {
                    mPage.slide(!isOnTop());
                }
            }
        }
    }

    // endregion

    @Override
    public void onDestroyView() {
        mMover.reset();
        mCleaner.reset();
        mMover = null;
        mCleaner = null;
        mHeader = null;
        mPage = null;
        super.onDestroyView();
    }
}
