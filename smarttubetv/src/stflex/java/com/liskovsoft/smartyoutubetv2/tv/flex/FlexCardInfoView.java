package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;

import android.widget.RelativeLayout;

/**
 * The text part of a card. SmartTube fills it with color while in focus. The outline style leaves it clear.
 */
public class FlexCardInfoView extends RelativeLayout {
    private final boolean mOutline;

    public FlexCardInfoView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mOutline = new FlexPrefs(context).isCardOutline();
        if (mOutline) {
            int side = FlexUi.dp(context, 3);
            setPadding(side, FlexUi.dp(context, 9), side, FlexUi.dp(context, 8));
            super.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @Override
    public void setBackgroundColor(int color) {
        if (!mOutline) {
            super.setBackgroundColor(color);
        }
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false; // like Leanback's own, which can't be extended from here
    }
}
