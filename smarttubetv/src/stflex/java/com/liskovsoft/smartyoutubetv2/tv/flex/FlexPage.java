package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.view.FocusFinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/**
 * A header with a list below it. The header makes room once the list is scrolled.
 */
class FlexPage extends FrameLayout implements ViewTreeObserver.OnGlobalFocusChangeListener {
    private static final int SLIDE_MS = 180;
    private final ViewGroup mHeader;
    private final View mContent;
    private final int mHeaderHeight;
    private final Place mPlace;
    private boolean mAway;
    private Keys mKeys;

    interface Keys {
        /** @return true if nobody else should see it */
        boolean onKey(KeyEvent event);
    }

    interface Place {
        /** @return true if there's nothing in the list above the item in focus */
        boolean isOnTop();
    }

    FlexPage(Context context, ViewGroup header, int headerHeight, View content, Place place) {
        super(context);
        mHeader = header;
        mHeaderHeight = headerHeight;
        mContent = content;
        mPlace = place;
        addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(header, new LayoutParams(LayoutParams.MATCH_PARENT, headerHeight));
        ((LayoutParams) content.getLayoutParams()).topMargin = headerHeight;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        // As tall as the screen, so that it still fills it after moving up
        mContent.measure(MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalFocusChangeListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalFocusChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public void onGlobalFocusChanged(View before, View now) {
        if (mContent.hasFocus()) {
            slide(!mPlace.isOnTop());
        } else if (mHeader.hasFocus()) {
            slide(false);
        }
    }

    void slide(boolean away) {
        if (mAway != away) {
            mAway = away;
            float shift = away ? -mHeaderHeight : 0;
            mHeader.animate().translationY(shift).alpha(away ? 0 : 1).setDuration(SLIDE_MS).start();
            mContent.animate().translationY(shift).setDuration(SLIDE_MS).start();
        }
    }

    void setKeys(Keys keys) {
        mKeys = keys;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mKeys != null && mKeys.onKey(event)) {
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_UP && mContent.hasFocus() && mPlace.isOnTop() && mHeader.hasFocusable()) {
                return mHeader.requestFocus() || super.dispatchKeyEvent(event);
            }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN && mHeader.hasFocus() && mContent.hasFocusable()) {
                return mContent.requestFocus() || super.dispatchKeyEvent(event);
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        if (mHeader.hasFocus()) { // left and right stay within the header
            View next = FocusFinder.getInstance().findNextFocus(mHeader, focused, direction);
            return next != null ? next : focused;
        }
        return super.focusSearch(focused, direction);
    }
}
