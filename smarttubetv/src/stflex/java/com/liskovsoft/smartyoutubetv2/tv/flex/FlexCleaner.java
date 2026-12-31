package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.ColorFilter;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Ticks videos in a playlist, and then does something with all of them.
 */
class FlexCleaner {
    private static final int LOAD_MS = 500;
    private static final int LOAD_TRIES = 12;
    private static final int PANEL_CLOSE_MS = 400;
    private static final float WATCHED_MIN = 90;
    private final Host mHost;
    private final Context mContext;
    private final FlexColors mColors;
    private final FlexHintBar mBar;
    private final Set<Video> mTicked = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<View, Mark> mMarks = new WeakHashMap<>();
    private final Runnable mShowBar = this::showBar;
    private final Runnable mLoadAll = this::loadAll;
    private final Runnable mShowMarks = this::showMarks;
    private final Runnable mHold = this::onHold;
    private boolean mOn;
    private boolean mPlacing;
    private boolean mOkDown;
    private boolean mBackDown;
    private int mSaving;
    private int mLoadTries;
    private int mLoadedBefore;

    interface Host extends FlexMover.Host {
        String getName();
        /** Whether nothing more would be loaded */
        boolean isComplete();
        /** How often each video is in the playlist. SmartTube shows some of them only once. */
        Map<String, Integer> getCopies();
        void onRemoved(List<Video> videos);
    }

    private final RecyclerView.OnChildAttachStateChangeListener mAttach = new RecyclerView.OnChildAttachStateChangeListener() {
        @Override
        public void onChildViewAttachedToWindow(View view) {
            showMark(view);
        }

        @Override
        public void onChildViewDetachedFromWindow(View view) {
        }
    };

    FlexCleaner(FrameLayout page, Host host) {
        mHost = host;
        mContext = page.getContext();
        mColors = FlexColors.from(mContext);
        mBar = new FlexHintBar(page);
    }

    boolean isOn() {
        return mOn;
    }

    /** In the order they're in */
    List<Video> getTicked() {
        List<Video> result = new ArrayList<>();
        for (Video video : mHost.getVideos().getAll()) {
            if (mTicked.contains(video)) {
                result.add(video);
            }
        }
        return result;
    }

    void setOn(boolean on) {
        VerticalGridView grid = mHost.getGrid();
        if (mOn == on || grid == null) {
            return;
        }
        mOn = on;
        mPlacing = false;
        mOkDown = false;
        mBackDown = false;
        mTicked.clear();
        mBar.removeCallbacks(mLoadAll);
        mBar.removeCallbacks(mHold);
        if (on) {
            grid.addOnChildAttachStateChangeListener(mAttach);
            grid.requestFocus();
            mLoadTries = 0;
            mLoadedBefore = 0;
            loadAll();
        } else {
            grid.removeOnChildAttachStateChangeListener(mAttach);
        }
        showMarks();
        showBar();
        mHost.onChanged();
    }

    /** The list is a different one now */
    void reset() {
        setOn(false);
    }

    /** What's watched, the length and the doubles need the whole playlist */
    private void loadAll() {
        if (!mOn || mHost.getGrid() == null) {
            return;
        }
        int size = mHost.getVideos().size();
        mLoadTries = size > mLoadedBefore ? 0 : mLoadTries + 1;
        mLoadedBefore = size;
        if (!mHost.isComplete() && mLoadTries < LOAD_TRIES) {
            mHost.loadMore();
            mBar.postDelayed(mLoadAll, LOAD_MS);
        }
    }

    // region Keys

    /** @return whether the key was for this */
    boolean onKey(KeyEvent event) {
        VerticalGridView grid = mHost.getGrid();
        if (!mOn || grid == null) {
            return false;
        }
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (!grid.hasFocus()) { // on the buttons above
                    return false;
                }
                if (down && event.getRepeatCount() == 0) {
                    mOkDown = true;
                    mBar.postDelayed(mHold, ViewConfiguration.getLongPressTimeout());
                } else if (!down && mOkDown) { // not the end of the press that got us here
                    mOkDown = false;
                    mBar.removeCallbacks(mHold);
                    onOk(grid.getSelectedPosition());
                }
                return true;
            case KeyEvent.KEYCODE_MENU:
                if (!down) {
                    showActions();
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_B:
                if (down) {
                    mBackDown = true;
                } else if (mBackDown) {
                    mBackDown = false;
                    onBack();
                }
                return true;
            default:
                return false;
        }
    }

    private void onHold() {
        if (mOkDown) {
            mOkDown = false;
            if (!mPlacing) {
                showActions();
            }
        }
    }

