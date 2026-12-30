package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;

import java.util.List;

/**
 * Picks up a video in a grid, carries it around with the arrows and puts it down somewhere else.
 */
class FlexMover {
    private static final int STEP_MS = 90;
    private static final int DONE_MS = 1_800;
    private static final float REST_ALPHA = 0.4f;
    private final Host mHost;
    private final Context mContext;
    private final LinearLayout mBar;
    private final TextView mTitle;
    private final TextView mKeys;
    private final Drawable mBadge;
    private final Runnable mHideBar = this::showBar;
    private boolean mOn;
    private boolean mJustOne;
    private boolean mOkDown;
    private boolean mBackDown;
    private long mLastStepMs;
    private int mSaving;
    private Video mHeld;
    private View mHeldView;
    private int mFrom;

    interface Host {
        VerticalGridView getGrid();
        VideoGroupObjectAdapter getVideos();
        int getColumns();
        String getPlaylistId();
        void loadMore();
        /** Something wasn't saved, so what's shown may not be right */
        void reload();
        void onChanged();
    }

    private final RecyclerView.OnChildAttachStateChangeListener mAttach = new RecyclerView.OnChildAttachStateChangeListener() {
        @Override
        public void onChildViewAttachedToWindow(View view) {
            view.setAlpha(mHeld != null && view != mHeldView ? REST_ALPHA : 1);
        }

        @Override
        public void onChildViewDetachedFromWindow(View view) {
            view.setAlpha(1);
        }
    };

    FlexMover(FrameLayout page, Host host) {
        mHost = host;
        mContext = page.getContext();
        FlexColors colors = FlexColors.from(mContext);
        mBadge = new LayerDrawable(new Drawable[]{FlexUi.shape(colors.accent, dp(30)), getIcon(colors)});
        ((LayerDrawable) mBadge).setLayerInset(1, dp(11), dp(11), dp(11), dp(11));

        mBar = new LinearLayout(mContext);
        mBar.setGravity(Gravity.CENTER_VERTICAL);
        mBar.setBackground(FlexUi.shape(colors.chip, dp(16)));
        mBar.setPadding(dp(20), dp(12), dp(20), dp(12));
        mTitle = FlexUi.text(mContext, 14, true, colors.text);
        mTitle.setSingleLine(true);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mTitle.setMaxWidth(dp(330));
        mBar.addView(mTitle);
        mKeys = FlexUi.text(mContext, 14, false, colors.dimText);
        mKeys.setSingleLine(true);
        LinearLayout.LayoutParams keysParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        keysParams.leftMargin = dp(18);
        mBar.addView(mKeys, keysParams);
        mBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.bottomMargin = dp(22);
        page.addView(mBar, params);
    }

    private Drawable getIcon(FlexColors colors) {
        ImageView loader = new ImageView(mContext); // knows how to read these on old versions of Android
        loader.setImageResource(R.drawable.flex_ic_move);
        Drawable icon = loader.getDrawable().mutate();
        icon.setColorFilter(colors.onAccent, android.graphics.PorterDuff.Mode.SRC_IN);
        return icon;
    }

    boolean isOn() {
        return mOn;
    }

    boolean isHolding() {
        return mHeld != null;
    }

    int getHeldPosition() {
        return mHeld != null ? mHost.getVideos().indexOf(mHeld) : -1;
    }

    /** Every video can be picked up until this is turned off */
    void setOn(boolean on) {
        if (!on && mHeld != null) {
            putBack();
        }
        mOn = on;
        mJustOne = false;
        mOkDown = false;
        showBar();
        mHost.onChanged();
        if (on && mHost.getGrid() != null) {
            mHost.getGrid().requestFocus();
        }
    }

    /** From the menu of a video: this one, and then it's over */
    void moveOne(Video video) {
        VerticalGridView grid = mHost.getGrid();
        int position = mHost.getVideos().indexOf(video);
        if (grid == null || position == -1) {
            return;
        }
        grid.requestFocus();
        grid.setSelectedPosition(position);
        mOn = true;
        mJustOne = true;
        mOkDown = false;
        pickUp(position);
        if (mHeld == null) {
            mOn = false;
            mJustOne = false;
        }
        mHost.onChanged();
    }

