package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;

import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView;

import java.lang.reflect.Field;

/**
 * SmartTube's small player, minus the paid promotion notice. That one stays in the full player.
 */
@SuppressLint("ViewConstructor")
class FlexBannerPlayer extends EmbedPlayerView {
    private static final String TAG = FlexBannerPlayer.class.getSimpleName();
    private final Runnable mOnShown;
    private boolean mShown;
    private boolean mNoticeHeld;

    /**
     * @param onShown called once the picture appears
     */
    FlexBannerPlayer(Context context, Runnable onShown) {
        super(context);
        mOnShown = onShown;
    }

    @Override
    public void setAlpha(float alpha) {
        super.setAlpha(alpha);
        if (alpha == 1 && !mShown && mOnShown != null) {
            mShown = true;
            mOnShown.run();
        }
    }

    @Override
    public void openVideo(Video video) {
        if (!mNoticeHeld && SponsorBlockData.instance(getContext()).isPaidContentNotificationEnabled()) {
            mNoticeHeld = setNotice(false);
        }
        super.openVideo(video);
    }

    @Override
    public void finish() {
        super.finish();
        if (mNoticeHeld) {
            mNoticeHeld = false;
            setNotice(true);
        }
    }

    /**
     * SmartTube shows the notice for any player. Its switch is held here without saving it,
     * so the choice in the settings stays as it is whatever happens to the app.
     */
    private boolean setNotice(boolean enabled) {
        try {
            Field field = SponsorBlockData.class.getDeclaredField("mIsPaidContentNotificationEnabled");
            field.setAccessible(true);
            field.setBoolean(SponsorBlockData.instance(getContext()), enabled);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.e(TAG, "Can't hold the notice: %s", e.getMessage());
            return false;
        }
    }
}