    private void onOk(int position) {
        Object item = mHost.getVideos().get(position);
        if (!(item instanceof Video) || mSaving > 0) {
            return;
        }
        if (mPlacing) {
            placeBefore(position);
            return;
        }
        if (!mTicked.remove(item)) {
            mTicked.add((Video) item);
        }
        showMarks();
        showBar();
    }

    private void onBack() {
        if (mPlacing) {
            mPlacing = false;
        } else if (!mTicked.isEmpty() && mSaving == 0) {
            mTicked.clear();
        } else {
            setOn(false);
            return;
        }
        showMarks();
        showBar();
    }

    // endregion

    // region What to do

    void showActions() {
        if (mSaving > 0) {
            return;
        }
        List<Video> videos = getTicked();
        AppDialogPresenter dialog = AppDialogPresenter.instance(mContext);
        if (!videos.isEmpty()) {
            addAction(dialog, R.string.flex_clean_remove, () -> confirmRemove(videos));
            addAction(dialog, R.string.flex_clean_move_to, () -> pickPlaylist(videos, true));
            addAction(dialog, R.string.flex_clean_copy_to, () -> pickPlaylist(videos, false));
            if (videos.size() < mHost.getVideos().size()) {
                addAction(dialog, R.string.flex_move_top, () -> move(videos, false));
                if (mHost.isComplete()) {
                    addAction(dialog, R.string.flex_clean_bottom, () -> move(videos, true));
                }
                addAction(dialog, R.string.flex_clean_place, () -> {
                    mPlacing = true;
                    showBar();
                });
            }
        }
        List<Video> watched = getWatched();
        if (!watched.isEmpty()) {
            addAction(dialog, mContext.getString(R.string.flex_clean_tick_watched, watched.size()), () -> tick(watched));
        }
        Map<String, Integer> extras = getExtras();
        if (!extras.isEmpty()) {
            int count = 0;
            for (int extra : extras.values()) {
                count += extra;
            }
            String name = mContext.getResources().getQuantityString(R.plurals.flex_clean_extras, count, count);
            addAction(dialog, name, () -> AppDialogUtil.showConfirmationDialog(mContext, mContext.getString(R.string.flex_clean_extras_confirm),
                    () -> removeExtras(extras)));
        }
        addAction(dialog, R.string.flex_clean_tick_all, () -> tick(mHost.getVideos().getAll()));
        dialog.showDialog(videos.isEmpty() ? mContext.getString(R.string.flex_clean) : count(videos));
    }

    private void addAction(AppDialogPresenter dialog, int nameResId, Runnable action) {
        addAction(dialog, mContext.getString(nameResId), action);
    }

    private void addAction(AppDialogPresenter dialog, String name, Runnable action) {
        dialog.appendSingleButton(UiOptionItem.from(name, option -> {
            dialog.closeDialog();
            mBar.postDelayed(() -> { // once the page is back in front
                if (mOn && mHost.getGrid() != null && mSaving == 0) {
                    action.run();
                }
            }, PANEL_CLOSE_MS);
        }));
    }

    private void tick(List<Video> videos) {
        mTicked.addAll(videos);
        showMarks();
        showBar();
    }

    private List<Video> getWatched() {
        List<Video> result = new ArrayList<>();
        for (Video video : mHost.getVideos().getAll()) {
            if (video.percentWatched >= WATCHED_MIN && !mTicked.contains(video)) {
                result.add(video);
            }
        }
        return result;
    }

