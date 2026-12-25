package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

/**
 * Loads the home rows that aren't part of YouTube's own home feed.
 */
class FlexRowsLoader {
    private static final String TAG = FlexRowsLoader.class.getSimpleName();
    private static final int CONTINUE_MAX = 20;
    private static final float WATCHED_MIN = 3;
    private static final float WATCHED_MAX = 95;
    private final Context mContext;
    private final BrowseSection mSection;
    private final List<Disposable> mActions = new ArrayList<>();

    interface OnRow {
        /** @param group null if there's nothing to show */
        void onRow(VideoGroup group);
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
            default:
                Video pinned = findPinned(mContext, key);
                loadGroup(pinned != null ? observePinned(service, pinned) : null,
                        pinned != null ? pinned.getTitle() : null, callback);
                break;
        }
    }

    private Observable<MediaGroup> observePinned(ContentService service, Video item) {
        if (item.channelGroupId != null) {
            return service.getRssFeedObserve(
                    ChannelGroupServiceWrapper.instance(mContext).findChannelIdsForGroup(item.channelGroupId));
        }
        return ChannelUploadsPresenter.instance(mContext).obtainUploadsObservable(item);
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
        VideoStateService service = VideoStateService.instance(mContext);
        List<State> states = service != null ? new ArrayList<>(service.getStates()) : new ArrayList<>();

        for (int i = states.size() - 1; i >= 0; i--) { // newest last
            Video video = states.get(i).video.copy();
            video.badge = states.get(i).video.badge; // the length, which copy() leaves out
            video.sync(states.get(i));
            addUnfinished(found, video);
        }

        if (history != null) {
            for (Video video : VideoGroup.from(history, mSection).getVideos()) {
                addUnfinished(found, video);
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

    static Video findPinned(Context context, String key) {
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
                return pinned != null ? context.getString(R.string.flex_row_pinned, pinned.getTitle()) : null;
        }
    }
}
