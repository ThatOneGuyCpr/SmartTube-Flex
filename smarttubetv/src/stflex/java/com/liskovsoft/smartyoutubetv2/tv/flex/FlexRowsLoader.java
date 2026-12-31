package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SimpleMediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.common.prefs.BlockedChannelData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

/**
 * Loads the home rows that aren't part of YouTube's own home feed.
 */
class FlexRowsLoader {
    private static final String TAG = FlexRowsLoader.class.getSimpleName();
    private static final int CONTINUE_MAX = 20;
    private static final float WATCHED_MIN = 3;
    private static final int CATCH_UP_CHANNELS = 8;
    private static final int CATCH_UP_PER_CHANNEL = 4;
    private static final int CATCH_UP_MAX = 20;
    private static final long CATCH_UP_AGE_MS = 10 * 24 * 60 * 60 * 1_000L;
    private static final int PAGES_MAX = 12;
    private static final float WATCHED_MAX = 95;
    private final Context mContext;
    private final BrowseSection mSection;
    private final List<Disposable> mActions = new ArrayList<>();

    interface OnRow {
        /** @param group null if there's nothing to show */
        void onRow(VideoGroup group);
    }

    private interface OnVideos {
        void onVideos(List<Video> videos);
    }

    FlexRowsLoader(Context context, BrowseSection section) {
        mContext = context;
        mSection = section;
    }

    void dispose() {
        RxHelper.disposeActions(mActions);
    }

    void load(String key, OnRow callback) {
        ContentService service = YouTubeServiceManager.instance().getContentService();
        String title = title(mContext, key);
        boolean signed = YouTubeServiceManager.instance().getSignInService().isSigned();

        switch (key) {
            case FlexPrefs.ROW_CONTINUE:
                loadContinue(service, signed, title, callback);
                break;
            case FlexPrefs.ROW_SUBSCRIPTIONS:
                loadGroup(signed ? service.getSubscriptionsObserve() : null, title, callback);
                break;
            case FlexPrefs.ROW_HISTORY:
                loadGroup(signed ? service.getHistoryObserve() : null, title, callback);
                break;
            case FlexPrefs.ROW_TRENDING:
                loadFirst(service.getTrendingObserve(), title, callback);
                break;
            case FlexPrefs.ROW_MUSIC:
                loadFirst(service.getMusicObserve(), title, callback);
                break;
            case FlexPrefs.ROW_GAMING:
                loadFirst(service.getGamingObserve(), title, callback);
                break;
            case FlexPrefs.ROW_NEWS:
                loadFirst(service.getNewsObserve(), title, callback);
                break;
            case FlexPrefs.ROW_CATCH_UP:
                loadCatchUp(service, signed, title, callback);
                break;
            default:
                Video pinned = findPinned(mContext, key);
                if (pinned != null) {
                    loadItem(pinned, callback);
                } else {
                    callback.onRow(null);
                }
                break;
        }
    }

    /** A channel, a playlist or a subscription group */
    void loadItem(Video item, OnRow callback) {
        if (item.channelGroupId != null) {
            loadChannelGroup(YouTubeServiceManager.instance().getContentService(), item, callback);
        } else {
            loadGroup(open(item), item.getTitle(), callback);
        }
    }

    Observable<MediaGroup> open(Video item) {
        return ChannelUploadsPresenter.instance(mContext).obtainUploadsObservable(item);
    }

    private void loadChannelGroup(ContentService service, Video item, OnRow callback) {
        String[] ids = ChannelGroupServiceWrapper.instance(mContext).findChannelIdsForGroup(item.channelGroupId);
        if (ids == null || ids.length == 0) {
            callback.onRow(null);
            return;
        }
        loadFeed(service, Arrays.asList(ids), videos -> callback.onRow(videos.isEmpty() ? null : toList(videos, item.getTitle())));
    }

    private void loadGroup(Observable<MediaGroup> source, String title, OnRow callback) {
        if (source == null) {
            callback.onRow(null);
            return;
        }

        boolean[] done = new boolean[1];
        mActions.add(source.subscribe(
                group -> {
                    if (!done[0]) { // later pages arrive as the row is scrolled
                        done[0] = true;
                        callback.onRow(toRow(group, title));
                    }
                },
                error -> finish(done, error, callback),
                () -> finish(done, null, callback)));
    }

    private void loadFirst(Observable<List<MediaGroup>> source, String title, OnRow callback) {
        boolean[] done = new boolean[1];
        mActions.add(source.subscribe(
                groups -> {
                    for (MediaGroup group : groups) {
                        if (!done[0] && !group.isEmpty()) {
                            done[0] = true;
                            callback.onRow(toRow(group, title));
                        }
                    }
                },
                error -> finish(done, error, callback),
                () -> finish(done, null, callback)));
    }

