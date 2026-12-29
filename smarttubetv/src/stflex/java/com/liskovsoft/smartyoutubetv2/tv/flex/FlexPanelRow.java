package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

/**
 * A line in one of SmartTube's panels. It fills with the accent color while it's in focus.
 */
public class FlexPanelRow extends LinearLayout {
    private final FlexColors mColors;

    public FlexPanelRow(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mColors = FlexColors.fromPanel(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(FlexUi.dp(context, 44));
        int side = FlexUi.dp(context, 14);
        setPadding(side, 0, side, 0);
        setBackground(FlexUi.states(FlexUi.shape(mColors.accent, FlexUi.dp(context, 12)),
                new ColorDrawable(0), new ColorDrawable(0)));
        setClickable(true);
        setFocusable(true);
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        style(findViewById(android.R.id.title), true, mColors.text);
        style(findViewById(android.R.id.summary), false, mColors.dimText);
    }

    private void style(TextView view, boolean bold, int color) {
        if (view != null) {
            view.setTypeface(FlexColors.font(getContext(), bold));
            view.setTextColor(FlexUi.colors(mColors.onAccent, color, color));
        }
    }

    /** For a checkbox or a radio button in a line */
    static ColorStateList checkColors(Context context) {
        FlexColors colors = FlexColors.fromPanel(context);
        return new ColorStateList(new int[][]{{android.R.attr.state_focused}, {android.R.attr.state_checked}, {}},
                new int[]{colors.onAccent, colors.accent, colors.dimText});
    }
}
