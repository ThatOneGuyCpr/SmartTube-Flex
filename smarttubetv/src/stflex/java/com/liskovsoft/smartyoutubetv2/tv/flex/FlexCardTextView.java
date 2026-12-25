package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.TypedValue;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat.MarqueeTextViewCompat;

/**
 * Card text. SmartTube darkens it to suit the filled highlight, which the outline style doesn't have.
 */
public class FlexCardTextView extends MarqueeTextViewCompat {
    private static final int TITLE = 0xFFF7F4EF;
    private static final int DETAILS = 0xFFB3ADA5;
    private boolean mOutline;

    public FlexCardTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mOutline = new FlexPrefs(context).isCardOutline();
        if (FlexPrefs.FONT_SYSTEM.equals(new FlexPrefs(context).getFont())) { // much narrower than the others
            setTextSize(TypedValue.COMPLEX_UNIT_SP, getId() == R.id.content_text ? 12 : 16);
        }
        if (mOutline) {
            setTextColor(TITLE);
            setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @Override
    public void setTextColor(int color) {
        super.setTextColor(!mOutline ? color : getId() == R.id.content_text ? DETAILS : TITLE);
    }

    @Override
    public void setBackgroundColor(int color) {
        super.setBackgroundColor(mOutline ? Color.TRANSPARENT : color);
    }
}