    private void loadContinue(ContentService service, boolean signed, String title, OnRow callback) {
        if (!signed) {
            callback.onRow(toContinue(null, title));
            return;
        }

        boolean[] done = new boolean[1];
        mActions.add(service.getHistoryObserve().subscribe(
                group -> {
                    if (!done[0]) {
                        done[0] = true;
                        callback.onRow(toContinue(group, title));
                    }
                },
                error -> {
                    if (!done[0]) {
                        done[0] = true;
                        Log.e(TAG, "History error: %s", error.getMessage());
                        callback.onRow(toContinue(null, title));
                    }
                },
                () -> {
                    if (!done[0]) {
                        done[0] = true;
                        callback.onRow(toContinue(null, title));
                    }
                }));
    }

    private static void finish(boolean[] done, Throwable error, OnRow callback) {
        if (error != null) {
            Log.e(TAG, "Row error: %s", error.getMessage());
        }
        if (!done[0]) {
            done[0] = true;
            callback.onRow(null);
        }
    }

    private VideoGroup toRow(MediaGroup source, String title) {
        VideoGroup row = VideoGroup.from(source, mSection);
        row.setTitle(title);
        return row.isEmpty() ? null : row;
    }

    /**
     * Unfinished videos: what was played on this device first, then the rest of the account's history.
     */
    private VideoGroup toContinue(MediaGroup history, String title) {
        Map<String, Video> found = new LinkedHashMap<>();
        List<Video> watched = history != null ? VideoGroup.from(history, mSection).getVideos() : null;
        long now = System.currentTimeMillis();
        FlexWatched.note(mContext);
        FlexWatched.noteHistory(mContext, watched, now);
        FlexPrefs prefs = new FlexPrefs(mContext);
        int days = prefs.getContinueDays();
        Set<String> recent = days > 0 ?
                FlexWatched.since(watched != null ? watched : FlexCatchUp.seen(mContext, null), prefs.getWatched(), now - days * FlexWatched.DAY_MS, now) : null;
        BlockedChannelData blocked = BlockedChannelData.instance(mContext);
        VideoStateService service = VideoStateService.instance(mContext);
        List<State> states = service != null ? new ArrayList<>(service.getStates()) : new ArrayList<>();

        for (int i = states.size() - 1; i >= 0; i--) { // newest last
            Video video = states.get(i).video;
            if ((recent != null && !recent.contains(video.videoId)) || blocked.containsChannel(video.channelId, video.getAuthor())) {
                continue;
            }
            video = video.copy();
            video.badge = states.get(i).video.badge; // the length, which copy() leaves out
            video.sync(states.get(i));
            addUnfinished(found, video);
        }

        if (watched != null) {
            for (Video video : watched) {
                if (recent == null || recent.contains(video.videoId)) {
                    addUnfinished(found, video);
                }
            }
        }

        if (found.isEmpty()) {
            return null;
        }

        VideoGroup row = VideoGroup.from(new ArrayList<>(found.values()), mSection, -1);
        row.setId(row.hashCode());
        row.setTitle(title);
        return row;
    }

    private static void addUnfinished(Map<String, Video> found, Video video) {
        if (video.videoId == null || video.getTitle() == null || found.containsKey(video.videoId) || found.size() >= CONTINUE_MAX) {
            return;
        }
        if (video.isLive || video.isUpcoming || video.isShorts) {
            return;
        }
        if (video.percentWatched >= WATCHED_MIN && video.percentWatched < WATCHED_MAX) {
            found.put(video.videoId, video);
        }
    }

    // region Catch me up

    /**
     * New uploads from the channels that come up most in the history, topped up with the last ones visited.
     */
    private void loadCatchUp(ContentService service, boolean signed, String title, OnRow callback) {
        if (!signed) {
            loadUploads(service, topChannels(null), watched(null), title, callback);
            return;
        }

        boolean[] done = new boolean[1];
        mActions.add(service.getHistoryObserve().subscribe(
                group -> {
                    if (!done[0]) {
                        done[0] = true;
                        fillChannels(service, VideoGroup.from(group, mSection).getVideos(), title, callback);
                    }
                },
                error -> {
                    if (!done[0]) {
                        done[0] = true;
                        fillChannels(service, null, title, callback);
                    }
                },
                () -> {
                    if (!done[0]) {
                        done[0] = true;
                        fillChannels(service, null, title, callback);
                    }
                }));
    }

