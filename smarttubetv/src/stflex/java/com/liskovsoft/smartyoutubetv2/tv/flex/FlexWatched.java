package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * When videos were last watched. Neither SmartTube nor YouTube's history says so, only in which order.<br/>
 * Flex notes the time of what's played here, and of what's new on top of the history since it last looked.
 */
class FlexWatched {
    private static final int KEEP_MAX = 400;
    /** Shown while nothing is known yet, right after an update */
    private static final int UNKNOWN_MAX = 6;
    private static final long HOUR_MS = 60 * 60 * 1_000L;
    static final long DAY_MS = 24 * HOUR_MS;
    // Weeks and longer are too vague
    private static final Pattern AGO = Pattern.compile( // both "2 days ago" and "2d ago"
            "(\\d+) ?(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|days?|d|weeks?|wks?|w) ago");
    private static long sLastLookMs;

    /**
     * Notes what was played since the last call.
     */
    static void note(Context context) {
        VideoStateService service = VideoStateService.instance(context);
        if (service == null) {
            return;
        }
        // States read from the disk have the time of the start
        long since = Math.max(sLastLookMs, service.getSessionStartTimeMs());
        Map<String, Long> times = null;
        FlexPrefs prefs = null;
        for (State state : new ArrayList<>(service.getStates())) {
            if (state.timestamp > since && state.video != null && state.video.videoId != null) {
                if (times == null) {
                    prefs = new FlexPrefs(context);
                    times = prefs.getWatched();
                }
                put(times, state.video.videoId, state.timestamp);
                sLastLookMs = Math.max(sLastLookMs, state.timestamp);
            }
        }
        if (times != null) {
            save(prefs, times);
        }
    }

    /**
     * Whatever was saved since the last call came from the banner, which nobody chose to watch.
     */
    static void skip() {
        sLastLookMs = System.currentTimeMillis();
    }

    /**
     * Notes what was watched on other devices.
     */
    static void noteHistory(Context context, List<Video> history, long nowMs) {
        if (history == null || history.isEmpty()) {
            return;
        }
        FlexPrefs prefs = new FlexPrefs(context);
        String top = prefs.getHistoryTop();
        int known = indexOf(history, top);
        if (known > 0) {
            long since = prefs.getHistoryTopTime();
            Map<String, Long> times = prefs.getWatched();
            for (int i = known - 1; i >= 0; i--) {
                String id = history.get(i).videoId;
                Long time = times.get(id);
                if (id != null && (time == null || time < since)) {
                    put(times, id, nowMs);
                }
            }
            save(prefs, times);
        }
        prefs.setHistoryTop(history.get(0).videoId, nowMs);
    }

    /**
     * The history goes from new to old, so everything above a video from this week is from this week too.
     *
     * @return ids of the videos known to be watched after the given time
     */
    static Set<String> since(List<Video> history, Map<String, Long> times, long sinceMs, long nowMs) {
        Set<String> result = new HashSet<>();
        for (Map.Entry<String, Long> entry : times.entrySet()) {
            if (entry.getValue() >= sinceMs) {
                result.add(entry.getKey());
            }
        }
        if (history == null) {
            return result;
        }

        int last = -1;
        boolean timesKnown = false;
        for (int i = 0; i < history.size(); i++) {
            Video video = history.get(i);
            Long time = times.get(video.videoId);
            timesKnown |= time != null;
            if (time != null && time < sinceMs) {
                break; // and so is the rest
            }
            if (time != null || published(video, nowMs) >= sinceMs) {
                last = i;
            }
        }
        if (last == -1 && !timesKnown) {
            last = Math.min(UNKNOWN_MAX, history.size()) - 1;
        }
        for (int i = 0; i <= last; i++) {
            result.add(history.get(i).videoId);
        }
        return result;
    }

    /**
     * @return the earliest it can have come out, or 0 if that's unknown. It can't have been watched before.
     */
    static long published(Video video, long nowMs) {
        if (video.mediaItem != null && video.mediaItem.getPublishedDate() > 0) {
            return video.mediaItem.getPublishedDate();
        }
        long age = age(video, 1); // rounded down
        return age == -1 ? 0 : nowMs - age;
    }

    /**
     * @param more is added to the number that's shown
     * @return how long ago it came out, or -1 if that's unknown or more than a few weeks
     */
    static long age(Video video, int more) {
        CharSequence details = video.getSecondTitle();
        Matcher matcher = AGO.matcher(details != null ? details : "");
        if (!matcher.find() || matcher.group(1).length() > 3) {
            return -1;
        }
        long unit;
        switch (matcher.group(2).charAt(0)) {
            case 's':
                unit = 1_000L;
                break;
            case 'm':
                unit = 60_000L;
                break;
            case 'h':
                unit = HOUR_MS;
                break;
            case 'd':
                unit = DAY_MS;
                break;
            default:
                unit = 7 * DAY_MS;
                break;
        }
        return (Integer.parseInt(matcher.group(1)) + more) * unit;
    }

    private static int indexOf(List<Video> videos, String id) {
        for (int i = 0; id != null && i < videos.size(); i++) {
            if (id.equals(videos.get(i).videoId)) {
                return i;
            }
        }
        return -1;
    }

    private static void put(Map<String, Long> times, String id, long time) {
        times.remove(id); // to the end
        times.put(id, time);
    }

    private static void save(FlexPrefs prefs, Map<String, Long> times) {
        Map<String, Long> kept = new LinkedHashMap<>();
        int skip = times.size() - KEEP_MAX;
        for (Map.Entry<String, Long> entry : times.entrySet()) {
            if (skip-- <= 0) {
                kept.put(entry.getKey(), entry.getValue());
            }
        }
        prefs.setWatched(kept);
    }
}
