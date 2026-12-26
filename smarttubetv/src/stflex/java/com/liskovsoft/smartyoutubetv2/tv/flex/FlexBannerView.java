package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

/**
 * Title, details and artwork of the video in focus. The artwork is a still, faded in once focus settles.
 */
public class FlexBannerView extends FrameLayout {
    private static final int LOAD_DELAY_MS = 250;
    private static final int FADE_MS = 200;
    private static final int VIDEO_DELAY_MS = 2_000;
    /** Quicker than that, the text waits until the scrolling is over */
    private static final int FAST_MS = 220;
    private static final float ART_WIDTH = 0.62f;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final FlexColors mColors;
    private final ImageView[] mArt = new ImageView[2];
    private final ArtTarget[] mTargets = new ArtTarget[2];
    private final View mSideShade;
    private final View mBottomShade;
    private final View mTopShade;
    private final LinearLayout mInfo;
    private final LinearLayout mButtons;
    private final TextView mAuthor;
    private final TextView mTitle;
    private final TextView mDetails;
    private final TextView mPlay;
    private final TextView mWatchLater;
    private final Runnable mLoadArt = this::loadArt;
    private int mFront;
    private String mArtUrl;
    private final FrameLayout mPlayerFrame;
    private final Runnable mStartVideo = this::startVideo;
    private final Runnable mEndVideo = this::endVideo;
    private final Runnable mShowText = this::showText;
    private final int mVideoMode;
    private final int mVideoSeconds;
    private EmbedPlayerView mPlayer;
    private String mPlayedId;
    private long mShownAtMs;
    private boolean mActive = true;
    private Video mVideo;
    private OnVideo mOnPlay;
    private OnVideo mOnMore;

    public interface OnVideo {
        void onVideo(Video video);
    }

    public FlexBannerView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mColors = FlexColors.from(context);

        for (int i = 0; i < 2; i++) {
            mArt[i] = new ImageView(context);
            mArt[i].setScaleType(ImageView.ScaleType.CENTER_CROP);
            mArt[i].setAlpha(0f);
            mArt[i].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(mArt[i]);
        }

        FlexPrefs prefs = new FlexPrefs(context);
        // One preview at a time. SmartTube's own settings let both be on.
        mVideoMode = MainUIData.instance(context).getCardPreviewType() == MainUIData.CARD_PREVIEW_DISABLED ?
                prefs.getBannerVideo() : FlexPrefs.VIDEO_OFF;
        mVideoSeconds = prefs.getBannerSeconds();
        mPlayerFrame = new FrameLayout(context); // covers the artwork, under the shades
        addView(mPlayerFrame);

