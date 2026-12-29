package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;

/**
 * Stands in for the plain layer SmartTube dims the screen with. When SmartTube's screensaver starts,
 * one of {@link FlexSavers} plays. Turning the screen off still means black.
 */
public class FlexAmbientView extends FrameLayout {
    private static final int FADE_MS = 1_200;
    private static final int BACKDROP = 0xFF000000;
    private FlexSaverView mSaver;
    /** Being tried out from Customize home */
    private String mTrying;

    public FlexAmbientView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    /** @return null if this screen has none */
    static FlexAmbientView find(Activity activity) {
        View view = activity != null ? activity.getWindow().getDecorView().findViewById(R.id.dim_container) : null;
        return view instanceof FlexAmbientView ? (FlexAmbientView) view : null;
    }

    /** Until the next button is pressed, like the real thing */
    void tryOut(String kind) {
        mTrying = kind;
        setVisibility(VISIBLE);
    }

    boolean isTryingOut() {
        return mTrying != null && isPlaying();
    }

    boolean isPlaying() {
        return mSaver != null && mSaver.isRunning();
    }

    @Override
    public void setVisibility(int visibility) {
        super.setVisibility(visibility);
        String kind = mTrying != null ? mTrying : new FlexPrefs(getContext()).getSaver();
        if (visibility == VISIBLE && (mTrying != null || canShow(kind))) {
            start(kind);
        } else {
            stop();
        }
    }

    private boolean canShow(String kind) {
        Context context = getContext();
        if (!(context instanceof MotherActivity) || FlexSavers.OFF.equals(kind)) {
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

    private void start(String kind) {
        setBackgroundColor(BACKDROP); // SmartTube sets its own every time
        if (isPlaying()) {
            return;
        }
        if (mSaver == null) {
            mSaver = new FlexSaverView(getContext());
            addView(mSaver, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        mSaver.start(kind, getVideo());
        mSaver.setVisibility(VISIBLE);
        mSaver.setAlpha(0f);
        mSaver.animate().alpha(1f).setDuration(FADE_MS).start();
    }

    private void stop() {
        mTrying = null;
        if (isPlaying()) {
            mSaver.animate().cancel();
            mSaver.setVisibility(GONE);
            mSaver.stop();
        }
    }
}
