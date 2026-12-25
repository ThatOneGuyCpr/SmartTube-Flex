package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.List;

import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

/**
 * Picks a channel, a playlist or a subscription group for a new row.
 */
class FlexRowPicker {
    private static final String TAG = FlexRowPicker.class.getSimpleName();

    interface OnPicked {
        void onPicked(Video item);
    }

    static void show(Context context, OnPicked callback) {
        ContentService service = YouTubeServiceManager.instance().getContentService();
        boolean signed = YouTubeServiceManager.instance().getSignInService().isSigned();
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        if (signed) {
            dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_pick_playlist),
                    option -> load(context, service.getPlaylistsObserve(), R.string.flex_pick_playlist, callback)));
            dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_pick_channel),
                    option -> load(context, service.getSubscribedChannelsByNameObserve(), R.string.flex_pick_channel, callback)));
        }
        List<Video> groups = new ArrayList<>();
        for (ItemGroup group : ChannelGroupServiceWrapper.instance(context).getChannelGroups()) {
            groups.add(Video.from(group));
        }
        if (!groups.isEmpty()) {
            dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_pick_group),
                    option -> choose(context, groups, R.string.flex_pick_group, callback)));
        }
        if (dialog.isEmpty()) {
            dialog.appendLongTextCategory(context.getString(R.string.flex_add_row),
                    UiOptionItem.from(context.getString(R.string.flex_pick_sign_in)));
        }
        dialog.showDialog(context.getString(R.string.flex_add_row));
    }

    private static void load(Context context, Observable<MediaGroup> source, int titleResId, OnPicked callback) {
        MessageHelpers.showMessage(context, R.string.wait_data_loading);
        boolean[] done = new boolean[1];
        Disposable action = source.subscribe(
                group -> {
                    if (!done[0]) {
                        done[0] = true;
                        choose(context, VideoGroup.from(group).getVideos(), titleResId, callback);
                    }
                },
                error -> {
                    Log.e(TAG, "Can't load the list: %s", error.getMessage());
                    MessageHelpers.showMessage(context, R.string.nothing_found);
                },
                () -> {
                    if (!done[0]) {
                        MessageHelpers.showMessage(context, R.string.nothing_found);
                    }
                });
    }

    private static void choose(Context context, List<Video> items, int titleResId, OnPicked callback) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        List<OptionItem> options = new ArrayList<>();
        if (items != null) {
            for (Video item : items) {
                if (item.getTitle() != null) {
                    options.add(UiOptionItem.from(item.getTitle(), option -> {
                        dialog.closeDialog();
                        callback.onPicked(item);
                    }));
                }
            }
        }
        if (options.isEmpty()) {
            MessageHelpers.showMessage(context, R.string.nothing_found);
            return;
        }
        dialog.appendStringsCategory(context.getString(titleResId), options);
        dialog.showDialog(context.getString(titleResId));
    }
}
