package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.liskovsoft.googlecommon.common.helpers.ServiceHelper;
import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

/**
 * Got 30 minutes? Finds videos that fill the time there is, plays them one after the other and stops.
 */
class FlexTime {
    private static final String TAG = FlexTime.class.getSimpleName();
    static final String WATCH_LATER = "watchlater";
    /** Where videos can come from, besides playlists and channels that were picked */
    static final String[] SOURCES = {WATCH_LATER, FlexPrefs.ROW_SUBSCRIPTIONS, FlexPrefs.ROW_CATCH_UP,
            FlexPrefs.ROW_CONTINUE, FlexPrefs.ROW_RECOMMENDED};
    static final int[] MINUTES = {10, 15, 20, 30, 45, 60};
    /** A lineup can be this much longer or shorter. A closer one is looked for first. */
    static final int SLACK_MINUTES = 5;
    private static final int CLOSE_MINUTES = 2;
    static final int VIDEOS_MAX = 12;
    private static final int CANDIDATES_MAX = 300;
    private static final int SHORTEST_SECONDS = 30;
    private static final float WATCHED_MAX = 95;
    private static final String WATCH_LATER_CHANNEL = "VLWL";
    private static final int PAGES_MAX = 8;
    private static final int TIMEOUT_MS = 20_000;
    private final Context mContext;
    private final FlexRowsLoader mRows;
    private final List<Disposable> mActions = new ArrayList<>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    /** Tests put their own here: source to videos */
    static Map<String, List<Video>> sTestVideos;

    interface OnVideos {
        /** Comes once, with an empty list if there's nothing */
        void onVideos(List<Video> videos);
    }

    FlexTime(Context context) {
        mContext = context;
        mRows = new FlexRowsLoader(context, null);
    }

    void dispose() {
        mHandler.removeCallbacksAndMessages(null);
        mRows.dispose();
        RxHelper.disposeActions(mActions);
    }

    // region Loading

    static String title(Context context, String source) {
        return WATCH_LATER.equals(source) ? context.getString(R.string.flex_watch_later) : FlexRowsLoader.title(context, source);
    }

    /** @param item a playlist, channel or group that was picked, or null for one of the sources above */
    void load(String source, Video item, OnVideos callback) {
        boolean[] done = new boolean[1];
        OnVideos once = videos -> {
            if (!done[0]) {
                done[0] = true;
                callback.onVideos(videos);
            }
        };
        if (sTestVideos != null) {
            List<Video> videos = sTestVideos.get(source);
            mHandler.post(() -> once.onVideos(videos != null ? videos : Collections.emptyList()));
            return;
        }

        List<Video> found = new ArrayList<>();
        mHandler.postDelayed(() -> once.onVideos(found), TIMEOUT_MS); // with what there is by then
        ContentService service = YouTubeServiceManager.instance().getContentService();
        boolean signed = YouTubeServiceManager.instance().getSignInService().isSigned();
        FlexRowsLoader.OnRow onRow = row -> once.onVideos(row != null ? new ArrayList<>(row.getVideos()) : Collections.emptyList());

        if (item != null) {
            if (item.channelGroupId != null) {
                mRows.loadItem(item, onRow);
            } else {
                loadPages(service, mRows.open(item), found, PAGES_MAX, once);
            }
            return;
        }
        switch (source) {
            case WATCH_LATER:
                if (signed) {
                    Video watchLater = new Video();
                    watchLater.channelId = WATCH_LATER_CHANNEL;
                    loadPages(service, service.getGroupObserve(SimpleMediaItem.from(watchLater)), found, PAGES_MAX, once);
                } else {
                    once.onVideos(found);
                }
                break;
            case FlexPrefs.ROW_SUBSCRIPTIONS:
                if (signed) {
                    loadPages(service, service.getSubscriptionsObserve(), found, 2, once);
                } else {
                    once.onVideos(found);
                }
                break;
            case FlexPrefs.ROW_RECOMMENDED:
                loadPages(service, service.getRecommendedObserve(), found, 2, once);
                break;
            default:
                mRows.load(source, onRow);
                break;
        }
    }

