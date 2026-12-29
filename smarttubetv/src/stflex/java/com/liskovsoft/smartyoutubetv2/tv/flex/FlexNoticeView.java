package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Tells about an update, between the banner and the rows of home.
 */
class FlexNoticeView extends LinearLayout {
    static final int HEIGHT_DP = 64;
    private final TextView mTitle;
    private final TextView mText;
    private final View mFirst;

    interface Listener {
        void onInstall();

        void onNews();

        void onLater();
    }

    FlexNoticeView(Context context, Listener listener) {
        super(context);
        FlexColors colors = FlexColors.from(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(12), 0, dp(12), 0);
        setBackground(FlexUi.shape(colors.light ? colors.panel : 0xFF1F1C24, dp(18)));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.mipmap.app_logo);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams iconParams = new LayoutParams(dp(40), dp(40));
        iconParams.rightMargin = dp(14);
        addView(icon, iconParams);

        LinearLayout text = new LinearLayout(context);
        text.setOrientation(VERTICAL);
        mTitle = FlexUi.text(context, 15, true, colors.text);
        mText = FlexUi.text(context, 12, false, colors.dimText);
        for (TextView view : new TextView[]{mTitle, mText}) {
            view.setSingleLine(true);
            view.setEllipsize(TextUtils.TruncateAt.END);
        }
        text.addView(mTitle);
        LayoutParams textParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        textParams.topMargin = dp(5);
        text.addView(mText, textParams);
        addView(text, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        mFirst = add(colors, R.string.flex_update_install, listener::onInstall);
        add(colors, R.string.flex_update_news, listener::onNews);
        add(colors, R.string.flex_update_later, listener::onLater);
    }

    private TextView add(FlexColors colors, int nameResId, Runnable onClick) {
        TextView button = FlexUi.button(getContext(), colors, 13);
        button.setText(nameResId);
        button.setOnClickListener(v -> onClick.run());
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(36));
        params.leftMargin = dp(8);
        addView(button, params);
        return button;
    }

    void show(FlexUpdate update) {
        mTitle.setText(getContext().getString(R.string.flex_update_title, update.version));
        mText.setText(update.getSummary(getContext()));
    }

    View getFocusTarget() {
        return mFirst;
    }

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }
}
