package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;

/**
 * The outline around whatever is in focus, and the rounded corners that go with it.
 */
class FlexRing {
    private static final float WIDTH_DP = 3;
    private static final float RADIUS_DP = 11;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final float mRadius;

    FlexRing(Context context) {
        boolean rounded = MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
        mRadius = rounded ? FlexUi.dp(context, RADIUS_DP) : 0;
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(FlexUi.dp(context, WIDTH_DP));
        mPaint.setColor(FlexColors.from(context).accent);
    }

    float getRadius() {
        return mRadius;
    }

    @SuppressLint("NewApi")
    void clip(View view) {
        if (Build.VERSION.SDK_INT >= 21 && mRadius > 0) {
            view.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View v, Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), mRadius);
                }
            });
            view.setClipToOutline(true);
        }
    }

    void draw(Canvas canvas, View view) {
        float inset = mPaint.getStrokeWidth() / 2;
        mRect.set(inset, inset, view.getWidth() - inset, view.getHeight() - inset);
        float radius = Math.max(0, mRadius - inset);
        canvas.drawRoundRect(mRect, radius, radius, mPaint);
    }
}
