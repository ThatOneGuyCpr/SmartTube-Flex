package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * The code to sign in with, big enough to read from the couch. SmartTube gets the code and closes this once it's used.
 */
public class FlexSignInFragment extends Fragment implements SignInView {
    private static final int CHECKING_MS = 20_000;
    private final Runnable mNotYet = () -> setStatus(R.string.flex_sign_in_not_yet);
    private SignInPresenter mPresenter;
    private FlexColors mColors;
    private TextView mTitle;
    private TextView mText;
    private TextView mCode;
    private TextView mStatus;
    private View mDot;
    private TextView mDone;
    private TextView mHere;
    private View mQrCard;
    private ImageView mQr;
    private String mUrl;

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        mPresenter = SignInPresenter.instance(getContext());
        mPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context context = requireContext();
        mColors = FlexColors.from(context);
        LinearLayout page = new LinearLayout(context);
        page.setBackgroundColor(mColors.background);

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        left.setPadding(dp(54), 0, dp(30), 0);
        mTitle = FlexUi.text(context, 32, true, mColors.text);
        mTitle.setText(R.string.flex_sign_in_title);
        left.addView(mTitle);
        mText = FlexUi.text(context, 15.5f, false, mColors.dimText);
        mText.setLineSpacing(0, 1.35f);
        left.addView(mText, below(14));
        mCode = FlexUi.text(context, 50, true, mColors.text);
        mCode.setSingleLine(true);
        mCode.setText("\u2026");
        left.addView(mCode, below(28));

        LinearLayout status = new LinearLayout(context);
        status.setGravity(Gravity.CENTER_VERTICAL);
        mDot = new View(context);
        mDot.setBackground(FlexUi.shape(mColors.accent, dp(5)));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotParams.rightMargin = dp(11);
        status.addView(mDot, dotParams);
        mStatus = FlexUi.text(context, 14, false, mColors.dimText);
        mStatus.setText(R.string.flex_sign_in_code);
        status.addView(mStatus);
        left.addView(status, below(30));

        LinearLayout buttons = new LinearLayout(context);
        mDone = FlexUi.button(context, mColors, 14.5f);
        mDone.setText(R.string.flex_sign_in_done);
        mDone.setOnClickListener(v -> check());
        buttons.addView(mDone, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
        mHere = FlexUi.button(context, mColors, 14.5f);
        mHere.setText(R.string.flex_sign_in_here);
        mHere.setOnClickListener(v -> {
            if (mUrl != null) {
                Utils.openLinkExt(getContext(), mUrl);
            }
        });
        LinearLayout.LayoutParams hereParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
        hereParams.leftMargin = dp(10);
        buttons.addView(mHere, hereParams);
        left.addView(buttons, below(36));
        page.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));

        FrameLayout right = new FrameLayout(context);
        right.setBackgroundColor(mColors.panel);
        FrameLayout card = new FrameLayout(context);
        card.setBackground(FlexUi.shape(0xFFFFFFFF, dp(20)));
        int padding = dp(20);
        card.setPadding(padding, padding, padding, padding);
        mQr = new ImageView(context);
        mQr.setContentDescription(getString(R.string.flex_sign_in_qr));
        card.addView(mQr, new FrameLayout.LayoutParams(dp(210), dp(210)));
        card.setVisibility(View.INVISIBLE);
        mQrCard = card;
        right.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        page.addView(right, new LinearLayout.LayoutParams(dp(330), ViewGroup.LayoutParams.MATCH_PARENT));
        return page;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle state) {
        super.onActivityCreated(state);
        mDone.requestFocus();
        mPresenter.onViewInitialized();
    }

    @Override
    public void onDestroyView() {
        mStatus.removeCallbacks(mNotYet);
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    @Override
    public void showCode(String code, String url) {
        showCode(code, url, null);
    }

    @Override
    public void showCode(String code, String url, String fullUrl) {
        if (getContext() == null || getView() == null || TextUtils.isEmpty(code)) {
            return;
        }
        if (TextUtils.isEmpty(url)) { // it's what went wrong
            mTitle.setText(R.string.flex_sign_in_failed);
            mText.setText(code);
            mText.setMaxLines(6);
            mCode.setVisibility(View.GONE);
            mQrCard.setVisibility(View.INVISIBLE);
            mHere.setVisibility(View.GONE);
            mDone.setText(R.string.flex_try_again);
            mDone.setOnClickListener(v -> requireActivity().recreate());
            setStatus(0);
            return;
        }

        mUrl = fullUrl != null ? fullUrl : url;
        String text = getString(R.string.flex_sign_in_text, url.replace("https://", ""));
        int start = text.indexOf(url.replace("https://", ""));
        mText.setText(Utils.color(text, mColors.text, start, start + url.replace("https://", "").length()));
        mCode.setText(code);
        setStatus(R.string.flex_sign_in_waiting);
        mQrCard.setVisibility(View.VISIBLE);
        Glide.with(this)
                .load(Utils.toQrCodeLink(mUrl))
                .apply(ViewUtil.glideOptions())
                .error(R.drawable.activate_account_qrcode)
                .into(mQr);
    }

    /**
     * SmartTube keeps asking YouTube by itself, and closing this would stop that.
     */
    private void check() {
        if (mUrl != null) {
            setStatus(R.string.flex_sign_in_checking);
            mStatus.postDelayed(mNotYet, CHECKING_MS);
        }
    }

    private void setStatus(int textResId) {
        mStatus.removeCallbacks(mNotYet);
        mStatus.setVisibility(textResId != 0 ? View.VISIBLE : View.GONE);
        mDot.setVisibility(textResId != 0 ? View.VISIBLE : View.GONE);
        if (textResId != 0) {
            mStatus.setText(textResId);
        }
    }

    @Override
    public void close() {
        if (getActivity() != null) {
            getActivity().finish();
        }
    }

    private LinearLayout.LayoutParams below(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        result.topMargin = dp(topDp);
        return result;
    }

    private int dp(float value) {
        return FlexUi.dp(requireContext(), value);
    }
}