    /** Video id to the copies that are too many */
    private Map<String, Integer> getExtras() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : mHost.getCopies().entrySet()) {
            if (entry.getValue() > 1) {
                result.put(entry.getKey(), entry.getValue() - 1);
            }
        }
        return result;
    }

    private void confirmRemove(List<Video> videos) {
        String question = mContext.getResources().getQuantityString(R.plurals.flex_clean_remove_confirm, videos.size(), videos.size(), mHost.getName());
        AppDialogUtil.showConfirmationDialog(mContext, question, () -> remove(videos, R.string.flex_clean_removed));
    }

    private void remove(List<Video> videos, int doneResId) {
        List<String> ids = new ArrayList<>();
        Map<String, Integer> copies = new LinkedHashMap<>();
        for (Video video : videos) {
            int ticked = count(videos, video);
            if (ticked < count(mHost.getVideos().getAll(), video)) { // it's there twice, and one of them stays
                copies.put(video.videoId, ticked);
            } else if (!ids.contains(video.videoId)) {
                ids.add(video.videoId);
            }
        }
        start(R.string.flex_clean_removing);
        FlexPlaylistOrder.remove(mHost.getPlaylistId(), ids, copies, this::showProgress, result -> {
            if (finish(result, doneResId)) {
                mTicked.clear();
                mHost.onRemoved(videos);
                showMarksLater();
            }
        });
    }

    private void removeExtras(Map<String, Integer> extras) {
        start(R.string.flex_clean_removing);
        FlexPlaylistOrder.remove(mHost.getPlaylistId(), Collections.emptyList(), extras, this::showProgress, result -> {
            if (finish(result, R.string.flex_clean_removed)) {
                mHost.reload(); // which of them YouTube kept isn't known
                MessageHelpers.showMessage(mContext, R.string.flex_clean_removed);
            }
        });
    }

    private void pickPlaylist(List<Video> videos, boolean move) {
        MessageHelpers.showMessage(mContext, R.string.wait_data_loading);
        FlexPlaylistOrder.getOwn(videos.get(0).videoId, playlists -> {
            if (!mOn || mHost.getGrid() == null) {
                return;
            }
            playlists.remove(mHost.getPlaylistId());
            if (playlists.isEmpty()) {
                MessageHelpers.showMessage(mContext, R.string.flex_clean_no_other);
                return;
            }
            String title = mContext.getString(move ? R.string.flex_clean_move_to : R.string.flex_clean_copy_to);
            AppDialogPresenter dialog = AppDialogPresenter.instance(mContext);
            List<OptionItem> options = new ArrayList<>();
            for (Map.Entry<String, String> playlist : playlists.entrySet()) {
                options.add(UiOptionItem.from(playlist.getValue(), option -> {
                    dialog.closeDialog();
                    send(videos, playlist.getKey(), move);
                }));
            }
            dialog.appendStringsCategory(title, options);
            dialog.showDialog(title);
        });
    }

    private void send(List<Video> videos, String playlistId, boolean move) {
        start(R.string.flex_clean_copying);
        FlexPlaylistOrder.add(playlistId, videos, this::showProgress, result -> {
            if (move && result == FlexPlaylistOrder.SAVED && mHost.getGrid() != null) { // only what has arrived is taken out here
                mSaving--;
                remove(videos, R.string.flex_clean_moved);
            } else if (finish(result, R.string.flex_clean_copied)) {
                mTicked.clear();
                showMarks();
            }
        });
    }

    private void placeBefore(int position) {
        List<Video> all = mHost.getVideos().getAll();
        while (position < all.size() && mTicked.contains(all.get(position))) { // one of them can't be next to itself
            position++;
        }
        mPlacing = false;
        List<Video> videos = getTicked();
        if (position < all.size()) {
            move(videos, all.get(position), false);
        } else {
            move(videos, true);
        }
    }

    private void move(List<Video> videos, boolean toEnd) {
        Video neighbor = null;
        for (Video video : mHost.getVideos().getAll()) {
            if (!mTicked.contains(video) && (toEnd || neighbor == null)) {
                neighbor = video;
            }
        }
        if (neighbor != null) {
            move(videos, neighbor, toEnd);
        }
    }

    private void move(List<Video> videos, Video neighbor, boolean after) {
        List<Video> all = mHost.getVideos().getAll();
        List<String> ids = new ArrayList<>();
        Map<String, Integer> copies = mHost.getCopies();
        for (Video video : videos) {
            ids.add(video.videoId);
        }
        for (Video video : videos) {
            if (isTwice(copies, video) || isTwice(copies, neighbor)) { // YouTube couldn't know which one is meant
                MessageHelpers.showLongMessage(mContext, R.string.flex_clean_twice);
                showBar();
                return;
            }
        }

        List<Video> order = new ArrayList<>();
        for (Video video : all) {
            if (!mTicked.contains(video)) {
                order.add(video);
            }
        }
        order.addAll(order.indexOf(neighbor) + (after ? 1 : 0), videos);
        all.clear();
        all.addAll(order);
        VerticalGridView grid = mHost.getGrid();
        if (grid.getAdapter() != null) {
            grid.getAdapter().notifyDataSetChanged();
            grid.setSelectedPosition(order.indexOf(videos.get(0)));
        }
        mTicked.clear();
        showMarksLater();
        start(R.string.flex_clean_moving);
        FlexPlaylistOrder.moveAll(mHost.getPlaylistId(), ids, neighbor.videoId, after, this::showProgress,
                result -> finish(result, R.string.flex_move_saved));
    }

    private boolean isTwice(Map<String, Integer> copies, Video video) {
        Integer count = copies.get(video.videoId);
        return count != null && count > 1;
    }

    private static int count(List<Video> videos, Video video) {
        int result = 0;
        for (Video other : videos) {
            if (video.videoId != null && video.videoId.equals(other.videoId)) {
                result++;
            }
        }
        return result;
    }

    // endregion

    // region Saving

    private int mSavingResId;

    private void start(int nameResId) {
        mSaving++;
        mSavingResId = nameResId;
        showProgress(0, 1);
    }

    private void showProgress(int done, int all) {
        if (mSaving > 0) {
            String name = mContext.getString(mSavingResId);
            mBar.removeCallbacks(mShowBar);
            mBar.show(all > 1 ? mContext.getString(R.string.flex_clean_progress, name, Math.min(done + 1, all), all) : name + "\u2026", null);
        }
    }

    /** @return whether it worked and the page is still there */
    private boolean finish(int result, int doneResId) {
        mSaving--;
        if (result != FlexPlaylistOrder.SAVED) {
            MessageHelpers.showLongMessage(mContext, result == FlexPlaylistOrder.KEPT ? R.string.flex_move_kept : R.string.flex_clean_failed);
        }
        if (mHost.getGrid() == null) {
            return false;
        }
        if (result != FlexPlaylistOrder.SAVED) {
            showBar();
            mHost.reload();
            return false;
        }
        mBar.removeCallbacks(mShowBar);
        mBar.showDone(mContext.getString(doneResId), mShowBar);
        return true;
    }

    // endregion

    /** How many and how long */
    private String count(List<Video> videos) {
        String count = mContext.getResources().getQuantityString(R.plurals.flex_videos, videos.size(), videos.size());
        long length = 0;
        for (Video video : videos) {
            length += Math.max(0, FlexTime.lengthMs(video));
        }
        return length > 0 ? count + " \u2022 " + FlexTime.format(mContext, length) : count;
    }

    private void showBar() {
        mBar.removeCallbacks(mShowBar);
        if (mSaving > 0) {
            return;
        }
        if (!mOn) {
            mBar.hide();
        } else if (mPlacing) {
            mBar.show(mContext.getString(R.string.flex_clean_place), mContext.getString(R.string.flex_clean_keys_place));
        } else if (mTicked.isEmpty()) {
            mBar.show(mContext.getString(R.string.flex_clean), mContext.getString(R.string.flex_clean_keys));
        } else {
            mBar.show(count(getTicked()), mContext.getString(R.string.flex_clean_keys_ticked));
        }
    }

    // region Marks

    private void showMarks() {
        VerticalGridView grid = mHost.getGrid();
        for (int i = 0; grid != null && i < grid.getChildCount(); i++) {
            showMark(grid.getChildAt(i));
        }
    }

    /** Once the grid has caught up */
    private void showMarksLater() {
        VerticalGridView grid = mHost.getGrid();
        if (grid != null) {
            grid.removeCallbacks(mShowMarks);
            grid.post(mShowMarks);
            grid.postDelayed(mShowMarks, PANEL_CLOSE_MS);
        }
    }

    @SuppressLint("NewApi")
    private void showMark(View view) {
        if (Build.VERSION.SDK_INT < 18) {
            return;
        }
        Mark mark = mMarks.get(view);
        if (!mOn) {
            if (mark != null) {
                view.getOverlay().remove(mark);
                mMarks.remove(view);
            }
            return;
        }
        if (mark == null) {
            mark = new Mark(mColors, dp(2));
            mark.setBounds(dp(8), dp(8), dp(36), dp(36));
            mMarks.put(view, mark);
            view.getOverlay().add(mark);
        }
        Object item = mHost.getVideos().get(mHost.getGrid().getChildAdapterPosition(view));
        mark.set(item instanceof Video && mTicked.contains(item));
        view.invalidate();
    }

    /** A ring, or a filled circle with a tick */
    private static class Mark extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path mTick = new Path();
        private final FlexColors mColors;
        private final int mLine;
        private boolean mSet;

        Mark(FlexColors colors, int line) {
            mColors = colors;
            mLine = line;
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            mPaint.setStrokeJoin(Paint.Join.ROUND);
        }

        void set(boolean set) {
            mSet = set;
            invalidateSelf();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            float x = getBounds().exactCenterX();
            float y = getBounds().exactCenterY();
            float radius = getBounds().width() / 2f - mLine;
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(mSet ? mColors.accent : 0x99000000);
            canvas.drawCircle(x, y, radius, mPaint);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(mLine);
            mPaint.setColor(0xFFFFFFFF);
            canvas.drawCircle(x, y, radius, mPaint);
            if (mSet) {
                mTick.rewind();
                mTick.moveTo(x - radius * 0.42f, y + radius * 0.02f);
                mTick.lineTo(x - radius * 0.1f, y + radius * 0.34f);
                mTick.lineTo(x + radius * 0.45f, y - radius * 0.3f);
                mPaint.setColor(mColors.onAccent);
                mPaint.setStrokeWidth(mLine * 1.3f);
                canvas.drawPath(mTick, mPaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    // endregion

    private int dp(float value) {
        return FlexUi.dp(mContext, value);
    }
}
