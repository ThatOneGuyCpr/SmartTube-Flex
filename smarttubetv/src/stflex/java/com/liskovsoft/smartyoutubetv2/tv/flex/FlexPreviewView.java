package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * A small drawing of home with the choices made so far in Customize home.
 */
class FlexPreviewView extends View {
    private static final int[] ART = {0xFF8A522C, 0xFF243B6B, 0xFF2F5A41, 0xFF5A2F55, 0xFF1F5660, 0xFF6B3A3A, 0xFF41406E};
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final Path mFrame = new Path();
    private State mState = new State();

    static class State {
        boolean banner;
        boolean side;
        boolean rounded;
        boolean twoLines;
        float cardScale = 1;
        int background;
        int accent;
        int text = 0xFFF7F4EF;
        final List<String> rows = new ArrayList<>();
        final List<String> menu = new ArrayList<>();
        /** Drawn in the accent color */
        String marked;
        boolean outline;
        Typeface typeface;
    }

    FlexPreviewView(Context context) {
        super(context);
        mPaint.setTypeface(FlexColors.font(context, true));
    }

    void show(State state) {
        mState = state;
        mPaint.setTypeface(state.typeface);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mFrame.reset();
        mFrame.addRoundRect(new RectF(0, 0, w, h), dp(12), dp(12), Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        int saved = canvas.save();
        canvas.clipPath(mFrame);
        canvas.drawColor(mState.background);

        float left = mState.side ? width * 0.22f : 0;
        float margin = left + dp(18);
        float top = mState.side ? dp(14) : dp(34);

        if (mState.banner) {
            float bottom = height * 0.46f;
            mPaint.setShader(new LinearGradient(left + (width - left) * 0.35f, 0, width, 0,
                    mState.background, 0xFFB06A35, Shader.TileMode.CLAMP));
            canvas.drawRect(left, 0, width, bottom, mPaint);
            mPaint.setShader(null);
            bar(canvas, margin, bottom - dp(66), dp(170), dp(12), mState.text);
            bar(canvas, margin, bottom - dp(48), dp(112), dp(12), mState.text);
            bar(canvas, margin, bottom - dp(26), dp(46), dp(15), mState.accent);
            top = bottom + dp(6);
        }

        drawMenu(canvas, left, width, height);

        float cardWidth = dp(92) * mState.cardScale;
        float cardHeight = cardWidth * 9 / 16;
        float textHeight = mState.twoLines ? dp(14) : dp(8);
        int row = 0;

        for (String name : mState.rows) {
            if (top > height) {
                break;
            }
            boolean marked = name.equals(mState.marked);
            label(canvas, name, margin, top + dp(14), 11, marked ? mState.accent : mState.text);
            top += dp(21);
            float x = margin;
            for (int i = 0; x < width; i++) {
                float radius = mState.rounded ? dp(5) : 0;
                mPaint.setColor(ART[(i + row * 3) % ART.length]);
                mRect.set(x, top, x + cardWidth, top + cardHeight);
                canvas.drawRoundRect(mRect, radius, radius, mPaint);
                if (i == 0 && row == 0) { // the card in focus
                    if (mState.outline) {
                        mPaint.setStyle(Paint.Style.STROKE);
                        mPaint.setStrokeWidth(dp(2));
                        mPaint.setColor(mState.accent);
                        mRect.inset(dp(1), dp(1));
                        canvas.drawRoundRect(mRect, radius, radius, mPaint);
                        mPaint.setStyle(Paint.Style.FILL);
                    } else {
                        mPaint.setColor(mState.accent);
                        canvas.drawRect(x, top + cardHeight, x + cardWidth, top + cardHeight + textHeight + dp(3), mPaint);
                    }
                }
                bar(canvas, x, top + cardHeight + dp(4), cardWidth * 0.8f, dp(3), 0x99FFFFFF);
                if (mState.twoLines) {
                    bar(canvas, x, top + cardHeight + dp(10), cardWidth * 0.5f, dp(3), 0x99FFFFFF);
                }
                x += cardWidth + dp(8);
            }
            top += cardHeight + textHeight + dp(8);
            row++;
        }

        canvas.restoreToCount(saved);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(dp(1));
        mPaint.setColor(0x33FFFFFF);
        canvas.drawPath(mFrame, mPaint);
        mPaint.setStyle(Paint.Style.FILL);
    }

    private void drawMenu(Canvas canvas, float left, float width, float height) {
        float x = dp(18);
        float y = dp(20);

        if (mState.side) {
            mPaint.setColor(0x14FFFFFF);
            canvas.drawRect(0, 0, left, height, mPaint);
            x = dp(12);
            y = dp(26);
        }

        int saved = canvas.save();
        canvas.clipRect(0, 0, mState.side ? left - dp(4) : width - dp(12), height);
        for (int i = 0; i < mState.menu.size(); i++) {
            String name = mState.menu.get(i);
            mPaint.setTextSize(dp(9));
            float textWidth = mPaint.measureText(name);
            boolean first = i == 0;
            if (first) {
                mPaint.setColor(mState.text);
                mRect.set(x - dp(6), y - dp(11), x + textWidth + dp(6), y + dp(5));
                canvas.drawRoundRect(mRect, dp(8), dp(8), mPaint);
            }
            int color = name.equals(mState.marked) && !first ? mState.accent : first ? mState.background : 0xFFC3BDB5;
            label(canvas, name, x, y, 9, color);
            if (mState.side) {
                y += dp(19);
            } else {
                x += textWidth + dp(16);
            }
        }
        canvas.restoreToCount(saved);
    }

    private void bar(Canvas canvas, float x, float y, float width, float height, int color) {
        mPaint.setColor(color);
        mRect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(mRect, height / 2, height / 2, mPaint);
    }

    private void label(Canvas canvas, String text, float x, float y, float size, int color) {
        mPaint.setColor(color);
        mPaint.setTextSize(dp(size));
        canvas.drawText(text, x, y, mPaint);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
