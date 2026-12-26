package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.complexcardview.ComplexImageView;

/**
 * A card's picture. In the outline style it has round corners of its own and an outline while in focus.
 */
public class FlexCardImageView extends ComplexImageView {
    private FlexRing mRing;

    public FlexCardImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        if (new FlexPrefs(context).isCardOutline()) {
            mRing = new FlexRing(context);
            mRing.clip(this);
        }
    }

    @Override
    public void setBadgeColor(int color) {
        TextView badge = findViewById(R.id.extra_text_badge);
        if (badge != null) {
            badge.setTextColor(0xFFF1F1F1); // it's on black in the light look too
        }
        if (mRing == null || badge == null) {
            super.setBadgeColor(color);
            return;
        }
        badge.setBackground(FlexUi.shape(color, Math.min(mRing.getRadius(), FlexUi.dp(getContext(), 4))));
    }

    @Override
    public void setSelected(boolean selected) {
        super.setSelected(selected);
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (mRing != null && isSelected()) {
            mRing.draw(canvas, this);
        }
    }
}