    private void fillChannels(ContentService service, List<Video> history, String title, OnRow callback) {
        List<String> channels = topChannels(history);
        Set<String> watched = watched(history);
        if (channels.size() >= CATCH_UP_CHANNELS) {
            loadUploads(service, channels, watched, title, callback);
            return;
        }

        boolean[] done = new boolean[1];
        mActions.add(service.getSubscribedChannelsByLastViewedObserve().subscribe(
                group -> {
                    if (!done[0]) {
                        done[0] = true;
                        for (Video channel : VideoGroup.from(group, mSection).getVideos()) {
                            if (channel.channelId != null && !channels.contains(channel.channelId)
                                    && !new FlexPrefs(mContext).getCatchUpOff().containsKey(channel.channelId)
                                    && channels.size() < CATCH_UP_CHANNELS) {
                                channels.add(channel.channelId);
                            }
                        }
                        loadUploads(service, channels, watched, title, callback);
                    }
                },
                error -> {
                    if (!done[0]) {
                        done[0] = true;
                        loadUploads(service, channels, watched, title, callback);
                    }
                },
                () -> {
                    if (!done[0]) {
                        done[0] = true;
                        loadUploads(service, channels, watched, title, callback);
                    }
                }));
    }

    private void loadUploads(ContentService service, List<String> channels, Set<String> watched, String title, OnRow callback) {
        if (channels.isEmpty()) {
            callback.onRow(null);
            return;
        }

        loadFeed(service, channels, uploads -> {
            List<Video> videos = pickNew(uploads, watched, System.currentTimeMillis());
            callback.onRow(videos.isEmpty() ? null : toList(videos, title));
        });
    }

    /** New videos from channels, newest first */
    private void loadFeed(ContentService service, List<String> channels, OnVideos callback) {
        boolean[] done = new boolean[1];
        Runnable usePages = () -> {
            if (!done[0]) {
                done[0] = true;
                loadPages(service, channels, callback);
            }
        };
        mActions.add(service.getRssFeedObserve(channels.toArray(new String[0])).subscribe(
                group -> {
                    if (isEmpty(group)) {
                        usePages.run();
                    } else if (!done[0]) {
                        done[0] = true;
                        callback.onVideos(new ArrayList<>(VideoGroup.from(group, mSection).getVideos()));
                    }
                },
                error -> usePages.run(),
                usePages::run));
    }

    /**
     * The same from the channels' own pages, for when YouTube's feeds are down. That happens for hours at a time,
     * and SmartTube returns an empty list then.
     */
    private void loadPages(ContentService service, List<String> channels, OnVideos callback) {
        List<Observable<List<Video>>> pages = new ArrayList<>();
        for (String id : channels.subList(0, Math.min(PAGES_MAX, channels.size()))) {
            Video channel = new Video();
            channel.channelId = id;
            pages.add(service.getGroupObserve(SimpleMediaItem.from(channel))
                    .take(1)
                    .map(group -> {
                        List<Video> videos = new ArrayList<>(VideoGroup.from(group, mSection).getVideos());
                        for (Video video : videos) {
                            if (video.channelId == null) {
                                video.channelId = id;
                            }
                        }
                        return videos;
                    })
                    .onErrorReturnItem(Collections.emptyList()));
        }
        mActions.add(Observable.merge(pages).toList().subscribe(
                lists -> {
                    Map<Video, Long> ages = new IdentityHashMap<>();
                    for (List<Video> videos : lists) {
                        for (Video video : videos) {
                            long age = FlexWatched.age(video, 0);
                            if (age != -1) {
                                ages.put(video, age);
                            }
                        }
                    }
                    List<Video> result = new ArrayList<>();
                    for (List<Video> videos : lists) { // in the page's order, which the sorting keeps
                        for (Video video : videos) {
                            if (ages.containsKey(video)) {
                                result.add(video);
                            }
                        }
                    }
                    Collections.sort(result, (first, second) -> Long.compare(ages.get(first), ages.get(second)));
                    callback.onVideos(result);
                },
                error -> {
                    Log.e(TAG, "Can't load the channels: %s", error.getMessage());
                    callback.onVideos(Collections.emptyList());
                }));
    }

    private static boolean isEmpty(MediaGroup group) {
        return group == null || group.getMediaItems() == null || group.getMediaItems().isEmpty();
    }

    private static long published(Video video, long nowMs) {
        if (video.mediaItem != null && video.mediaItem.getPublishedDate() > 0) {
            return video.mediaItem.getPublishedDate();
        }
        long age = FlexWatched.age(video, 0);
        return age != -1 ? nowMs - age : 0;
    }

    private VideoGroup toList(List<Video> videos, String title) {
        VideoGroup row = VideoGroup.from(videos, mSection, -1);
        row.setId(row.hashCode());
        row.setTitle(title);
        return row;
    }