        int solid = mColors.background;
        int clear = solid & 0x00FFFFFF;
        mSideShade = new View(context);
        mSideShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{solid, clear, clear}));
        addView(mSideShade);
        mBottomShade = new View(context);
        mBottomShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{solid, clear}));
        addView(mBottomShade);
        mTopShade = new View(context); // keeps the menu readable on bright artwork
        mTopShade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                mColors.light ? new int[]{clear | 0xFA000000, clear | 0xE0000000, clear}
                        : new int[]{clear | 0xF2000000, clear | 0xB3000000, clear}));
        addView(mTopShade);

        mInfo = new LinearLayout(context);
        mInfo.setOrientation(LinearLayout.VERTICAL);
        mAuthor = FlexUi.text(context, 14, true, mColors.accent);
        mAuthor.setSingleLine(true);
        mAuthor.setEllipsize(TextUtils.TruncateAt.END);
        mTitle = FlexUi.text(context, 28, true, mColors.text);
        mTitle.setMaxLines(2);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mTitle.setLineSpacing(0, 1.08f);
        mDetails = FlexUi.text(context, 14, false, mColors.dimText);
        mDetails.setSingleLine(true);
        mDetails.setEllipsize(TextUtils.TruncateAt.END);
        mInfo.addView(mAuthor, params(0));
        mInfo.addView(mTitle, params(8));
        mInfo.addView(mDetails, params(10));

        mButtons = new LinearLayout(context);
        mPlay = FlexUi.button(context, mColors, 14);
        mWatchLater = FlexUi.button(context, mColors, 14);
        mWatchLater.setText(R.string.flex_watch_later);
        TextView more = FlexUi.button(context, mColors, 14);
        more.setText(R.string.flex_more);
        for (TextView button : new TextView[]{mPlay, mWatchLater, more}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, FlexUi.dp(context, 36));
            params.rightMargin = FlexUi.dp(context, 10);
            mButtons.addView(button, params);
        }
        mPlay.setOnClickListener(v -> call(mOnPlay));
        mWatchLater.setOnClickListener(v -> {
            if (mVideo != null) {
                boolean signed = YouTubeServiceManager.instance().getSignInService().isSigned();
                MediaServiceManager.instance().addToWatchLaterPlaylist(mVideo);
                MessageHelpers.showMessage(getContext(), signed ?
                        getContext().getString(R.string.added_to, getContext().getString(R.string.flex_watch_later)) :
                        getContext().getString(R.string.msg_signed_users_only));
            }
        });
        more.setOnClickListener(v -> call(mOnMore));
        mInfo.addView(mButtons, params(14));

        LayoutParams info = new LayoutParams(FlexUi.dp(context, 480), LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT);
        info.leftMargin = getResources().getDimensionPixelSize(R.dimen.flex_margin);
        info.bottomMargin = FlexUi.dp(context, 12);
        addView(mInfo, info);

        show(null);
    }

    private LinearLayout.LayoutParams params(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        result.topMargin = FlexUi.dp(getContext(), topDp);
        return result;
    }

    void setOnPlay(OnVideo listener) {
        mOnPlay = listener;
    }

    void setOnMore(OnVideo listener) {
        mOnMore = listener;
    }

    /**
     * With the menu on the side, the banner is narrower and has no menu above it.
     */
    void setSideMenu(boolean side) {
        LayoutParams params = (LayoutParams) mInfo.getLayoutParams();
        params.width = FlexUi.dp(getContext(), side ? 400 : 480);
        mInfo.setLayoutParams(params);
        mTopShade.setVisibility(side ? GONE : VISIBLE);
    }

    void setHeight(int height, boolean oneLine) {
        mTitle.setMaxLines(oneLine ? 1 : 2);
        if (getLayoutParams().height != height) {
            getLayoutParams().height = height;
            requestLayout();
        }
    }

    private void call(OnVideo listener) {
        if (mVideo != null && listener != null) {
            stopVideo(); // the player needs the decoder
            listener.onVideo(mVideo);
        }
    }

    View getFocusTarget() {
        return mVideo != null ? mPlay : null;
    }

    void show(Video video) {
        if (video == null || mVideo == null || !Helpers.equals(video.videoId, mVideo.videoId)) {
            stopVideo();
            mPlayedId = null;
        }
        mVideo = video;
        mHandler.removeCallbacks(mShowText);
        mInfo.setVisibility(video != null ? VISIBLE : INVISIBLE);
        mHandler.removeCallbacks(mLoadArt);

        if (video == null) {
            return;
        }

        // New text makes the whole screen lay itself out, which is too much for every step of a fast scroll
        long now = SystemClock.uptimeMillis();
        if (now - mShownAtMs < FAST_MS) {
            mHandler.postDelayed(mShowText, FAST_MS);
        } else {
            showText();
        }
        mShownAtMs = now;

        mHandler.postDelayed(mLoadArt, LOAD_DELAY_MS);
        if (mPlayer == null) {
            startVideoSoon();
        }
    }

    private void showText() {
        Video video = mVideo;
        if (video == null) {
            return;
        }
        String author = video.getAuthor();
        mAuthor.setText(author);
        mAuthor.setVisibility(TextUtils.isEmpty(author) ? GONE : VISIBLE);
        mTitle.setText(video.getTitle());
        String details = details(video, author);
        mDetails.setText(details);
        mDetails.setVisibility(details.isEmpty() ? GONE : VISIBLE);
        mPlay.setText(video.percentWatched > 0 && video.percentWatched < 95 ? R.string.flex_resume : R.string.flex_play);
        mWatchLater.setVisibility(video.hasVideo() ? VISIBLE : GONE);
    }

    // region Video

    /**
     * @param active false while another screen or a dialog is on top
     */
    void setActive(boolean active) {
        mActive = active;
        if (active) {
            startVideoSoon();
        } else {
            stopVideo();
        }
    }

    private void startVideoSoon() {
        mHandler.removeCallbacks(mStartVideo);
        if (mVideoMode != FlexPrefs.VIDEO_OFF && mActive && mVideo != null && mVideo.hasVideo() && !mVideo.isUpcoming
                && !Helpers.equals(mVideo.videoId, mPlayedId)) {
            mHandler.postDelayed(mStartVideo, VIDEO_DELAY_MS);
        }
    }

    private void startVideo() {
        // A dimmed or covered window doesn't have the focus. Neither does home behind a dialog.
        if (mVideo == null || !mActive || !isShown() || !hasWindowFocus() || mPlayer != null) {
            return;
        }
        FlexWatched.note(getContext());
        mPlayer = new FlexBannerPlayer(getContext(), () -> {
            if (mVideoSeconds > 0) {
                mHandler.postDelayed(mEndVideo, mVideoSeconds * 1_000L);
            }
        });
        mPlayer.setQuality(EmbedPlayerView.QUALITY_NORMAL);
        mPlayer.setUseController(false);
        mPlayer.setMute(mVideoMode == FlexPrefs.VIDEO_MUTED);
        mPlayer.setFocusable(false);
        mPlayerFrame.addView(mPlayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        mPlayer.openVideo(mVideo);
    }

    /** Long enough. Back to the picture, until another video is in focus. */
    private void endVideo() {
        EmbedPlayerView player = mPlayer;
        if (player == null) {
            return;
        }
        mPlayedId = mVideo != null ? mVideo.videoId : null;
        player.setMute(true);
        mPlayerFrame.animate().alpha(0).setDuration(FADE_MS * 2).withEndAction(() -> {
            if (mPlayer == player) {
                stopVideo();
            }
        }).start();
    }

    void stopVideo() {
        mHandler.removeCallbacks(mStartVideo);
        mHandler.removeCallbacks(mEndVideo);
        if (mPlayer != null) {
            EmbedPlayerView player = mPlayer;
            mPlayer = null;
            player.setMute(true);
            player.finish();
            mPlayerFrame.removeView(player);
            mPlayerFrame.animate().cancel();
            mPlayerFrame.setAlpha(1);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus) {
            startVideoSoon();
        } else {
            stopVideo();
        }
    }

    // endregion

    private static String details(Video video, String author) {
        String text = video.getSecondTitle() != null ? video.getSecondTitle().toString() : "";
        if (author != null && text.startsWith(author)) { // the author has a line of its own
            text = text.substring(author.length());
            int start = 0;
            while (start < text.length() && !Character.isLetterOrDigit(text.charAt(start))) {
                start++;
            }
            text = text.substring(start);
        }
        if (!TextUtils.isEmpty(video.badge)) {
            text = text.isEmpty() ? video.badge : video.badge + " " + Video.TERTIARY_TEXT_DELIM + " " + text;
        }
        return text;
    }

    private void loadArt() {
        Context context = getContext();
        if (mVideo == null || getWidth() == 0 || (context instanceof Activity && !Utils.checkActivity((Activity) context))) {
            return;
        }

        String url = artUrl(mVideo);
        String card = mVideo.getCardImageUrl();
        if (Helpers.equals(url, mArtUrl)) {
            return;
        }
        mArtUrl = url;

        int back = 1 - mFront;
        int width = (int) (getWidth() * ART_WIDTH);
        ArtTarget target = new ArtTarget(back, url, width, getHeight());
        if (mTargets[back] != null) {
            Glide.with(context).clear(mTargets[back]);
        }
        mTargets[back] = target;
        request(url).error(request(card)).into(target);
    }

    private RequestBuilder<Drawable> request(String url) {
        return Glide.with(getContext()).load(url)
                .format(DecodeFormat.PREFER_RGB_565) // half the memory
                .diskCacheStrategy(DiskCacheStrategy.DATA)
                .centerCrop();
    }

    /**
     * A sharper picture than the card's, unless DeArrow or the thumbnail setting asks for another one.
     */
    private String artUrl(Video video) {
        int quality = MainUIData.instance(getContext()).getThumbQuality();
        if (video.altCardImageUrl != null || !video.hasVideo() || video.isLive || video.isUpcoming) {
            return video.getCardImageUrl();
        }
        String url = "https://i.ytimg.com/vi/" + video.videoId + "/hq720.jpg";
        return ClickbaitRemover.updateThumbnail(url, quality);
    }

    private class ArtTarget extends CustomTarget<Drawable> {
        private final int mIndex;
        private final String mUrl;

        ArtTarget(int index, String url, int width, int height) {
            super(width, height);
            mIndex = index;
            mUrl = url;
        }

        @Override
        public void onResourceReady(@NonNull Drawable art, @Nullable Transition<? super Drawable> transition) {
            if (!Helpers.equals(mUrl, mArtUrl)) {
                return;
            }
            mArt[mIndex].setImageDrawable(art);
            mArt[mIndex].animate().alpha(1f).setDuration(FADE_MS).start();
            mArt[1 - mIndex].animate().alpha(0f).setDuration(FADE_MS).start();
            mFront = mIndex;
        }

        @Override
        public void onLoadCleared(@Nullable Drawable placeholder) {
            mArt[mIndex].animate().cancel();
            mArt[mIndex].setAlpha(0f);
            mArt[mIndex].setImageDrawable(null);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        int artWidth = (int) (w * ART_WIDTH);
        for (View view : new View[]{mArt[0], mArt[1], mPlayerFrame, mSideShade}) {
            view.setLayoutParams(new LayoutParams(artWidth, h, Gravity.RIGHT));
        }
        mBottomShade.setLayoutParams(new LayoutParams(w, h / 3, Gravity.BOTTOM));
        mTopShade.setLayoutParams(new LayoutParams(w, FlexUi.dp(getContext(), 104), Gravity.TOP));
        post(this::requestLayout);
        if (mVideo != null) {
            mHandler.removeCallbacks(mLoadArt);
            mHandler.postDelayed(mLoadArt, LOAD_DELAY_MS);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopVideo();
        mHandler.removeCallbacks(mLoadArt);
        mHandler.removeCallbacks(mShowText);
        Context context = getContext();
        if (!(context instanceof Activity) || Utils.checkActivity((Activity) context)) {
            for (ArtTarget target : mTargets) {
                if (target != null) {
                    Glide.with(context).clear(target);
                }
            }
        }
        mArtUrl = null;
    }
}
