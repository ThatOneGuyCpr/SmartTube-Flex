package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A line at the bottom of a page: what's going on, and what the keys do meanwhile.
 */
@SuppressLint("ViewConstructor")
class FlexHintBar extends LinearLayout {
    private static final int DONE_MS = 1_800;
    private final TextView mTitle;
    private final TextView mKeys;

    FlexHintBar(FrameLayout page) {
        super(page.getContext());
        Context context = getContext();
        FlexColors colors = FlexColors.from(context);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(FlexUi.shape(colors.chip, FlexUi.dp(context, 16)));
        int side = FlexUi.dp(context, 20);
        int top = FlexUi.dp(context, 12);
        setPadding(side, top, side, top);
        mTitle = FlexUi.text(context, 14, true, colors.text);
        mTitle.setSingleLine(true);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mTitle.setMaxWidth(FlexUi.dp(context, 330));
        addView(mTitle);
        mKeys = FlexUi.text(context, 14, false, colors.dimText);
        mKeys.setSingleLine(true);
        LayoutParams keysParams = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        keysParams.leftMargin = FlexUi.dp(context, 18);
        addView(mKeys, keysParams);
        setVisibility(GONE);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        params.bottomMargin = FlexUi.dp(context, 22);
        page.addView(this, params);
    }

    /** @param keys null if there's nothing to say about them */
    void show(CharSequence title, CharSequence keys) {
        mTitle.setText(title);
        mKeys.setText(keys);
        mKeys.setVisibility(keys != null ? VISIBLE : GONE);
        setVisibility(VISIBLE);
    }

    /** For a moment */
    void showDone(CharSequence title, Runnable next) {
        show(title, null);
        postDelayed(next, DONE_MS);
    }

    void hide() {
        setVisibility(GONE);
    }
}