    /**
     * Newest first. No channel gets to fill the row on its own.
     */
    static List<Video> pickNew(List<Video> uploads, Set<String> watched, long nowMs) {
        List<Video> result = new ArrayList<>();
        Map<String, Integer> perChannel = new HashMap<>();
        if (uploads == null) {
            return result;
        }
        for (Video video : uploads) {
            long published = published(video, nowMs);
            String channel = video.channelId != null ? video.channelId : String.valueOf(video.getAuthor());
            Integer count = perChannel.get(channel);
            if (result.size() < CATCH_UP_MAX && video.videoId != null && !watched.contains(video.videoId)
                    && nowMs - published < CATCH_UP_AGE_MS && video.percentWatched < WATCHED_MIN
                    && !video.isShorts && !video.isUpcoming && (count == null || count < CATCH_UP_PER_CHANNEL)) {
                perChannel.put(channel, count == null ? 1 : count + 1);
                result.add(video);
            }
        }
        return result;
    }

    private List<String> topChannels(List<Video> history) {
        Set<String> off = new FlexPrefs(mContext).getCatchUpOff().keySet();
        List<String> result = topChannels(FlexCatchUp.seen(mContext, history), CATCH_UP_CHANNELS + off.size());
        result.removeAll(off);
        return new ArrayList<>(result.subList(0, Math.min(CATCH_UP_CHANNELS, result.size())));
    }

    /** The most watched first */
    static List<String> topChannels(List<Video> seen, int max) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Video video : seen) {
            if (video != null && video.channelId != null && !video.isShorts) {
                Integer count = counts.get(video.channelId);
                counts.put(video.channelId, count == null ? 1 : count + 1);
            }
        }
        List<String> result = new ArrayList<>(counts.keySet());
        Collections.sort(result, (first, second) -> counts.get(second) - counts.get(first));
        return new ArrayList<>(result.subList(0, Math.min(max, result.size())));
    }

    /** A few seconds in the banner don't count */
    static boolean isWatched(State state) {
        return state.video != null && (state.durationMs <= 0 || state.positionMs * 100f / state.durationMs >= WATCHED_MIN);
    }

    private Set<String> watched(List<Video> history) {
        Set<String> result = new HashSet<>();
        if (history != null) {
            for (Video video : history) {
                result.add(video.videoId);
            }
        }
        VideoStateService service = VideoStateService.instance(mContext);
        if (service != null) {
            for (State state : new ArrayList<>(service.getStates())) {
                if (isWatched(state)) {
                    result.add(state.video.videoId);
                }
            }
        }
        return result;
    }

    // endregion

    static Video findPinned(Context context, String key) {
        if (key.startsWith(FlexPrefs.ROW_OWN_PREFIX)) {
            return FlexOwnRows.find(context, key);
        }
        if (key.startsWith(FlexPrefs.ROW_PIN_PREFIX)) {
            for (Video item : SidebarService.instance(context).getPinnedItems()) {
                if (item != null && item.sectionId == -1 && key.equals(pinKey(item))) {
                    return item;
                }
            }
        }
        return null;
    }

    static String pinKey(Video item) {
        return FlexPrefs.ROW_PIN_PREFIX + item.getId();
    }

    /**
     * @return null for a pinned item that's no longer pinned
     */
    static String title(Context context, String key) {
        switch (key) {
            case FlexPrefs.ROW_BANNER:
                return context.getString(R.string.flex_row_banner);
            case FlexPrefs.ROW_CONTINUE:
                return context.getString(R.string.flex_row_continue);
            case FlexPrefs.ROW_CATCH_UP:
                return context.getString(R.string.flex_row_catch_up);
            case FlexPrefs.ROW_SUBSCRIPTIONS:
                return context.getString(R.string.header_subscriptions);
            case FlexPrefs.ROW_RECOMMENDED:
                return context.getString(R.string.flex_row_recommended);
            case FlexPrefs.ROW_SHORTS:
                return context.getString(R.string.header_shorts);
            case FlexPrefs.ROW_HISTORY:
                return context.getString(R.string.header_history);
            case FlexPrefs.ROW_TRENDING:
                return context.getString(R.string.header_trending);
            case FlexPrefs.ROW_MUSIC:
                return context.getString(R.string.header_music);
            case FlexPrefs.ROW_GAMING:
                return context.getString(R.string.header_gaming);
            case FlexPrefs.ROW_NEWS:
                return context.getString(R.string.header_news);
            default:
                Video pinned = findPinned(context, key);
                if (pinned != null && key.startsWith(FlexPrefs.ROW_OWN_PREFIX)) {
                    return pinned.getTitle();
                }
                return pinned != null ? context.getString(R.string.flex_row_pinned, pinned.getTitle()) : null;
        }
    }
}
