package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.graphics.Outline;
import android.os.Build;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.DateTimeView;

import android.widget.TextView;

import java.util.Random;

/**
 * Stands in for the plain layer SmartTube dims the screen with. When SmartTube's screensaver starts,
 * the current video's picture drifts around with a clock. Turning the screen off still means black.
 */
public class FlexAmbientView extends FrameLayout {
    private static final int DRIFT_MS = 40_000;
    private static final int FADE_MS = 1_200;
    private static final int BACKDROP = 0xFF050507;
    private final Random mRandom = new Random();
    private final Runnable mDrift = this::drift;
    private LinearLayout mCard;
    private ImageView mPicture;
    private TextView mTitle;
    private TextView mAuthor;
    private DateTimeView mClock;
    private boolean mShowing;

    public FlexAmbientView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        if (visibility == VISIBLE && canShow()) {
            start();
        } else {
            stop();
        }
    }

    private boolean canShow() {
        Context context = getContext();
        if (!(context instanceof MotherActivity) || !new FlexPrefs(context).isAmbient()) {
            return false;
        }
        // 0 is the screensaver. The other mode is the screen turned off on purpose, often with the sound still on.
        Object mode = Helpers.getField(((MotherActivity) context).getScreensaverManager(), "mMode");
        PlaybackView player = PlaybackPresenter.instance(context).getView();
        boolean playing = player != null && player.isEngineInitialized() && player.isPlaying() && !player.isEmbedMuted();
        return mode instanceof Integer && (Integer) mode == 0 && !playing;
    }

    private Video getVideo() {
        Context context = getContext();
        if (context instanceof PlaybackActivity) {
            PlaybackView player = PlaybackPresenter.instance(context).getView();
            return player != null ? player.getVideo() : null;
        }
        return BrowsePresenter.instance(context).getCurrentVideo();
    }

    private void start() {
        if (mShowing) {
            return;
        }
        mShowing = true;
        build();
        setBackgroundColor(BACKDROP);

        Video video = getVideo();
        boolean known = video != null && video.getTitle() != null && video.getCardImageUrl() != null;
        mPicture.setVisibility(known ? VISIBLE : GONE);
        mTitle.setVisibility(known ? VISIBLE : GONE);
        mAuthor.setVisibility(known && !TextUtils.isEmpty(video.getAuthor()) ? VISIBLE : GONE);
        if (known) {
            mTitle.setText(video.getTitle());
            mAuthor.setText(video.getAuthor());
            Glide.with(getContext()).load(video.getCardImageUrl()).centerCrop().into(mPicture);
        }

        mCard.setAlpha(0f);
        mCard.setVisibility(VISIBLE);
        post(() -> {
            if (mShowing) {
                mCard.setTranslationX(randomX());
                mCard.setTranslationY(randomY());
                mCard.animate().alpha(0.8f).setDuration(FADE_MS).start();
                postDelayed(mDrift, FADE_MS);
            }
        });
    }

    private void stop() {
        if (!mShowing) {
            return;
        }
        mShowing = false;
        removeCallbacks(mDrift);
        mCard.animate().cancel();
        mCard.setVisibility(GONE);
        if (Utils.checkActivity((Activity) getContext())) {
            Glide.with(getContext()).clear(mPicture);
        }
    }

    /** Always on the move, so that nothing burns into the screen */
    private void drift() {
        if (mShowing) {
            mCard.animate().translationX(randomX()).translationY(randomY())
                    .setInterpolator(new AccelerateDecelerateInterpolator())
                    .setDuration(DRIFT_MS).withEndAction(mDrift).start();
        }
    }

    private float randomX() {
        return mRandom.nextFloat() * Math.max(0, getWidth() - mCard.getWidth());
    }

    private float randomY() {
        return mRandom.nextFloat() * Math.max(0, getHeight() - mCard.getHeight());
    }

    private void build() {
        if (mCard != null) {
            return;
        }
        Context context = getContext();
        mCard = new LinearLayout(context);
        mCard.setOrientation(LinearLayout.VERTICAL);
        int margin = FlexUi.dp(context, 28);
        mCard.setPadding(margin, margin, margin, margin);

        mPicture = new ImageView(context);
        mPicture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (Build.VERSION.SDK_INT >= 21) {
            mPicture.setClipToOutline(true);
            mPicture.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), FlexUi.dp(getContext(), 14));
                }
            });
        }
        mCard.addView(mPicture, new LinearLayout.LayoutParams(FlexUi.dp(context, 340), FlexUi.dp(context, 191)));

        mTitle = FlexUi.text(context, 17, true, 0xFFF7F4EF);
        mTitle.setMaxLines(2);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mCard.addView(mTitle, below(340, 14));
        mAuthor = FlexUi.text(context, 13, false, 0xFFC3BDB5);
        mAuthor.setSingleLine(true);
        mAuthor.setEllipsize(TextUtils.TruncateAt.END);
        mCard.addView(mAuthor, below(340, 6));

        mClock = new DateTimeView(context);
        mClock.showDate(false);
        mClock.onTickle(); // it shows the date until told otherwise
        mClock.setTypeface(FlexColors.font(context, true));
        mClock.setTextSize(40);
        mClock.setIncludeFontPadding(false);
        mClock.setTextColor(0xFFF7F4EF);
        mCard.addView(mClock, below(340, 16));
        addView(mCard, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout.LayoutParams below(int widthDp, int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                FlexUi.dp(getContext(), widthDp), LinearLayout.LayoutParams.WRAP_CONTENT);
        result.topMargin = FlexUi.dp(getContext(), topDp);
        return result;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mShowing = false;
        removeCallbacks(mDrift);
    }
}
