package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/**
 * A tile in Settings.
 */
public class FlexTileView extends LinearLayout {
    private FlexRing mRing;

    public FlexTileView(Context context, AttributeSet attrs) {
        super(context, attrs);
        if (new FlexPrefs(context).isCardOutline()) {
            mRing = new FlexRing(context);
            setBackground(FlexUi.shape(0x0FFFFFFF, mRing.getRadius()));
        }
    }

    @Override
    public void setBackgroundColor(int color) {
        if (mRing == null) {
            super.setBackgroundColor(color);
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mRing != null && isFocused()) {
            mRing.draw(canvas, this);
        }
    }
}