    private void loadPages(ContentService service, Observable<MediaGroup> source, List<Video> found, int pages, OnVideos callback) {
        if (source == null) {
            callback.onVideos(found);
            return;
        }
        MediaGroup[] last = new MediaGroup[1];
        mActions.add(source.subscribe(
                group -> {
                    found.addAll(VideoGroup.from(group).getVideos());
                    last[0] = group;
                },
                error -> {
                    Log.e(TAG, "Can't load videos: %s", error.getMessage());
                    callback.onVideos(found);
                },
                () -> {
                    if (pages > 1 && last[0] != null && last[0].getNextPageKey() != null && found.size() < CANDIDATES_MAX) {
                        loadPages(service, service.continueGroupObserve(last[0]), found, pages - 1, callback);
                    } else {
                        callback.onVideos(found);
                    }
                }));
    }

    // endregion

    // region Choosing

    /** One from each source in turn, so that none of them fills the lineup by itself */
    static List<Video> mix(List<List<Video>> sources) {
        List<Video> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        boolean more = true;
        for (int i = 0; more && result.size() < CANDIDATES_MAX; i++) {
            more = false;
            for (List<Video> videos : sources) {
                if (i < videos.size()) {
                    more = true;
                    Video video = videos.get(i);
                    if (isGood(video) && seen.add(video.videoId)) {
                        result.add(video);
                    }
                }
            }
        }
        return result;
    }

    private static boolean isGood(Video video) {
        return video != null && video.videoId != null && !video.isLive && !video.isUpcoming && !video.isShorts
                && video.percentWatched < WATCHED_MAX && leftMs(video) >= SHORTEST_SECONDS * 1_000;
    }

    static long lengthMs(Video video) {
        return video.getDurationMs() > 0 ? video.getDurationMs() : ServiceHelper.timeTextToMillis(video.badge);
    }

    /** What's still to be watched */
    static long leftMs(Video video) {
        long length = lengthMs(video);
        // The player goes on where it stopped. It ignores the first few percent, which may have been a mistake.
        return length <= 0 || video.percentWatched <= Video.MIN_WATCHED_PERCENT || video.percentWatched >= 100 ? length :
                (long) (length * (1 - video.percentWatched / 100));
    }

    static long totalMs(List<Video> videos) {
        long result = 0;
        for (Video video : videos) {
            result += leftMs(video);
        }
        return result;
    }

    /** Twice the speed is twice as much to watch. Speeds that differ by channel or video aren't known up front. */
    static float getSpeed(Context context) {
        PlayerData data = PlayerData.instance(context);
        float speed = data.isAllSpeedEnabled() ? data.getSpeed() : 1;
        return speed > 0 ? speed : 1;
    }

    /**
     * The first videos in the list that fill the time between them. If there aren't any, as much as there is.
     */
    static List<Video> choose(List<Video> videos, int minutes, float speed) {
        List<Video> result = choose(videos, minutes, 0, VIDEOS_MAX, speed);
        if (result != null) {
            return result;
        }
        int[] lengths = lengths(videos, speed);
        int limit = (minutes + SLACK_MINUTES) * 60;
        byte[][] needed = count(lengths, limit);
        for (int most = limit; most > 0; most--) {
            if (needed[0][most] <= VIDEOS_MAX) {
                return get(videos, pick(lengths, needed, most, most, VIDEOS_MAX));
            }
        }
        return Collections.emptyList();
    }

    /**
     * @param taken milliseconds that others in the lineup already fill
     * @return at least one video, or null if none fit
     */
    static List<Video> choose(List<Video> videos, int minutes, long taken, int max, float speed) {
        int[] lengths = lengths(videos, speed);
        int spent = (int) (taken / speed / 1_000);
        int limit = (minutes + SLACK_MINUTES) * 60 - spent;
        if (limit <= 0) {
            return null;
        }
        byte[][] needed = count(lengths, limit);
        for (int slack : new int[]{CLOSE_MINUTES, SLACK_MINUTES}) {
            List<Integer> found = pick(lengths, needed, Math.max(1, (minutes - slack) * 60 - spent), (minutes + slack) * 60 - spent, max);
            if (found != null) {
                return get(videos, found);
            }
        }
        return null;
    }

