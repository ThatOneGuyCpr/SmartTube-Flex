package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * The top of a channel's or playlist's page: picture, name, details and buttons over the latest video's artwork.
 */
class FlexHeaderView extends FrameLayout {
    private static final float ART_WIDTH = 0.6f;
    private final FlexColors mColors;
    private final ImageView mArt;
    private final ImageView mPicture;
    private final TextView mTitle;
    private final TextView mDetails;
    private final LinearLayout mButtons;
    private final EditText mField;
    private OnText mOnSearch;
    private boolean mAsking;

    interface OnText {
        void onText(String text);
    }

    FlexHeaderView(Context context, boolean large) {
        super(context);
        mColors = FlexColors.from(context);
        setBackgroundColor(mColors.background);

        mArt = new ImageView(context);
        mArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mArt.setAlpha(0.75f);
        addView(mArt);
        int solid = mColors.background;
        int clear = solid & 0x00FFFFFF;
        View side = new View(context);
        side.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{solid, clear, clear}));
        addView(side);
        View bottom = new View(context);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{solid, clear}));
        addView(bottom);
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) {
                int width = (int) ((r - l) * ART_WIDTH);
                mArt.setLayoutParams(new LayoutParams(width, LayoutParams.MATCH_PARENT, Gravity.RIGHT));
                side.setLayoutParams(new LayoutParams(width, LayoutParams.MATCH_PARENT, Gravity.RIGHT));
                bottom.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, (b - t) / 2, Gravity.BOTTOM));
                post(this::requestLayout);
            }
        });

        LinearLayout info = new LinearLayout(context);
        info.setGravity(Gravity.CENTER_VERTICAL);
        mPicture = new ImageView(context);
        mPicture.setVisibility(GONE);
        LinearLayout.LayoutParams pictureParams = new LinearLayout.LayoutParams(dp(large ? 84 : 48), dp(large ? 84 : 48));
        pictureParams.rightMargin = dp(20);
        info.addView(mPicture, pictureParams);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        mTitle = FlexUi.text(context, large ? 30 : 24, true, mColors.text);
        mTitle.setSingleLine(true);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(mTitle, new LinearLayout.LayoutParams(dp(640), LinearLayout.LayoutParams.WRAP_CONTENT));
        mDetails = FlexUi.text(context, 14, false, mColors.dimText);
        mDetails.setSingleLine(true);
        mDetails.setVisibility(GONE);
        texts.addView(mDetails, below(6));

        mButtons = new LinearLayout(context);
        texts.addView(mButtons, below(14));

        mField = new EditText(context);
        mField.setTypeface(FlexColors.font(context, false));
        mField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        mField.setTextColor(mColors.text);
        mField.setHintTextColor(mColors.dimText);
        mField.setHint(R.string.flex_search_channel);
        mField.setSingleLine(true);
        mField.setInputType(InputType.TYPE_CLASS_TEXT);
        mField.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        mField.setPadding(dp(18), 0, dp(18), 0);
        GradientDrawable field = FlexUi.shape(mColors.chip, dp(20));
        field.setStroke(dp(2), mColors.accent);
        mField.setBackground(field);
        mField.setVisibility(GONE);
        mField.setOnEditorActionListener((v, action, event) -> {
            if (!mAsking || (event != null && event.getAction() != KeyEvent.ACTION_DOWN)) { // some keyboards tell twice
                return true;
            }
            String text = mField.getText().toString().trim();
            closeField();
            if (!text.isEmpty() && mOnSearch != null) {
                mOnSearch.onText(text);
            }
            return true;
        });
        LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(dp(380), dp(38));
        fieldParams.topMargin = dp(14);
        texts.addView(mField, fieldParams);
        info.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        int margin = getResources().getDimensionPixelSize(R.dimen.flex_margin);
        params.setMargins(margin, 0, margin, dp(14));
        addView(info, params);
    }

    private LinearLayout.LayoutParams below(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        result.topMargin = dp(topDp);
        return result;
    }

    TextView addButton(int textResId, Runnable onClick) {
        TextView view = FlexUi.button(getContext(), mColors, 14);
        view.setText(textResId);
        view.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(38));
        params.rightMargin = dp(10);
        mButtons.addView(view, params);
        return view;
    }

    void setTitle(CharSequence title) {
        mTitle.setText(title);
    }

    void setDetails(CharSequence details) {
        mDetails.setText(details);
        mDetails.setVisibility(TextUtils.isEmpty(details) ? GONE : VISIBLE);
    }

    void setPicture(String url) {
        mPicture.setVisibility(url != null ? VISIBLE : GONE);
        if (url != null && canLoad()) {
            Glide.with(getContext()).load(url).circleCrop().into(mPicture);
        }
    }

    void setArt(String url, String fallback) {
        if (!canLoad()) {
            return;
        }
        if (url == null) {
            Glide.with(getContext()).clear(mArt);
        } else {
            Glide.with(getContext()).load(url).error(Glide.with(getContext()).load(fallback).centerCrop()).centerCrop().into(mArt);
        }
    }

    private boolean canLoad() {
        return !(getContext() instanceof Activity) || Utils.checkActivity((Activity) getContext());
    }

    void askForText(OnText callback) {
        mOnSearch = callback;
        mAsking = true;
        mField.setText("");
        mField.setVisibility(VISIBLE);
        mButtons.setVisibility(GONE);
        mField.requestFocus();
        mField.post(() -> Helpers.showKeyboardAlt(getContext(), mField));
    }

    /** @return false if it wasn't open */
    boolean closeField() {
        if (!mAsking) {
            return false;
        }
        Helpers.hideKeyboard(getContext(), mField);
        mAsking = false;
        mButtons.setVisibility(VISIBLE);
        mField.post(() -> { // the buttons can take the focus once they're laid out
            if (!mAsking) {
                if (mField.hasFocus()) {
                    mButtons.requestFocus();
                }
                mField.setVisibility(GONE);
            }
        });
        return true;
    }

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }
}