    void moveToTop(Video video) {
        VerticalGridView grid = mHost.getGrid();
        int position = mHost.getVideos().indexOf(video);
        if (grid == null || position < 1 || isTwice(video)) {
            return;
        }
        List<Video> videos = mHost.getVideos().getAll();
        videos.add(0, videos.remove(position));
        RecyclerView.Adapter<?> adapter = grid.getAdapter();
        if (adapter != null) { // told like this, the focus stays in its place and doesn't go along
            adapter.notifyItemRemoved(position);
            adapter.notifyItemInserted(0);
        }
        save(video, 0);
    }

    /** The list is a different one now */
    void reset() {
        if (mHeld != null) {
            letGo();
        }
        if (mOn) {
            mOn = false;
            mJustOne = false;
            mHost.onChanged();
        }
        showBar();
    }

    /** @return whether the key was for this */
    boolean onKey(KeyEvent event) {
        VerticalGridView grid = mHost.getGrid();
        if (!mOn || grid == null) {
            return false;
        }
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean back = event.getKeyCode() == KeyEvent.KEYCODE_BACK || event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE
                || event.getKeyCode() == KeyEvent.KEYCODE_BUTTON_B;
        if (!back && !grid.hasFocus()) { // on the buttons above
            return false;
        }
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (down) {
                    mOkDown = mOkDown || event.getRepeatCount() == 0;
                } else if (mOkDown) { // not the end of the press that got us here
                    mOkDown = false;
                    if (mHeld != null) {
                        putDown();
                    } else {
                        pickUp(grid.getSelectedPosition());
                    }
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BUTTON_B:
                if (down) {
                    mBackDown = true;
                } else if (mBackDown) {
                    mBackDown = false;
                    if (mHeld != null) {
                        putBack();
                    } else {
                        setOn(false);
                    }
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return onArrow(down, -1);
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return onArrow(down, 1);
            case KeyEvent.KEYCODE_DPAD_UP:
                return onArrow(down, -mHost.getColumns());
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return onArrow(down, mHost.getColumns());
            default:
                return false;
        }
    }

    private boolean onArrow(boolean down, int by) {
        if (mHeld == null) {
            return false;
        }
        long now = SystemClock.uptimeMillis();
        if (!down || now - mLastStepMs < STEP_MS || mHost.getGrid().isComputingLayout()) {
            return true;
        }
        mLastStepMs = now;
        int size = mHost.getVideos().size();
        int from = getHeldPosition();
        int to = from + by;
        int columns = mHost.getColumns();
        if (to >= size && by > 1 && from / columns < (size - 1) / columns) { // the last row isn't full
            to = size - 1;
        }
        if (to >= size - columns * 2) {
            mHost.loadMore();
        }
        if (from != -1 && to >= 0 && to < size) {
            shift(from, to);
            showBar();
            mHost.onChanged();
        }
        return true;
    }

    private void pickUp(int position) {
        Object item = mHost.getVideos().get(position);
        if (!(item instanceof Video) || isTwice((Video) item)) {
            return;
        }
        VerticalGridView grid = mHost.getGrid();
        mHeld = (Video) item;
        mFrom = position;
        RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(position);
        mHeldView = holder != null ? holder.itemView : grid.getFocusedChild();
        for (int i = 0; i < grid.getChildCount(); i++) {
            mAttach.onChildViewAttachedToWindow(grid.getChildAt(i));
        }
        grid.addOnChildAttachStateChangeListener(mAttach);
        showBadge(true);
        showBar();
    }

    /** YouTube is told about a video, and couldn't know which of the two is meant */
    private boolean isTwice(Video video) {
        if (count(video) > 1) {
            MessageHelpers.showLongMessage(mContext, R.string.flex_move_twice);
            return true;
        }
        return false;
    }

    private int count(Video video) {
        int result = 0;
        for (Video other : mHost.getVideos().getAll()) {
            if (video.videoId == null || video.videoId.equals(other.videoId)) {
                result++;
            }
        }
        return result;
    }

    private void putDown() {
        Video video = mHeld;
        int position = getHeldPosition();
        letGo();
        if (mJustOne) {
            mOn = false;
            mJustOne = false;
        }
        if (position != -1 && position != mFrom) {
            save(video, position);
        }
        showBar();
        mHost.onChanged();
    }

    private void putBack() {
        int position = getHeldPosition();
        letGo();
        if (position != -1 && position != mFrom) {
            shift(position, mFrom);
        }
        if (mJustOne) {
            mOn = false;
            mJustOne = false;
        }
        showBar();
        mHost.onChanged();
    }

    private void letGo() {
        showBadge(false);
        mHeld = null;
        mHeldView = null;
        mOkDown = false;
        VerticalGridView grid = mHost.getGrid();
        if (grid != null) {
            grid.removeOnChildAttachStateChangeListener(mAttach);
            for (int i = 0; i < grid.getChildCount(); i++) {
                grid.getChildAt(i).setAlpha(1);
            }
        }
    }

    private void shift(int from, int to) {
        List<Video> videos = mHost.getVideos().getAll();
        videos.add(to, videos.remove(from));
        RecyclerView.Adapter<?> adapter = mHost.getGrid().getAdapter();
        if (adapter != null) {
            adapter.notifyItemMoved(from, to);
        }
    }

    private void save(Video video, int position) {
        List<Video> videos = mHost.getVideos().getAll();
        Video before = position > 0 ? videos.get(position - 1) : null;
        Video after = position < videos.size() - 1 ? videos.get(position + 1) : null;
        boolean isAfter = before != null && before.videoId != null && (count(before) == 1 || after == null);
        Video neighbor = isAfter ? before : after;
        if (neighbor == null || neighbor.videoId == null) {
            onSaved(FlexPlaylistOrder.FAILED);
            return;
        }
        mSaving++;
        showBar();
        FlexPlaylistOrder.move(mHost.getPlaylistId(), video.videoId, neighbor.videoId, isAfter, result -> {
            mSaving--;
            onSaved(result);
        });
    }

    private void onSaved(int result) {
        if (mHost.getGrid() == null) { // the page is gone, but this still matters
            if (result != FlexPlaylistOrder.SAVED) {
                MessageHelpers.showLongMessage(mContext, getProblem(result));
            }
            return;
        }
        if (result != FlexPlaylistOrder.SAVED) {
            MessageHelpers.showLongMessage(mContext, getProblem(result));
            mHost.reload();
        } else if (mSaving == 0 && !mOn) {
            mBar.setVisibility(View.VISIBLE);
            mTitle.setText(R.string.flex_move_saved);
            mKeys.setVisibility(View.GONE);
            mBar.removeCallbacks(mHideBar);
            mBar.postDelayed(mHideBar, DONE_MS);
            return;
        }
        showBar();
    }

    private static int getProblem(int result) {
        return result == FlexPlaylistOrder.KEPT ? R.string.flex_move_kept : R.string.flex_move_failed;
    }

    private void showBar() {
        mBar.removeCallbacks(mHideBar);
        mBar.setVisibility(mOn || mSaving > 0 ? View.VISIBLE : View.GONE);
        mKeys.setVisibility(mOn ? View.VISIBLE : View.GONE);
        if (mHeld != null) {
            mTitle.setText(mContext.getString(R.string.flex_move_place, getHeldPosition() + 1));
            mKeys.setText(R.string.flex_move_keys_held);
        } else {
            mTitle.setText(mSaving > 0 ? R.string.flex_move_saving : R.string.flex_rearrange);
            mKeys.setText(R.string.flex_move_keys);
        }
    }

    @SuppressLint("NewApi")
    private void showBadge(boolean show) {
        if (mHeldView == null || Build.VERSION.SDK_INT < 18) {
            return;
        }
        if (show) {
            int size = dp(44);
            int left = (mHeldView.getWidth() - size) / 2;
            int top = (mHeldView.getWidth() * 9 / 16 - size) / 2; // in the middle of the picture
            mBadge.setBounds(left, top, left + size, top + size);
            mHeldView.getOverlay().add(mBadge);
        } else {
            mHeldView.getOverlay().remove(mBadge);
        }
    }

    private int dp(float value) {
        return FlexUi.dp(mContext, value);
    }
}