    private static List<Video> get(List<Video> videos, List<Integer> positions) {
        List<Video> result = new ArrayList<>();
        for (int position : positions) {
            result.add(videos.get(position));
        }
        return result;
    }

    private static int[] lengths(List<Video> videos, float speed) {
        int[] result = new int[videos.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = Math.max(1, (int) (leftMs(videos.get(i)) / speed / 1_000));
        }
        return result;
    }

    /**
     * @return [from][seconds]: the least number of videos, counting from that one on, that take exactly that long.
     * Byte.MAX_VALUE if they can't.
     */
    private static byte[][] count(int[] lengths, int limit) {
        byte[][] needed = new byte[lengths.length + 1][limit + 1];
        Arrays.fill(needed[lengths.length], Byte.MAX_VALUE);
        needed[lengths.length][0] = 0;
        for (int i = lengths.length - 1; i >= 0; i--) {
            byte[] without = needed[i + 1];
            byte[] with = needed[i];
            System.arraycopy(without, 0, with, 0, limit + 1);
            for (int seconds = lengths[i]; seconds <= limit; seconds++) {
                byte before = without[seconds - lengths[i]];
                if (before != Byte.MAX_VALUE && before + 1 < with[seconds]) {
                    with[seconds] = (byte) (before + 1);
                }
            }
        }
        return needed;
    }

    /** Takes each video in turn if the ones after it can still fill the rest */
    private static List<Integer> pick(int[] lengths, byte[][] needed, int from, int to, int max) {
        if (to < from || !canFill(needed[0], from, to, max)) {
            return null;
        }
        List<Integer> result = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < lengths.length && total < from; i++) {
            int next = total + lengths[i];
            if (next <= to && canFill(needed[i + 1], from - next, to - next, max - result.size() - 1)) {
                result.add(i);
                total = next;
            }
        }
        return result;
    }

    private static boolean canFill(byte[] needed, int from, int to, int max) {
        for (int seconds = Math.max(0, from); seconds <= to && seconds < needed.length; seconds++) {
            if (needed[seconds] <= max) {
                return true;
            }
        }
        return false;
    }

    // endregion

    static void play(Context context, List<Video> videos) {
        List<Video> lineup = new ArrayList<>();
        for (Video video : videos) {
            Video copy = video.copy();
            copy.badge = video.badge;
            copy.setGroup(null); // or the player would go by the list it came from
            lineup.add(copy);
        }
        // With this, SmartTube treats the queue like anything else, and would close after the first video
        boolean strict = PlayerTweaksData.instance(context).isQueueRespectsPlaybackMode();
        for (int i = 0; i < lineup.size(); i++) {
            lineup.get(i).finishOnEnded = !strict || i == lineup.size() - 1;
        }

        Playlist queue = Playlist.instance();
        for (Video video : lineup) {
            queue.remove(video);
        }
        queue.clearPosition(); // so that all of them go to the end, and nothing else comes between them
        for (Video video : lineup) {
            queue.add(video);
        }
        Video first = lineup.get(0);
        queue.setCurrent(first);
        first.fromQueue = true; // it has its place already
        PlaybackPresenter.instance(context).openVideo(first);
    }

    static String format(Context context, long ms) {
        int minutes = ms > 0 ? (int) Math.max(1, Math.round(ms / 60_000.0)) : 0;
        return minutes < 60 ? context.getString(R.string.flex_time_minutes, minutes) :
                minutes % 60 == 0 ? context.getString(R.string.flex_time_hours, minutes / 60) :
                context.getString(R.string.flex_time_hours_minutes, minutes / 60, minutes % 60);
    }
}
