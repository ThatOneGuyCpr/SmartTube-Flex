package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

/**
 * The channels left out of Catch me up.
 */
class FlexCatchUp {
    private static final String TAG = FlexCatchUp.class.getSimpleName();
    private static final int CHOICES_MAX = 40;

    private interface OnVideos {
        void onVideos(List<Video> videos);
    }

    /**
     * A checklist: channels that are out first, then the most watched, then subscriptions.
     */
    static void show(Context context, Runnable onChange) {
        ContentService service = YouTubeServiceManager.instance().getContentService();
        if (!YouTubeServiceManager.instance().getSignInService().isSigned()) {
            choose(context, null, null, onChange);
            return;
        }
        MessageHelpers.showMessage(context, R.string.wait_data_loading);
        load(service.getHistoryObserve(), history ->
                load(service.getSubscribedChannelsByLastViewedObserve(), channels ->
                        choose(context, history, channels, onChange)));
    }

    private static void load(Observable<MediaGroup> source, OnVideos callback) {
        boolean[] done = new boolean[1];
        Disposable action = source.subscribe(
                group -> {
                    if (!done[0]) {
                        done[0] = true;
                        callback.onVideos(VideoGroup.from(group).getVideos());
                    }
                },
                error -> {
                    Log.e(TAG, "Can't load the channels: %s", error.getMessage());
                    if (!done[0]) {
                        done[0] = true;
                        callback.onVideos(null);
                    }
                },
                () -> {
                    if (!done[0]) {
                        done[0] = true;
                        callback.onVideos(null);
                    }
                });
    }

    private static void choose(Context context, List<Video> history, List<Video> channels, Runnable onChange) {
        Map<String, String> names = choices(context, history, channels);
        if (names.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.nothing_found);
            return;
        }

        FlexPrefs prefs = new FlexPrefs(context);
        List<OptionItem> options = new ArrayList<>();
        for (Map.Entry<String, String> entry : names.entrySet()) {
            options.add(UiOptionItem.from(entry.getValue(), option -> {
                set(context, entry.getKey(), entry.getValue(), option.isSelected());
                onChange.run();
            }, !prefs.getCatchUpOff().containsKey(entry.getKey())));
        }
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendCheckedCategory(context.getString(R.string.flex_catch_up_channels), options);
        dialog.showDialog(context.getString(R.string.flex_catch_up_channels));
    }

    private static Map<String, String> choices(Context context, List<Video> history, List<Video> channels) {
        Map<String, String> result = new LinkedHashMap<>(new FlexPrefs(context).getCatchUpOff());
        List<Video> seen = seen(context, history);
        Map<String, String> names = new LinkedHashMap<>();
        for (Video video : seen) {
            if (video.channelId != null && video.getAuthor() != null && !names.containsKey(video.channelId)) {
                names.put(video.channelId, video.getAuthor());
            }
        }
        for (String id : FlexRowsLoader.topChannels(seen, CHOICES_MAX)) {
            if (names.containsKey(id) && !result.containsKey(id)) {
                result.put(id, names.get(id));
            }
        }
        if (channels != null) {
            for (Video channel : channels) {
                if (channel.channelId != null && channel.getTitle() != null && !result.containsKey(channel.channelId)
                        && result.size() < CHOICES_MAX) {
                    result.put(channel.channelId, channel.getTitle());
                }
            }
        }
        return result;
    }

    /**
     * @return what was watched, on any device and then on this one, newest first
     */
    static List<Video> seen(Context context, List<Video> history) {
        List<Video> result = new ArrayList<>();
        if (history != null) {
            result.addAll(history);
        }
        VideoStateService service = VideoStateService.instance(context);
        if (service != null) {
            List<State> states = new ArrayList<>(service.getStates());
            for (int i = states.size() - 1; i >= 0; i--) {
                if (FlexRowsLoader.isWatched(states.get(i))) {
                    result.add(states.get(i).video);
                }
            }
        }
        return result;
    }

    static void set(Context context, String channelId, String name, boolean included) {
        FlexPrefs prefs = new FlexPrefs(context);
        Map<String, String> off = prefs.getCatchUpOff();
        if (included) {
            off.remove(channelId);
        } else {
            off.put(channelId, name != null ? name : channelId);
        }
        prefs.setCatchUpOff(off);
    }
}
