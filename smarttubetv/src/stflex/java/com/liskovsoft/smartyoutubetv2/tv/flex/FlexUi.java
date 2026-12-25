package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Small pieces shared by the menu, the banner and Customize home.
 */
class FlexUi {
    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(int color, float radius) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(radius);
        return result;
    }

    static Drawable states(Drawable focused, Drawable selected, Drawable normal) {
        StateListDrawable result = new StateListDrawable();
        result.addState(new int[]{android.R.attr.state_focused}, focused);
        result.addState(new int[]{android.R.attr.state_activated}, selected);
        result.addState(new int[]{}, normal);
        return result;
    }

    static ColorStateList colors(int focused, int selected, int normal) {
        return new ColorStateList(new int[][]{
                {android.R.attr.state_focused}, {android.R.attr.state_activated}, {}
        }, new int[]{focused, selected, normal});
    }

    static TextView text(Context context, float sp, boolean bold, int color) {
        TextView view = new TextView(context);
        view.setTypeface(FlexColors.font(context, bold));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setIncludeFontPadding(false);
        return view;
    }

    /**
     * A round-ended button that fills with the accent color when it's in focus.
     */
    static TextView button(Context context, FlexColors colors, float sp) {
        TextView view = text(context, sp, true, colors.text);
        float radius = dp(context, 40);
        view.setBackground(states(shape(colors.accent, radius), shape(colors.text, radius), shape(colors.chip, radius)));
        view.setTextColor(colors(colors.onAccent, colors.background, colors.text));
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(context, 20), 0, dp(context, 20), 0);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        return view;
    }

    static ImageView iconButton(Context context, FlexColors colors, int iconResId, String label) {
        ImageView view = new ImageView(context);
        float radius = dp(context, 20);
        view.setBackground(states(shape(colors.accent, radius), shape(colors.chip, radius), shape(colors.chip, radius)));
        view.setImageResource(iconResId);
        view.setColorFilter(colors.text);
        view.setOnFocusChangeListener((v, focused) -> {
            if (view.getColorFilter() != null) { // pictures, like the avatar, have none
                view.setColorFilter(focused ? colors.onAccent : colors.text);
            }
        });
        int padding = dp(context, 8);
        view.setPadding(padding, padding, padding, padding);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setContentDescription(label);
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        return view;
    }
}
