package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.util.AttributeSet;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * A tile in Settings.
 */
public class FlexTileView extends LinearLayout {
    private FlexRing mRing;

    public FlexTileView(Context context, AttributeSet attrs) {
        super(context, attrs);
        if (new FlexPrefs(context).isCardOutline()) {
            mRing = new FlexRing(context);
            setBackground(FlexUi.shape(FlexColors.from(context).tile, mRing.getRadius()));
        }
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        ImageView icon = findViewById(R.id.settings_image);
        if (icon != null && FlexColors.from(getContext()).light) { // SmartTube's icons are white
            icon.setColorFilter(new ColorMatrixColorFilter(new float[]{
                    -1, 0, 0, 0, 255,
                    0, -1, 0, 0, 255,
                    0, 0, -1, 0, 255,
                    0, 0, 0, 1, 0}));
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
