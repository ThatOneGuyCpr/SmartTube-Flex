package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;

import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.prefs.SponsorBlockData;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * SmartTube's small player, for a look at a video that nobody chose to watch. It leaves no traces:
 * SmartTube would put the video in the playback queue, forget how far a short or finished one was watched,
 * show its paid promotion notice, and keep the screen from dimming.
 */
@SuppressLint("ViewConstructor")
class FlexBannerPlayer extends EmbedPlayerView {
    private static final String TAG = FlexBannerPlayer.class.getSimpleName();
    private final Runnable mOnShown;
    private boolean mShown;
    private boolean mNoticeHeld;
    private List<Video> mQueue;
    private Video mQueueCurrent;
    private List<State> mStates;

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
        Playlist playlist = Playlist.instance();
        List<Video> queue = new ArrayList<>(playlist.getAll());
        Video current = playlist.getCurrent();
        VideoStateService service = VideoStateService.instance(getContext());
        List<State> states = service != null ? new ArrayList<>(service.getStates()) : null;

        super.openVideo(video != null ? video.copy() : null); // the card keeps its progress

        if (isEngineInitialized()) { // it steps back while something plays in the background
            mQueue = queue;
            mQueueCurrent = current;
            mStates = states;
        }
    }

    @Override
    public void finish() {
        setMute(true); // SmartTube saves nothing about muted previews
        super.finish();
        if (mNoticeHeld) {
            mNoticeHeld = false;
            setNotice(true);
        }
        if (mQueue != null) {
            restore();
        }
    }

    private void restore() {
        List<Video> queue = mQueue;
        mQueue = null;
        Playlist playlist = Playlist.instance();
        playlist.clear();
        playlist.addAll(queue);
        if (mQueueCurrent != null) {
            playlist.setCurrent(mQueueCurrent);
        }

        VideoStateService service = VideoStateService.instance(getContext());
        if (service != null && mStates != null && !isSame(mStates, service.getStates())) {
            service.getStates().clear();
            service.getStates().addAll(mStates);
            service.persistNow();
        }
        mStates = null;
        FlexWatched.skip();

        // With sound it counts as watching, which holds back the screensaver
        if (getContext() instanceof MotherActivity && ((MotherActivity) getContext()).getScreensaverManager() != null) {
            ((MotherActivity) getContext()).getScreensaverManager().enableChecked();
        }
    }

    /** States are equal if they're about the same video, however far it got. */
    private static boolean isSame(List<State> first, List<State> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int i = 0; i < first.size(); i++) {
            if (first.get(i) != second.get(i)) {
                return false;
            }
        }
        return true;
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
