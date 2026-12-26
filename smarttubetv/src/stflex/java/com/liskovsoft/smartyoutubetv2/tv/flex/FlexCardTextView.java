package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.marqueetextviewcompat.MarqueeTextViewCompat;

/**
 * Card text. SmartTube darkens it to suit the filled highlight, which the outline style doesn't have.
 */
public class FlexCardTextView extends MarqueeTextViewCompat {
    private boolean mOutline;
    private FlexColors mColors; // null while the parent class is still being set up

    public FlexCardTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mOutline = new FlexPrefs(context).isCardOutline();
        mColors = FlexColors.from(context);
        if (FlexPrefs.FONT_SYSTEM.equals(new FlexPrefs(context).getFont())) { // much narrower than the others
            setTextSize(TypedValue.COMPLEX_UNIT_SP, getId() == R.id.content_text ? 12 : 16);
        }
        if (mOutline) {
            setTextColor(mColors.text);
            setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @Override
    public void setTextColor(int color) {
        if (mOutline && mColors != null) {
            color = getId() == R.id.content_text ? mColors.details : mColors.text;
        } else if (mColors != null && getId() != R.id.settings_title // those turn white
                && color == ContextCompat.getColor(getContext(), R.color.card_selected_text_grey)
                && new FlexPrefs(getContext()).isFlexColors()) {
            color = mColors.onAccent; // gray on red is hard to read
        }
        super.setTextColor(color);
    }

    @Override
    public void setBackgroundColor(int color) {
        super.setBackgroundColor(mOutline ? Color.TRANSPARENT : color);
    }
}
