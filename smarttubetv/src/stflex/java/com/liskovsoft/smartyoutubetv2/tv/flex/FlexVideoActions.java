package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.text.TextUtils;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lines of SmartTube's menus that Flex knows, by their names: the ones that become buttons, and icons for the rest.
 */
class FlexVideoActions {
    /** The name in SmartTube, a shorter one, and an icon. In the order they're shown. */
    private static final int[][] BUTTONS = {
            {R.string.play_next, R.string.play_next, R.drawable.flex_ic_next},
            {R.string.add_video_to_watch_later, R.string.flex_watch_later, R.drawable.flex_ic_clock},
            {R.string.dialog_add_to_playlist, R.string.flex_pick_playlist, R.drawable.flex_ic_plus},
            {R.string.open_channel, R.string.flex_pick_channel, R.drawable.flex_ic_person},
            {R.string.subscribe_to_channel, R.string.flex_subscribe, R.drawable.flex_ic_bell},
            {R.string.unsubscribe_from_channel, R.string.flex_unsubscribe, R.drawable.flex_ic_bell},
            {R.string.subscribe_unsubscribe_from_channel, R.string.flex_subscribe, R.drawable.flex_ic_bell},
    };
    private static final int[][] ICONS = {
            {R.string.play_next, R.drawable.flex_ic_next},
            {R.string.add_video_to_watch_later, R.drawable.flex_ic_clock},
            {R.string.dialog_add_to_playlist, R.drawable.flex_ic_plus},
            {R.string.open_channel, R.drawable.flex_ic_person},
            {R.string.open_channel_uploads, R.drawable.flex_ic_person},
            {R.string.subscribe_to_channel, R.drawable.flex_ic_bell},
            {R.string.unsubscribe_from_channel, R.drawable.flex_ic_bell},
            {R.string.set_stream_reminder, R.drawable.flex_ic_bell},
            {R.string.unset_stream_reminder, R.drawable.flex_ic_bell},
            {R.string.add_video_to_new_playlist, R.drawable.flex_ic_list_add},
            {R.string.create_playlist, R.drawable.flex_ic_list_add},
            {R.string.new_subscriptions_group, R.drawable.flex_ic_list_add},
            {R.string.open_playlist, R.drawable.flex_ic_list},
            {R.string.playlist_order, R.drawable.flex_ic_list},
            {R.string.action_playback_queue, R.drawable.flex_ic_list},
            {R.string.add_to_playback_queue, R.drawable.flex_ic_list_add},
            {R.string.remove_from_playback_queue, R.drawable.flex_ic_trash},
            {R.string.not_interested, R.drawable.flex_ic_hide},
            {R.string.not_recommend_channel, R.drawable.flex_ic_hide},
            {R.string.remove_from_subscriptions, R.drawable.flex_ic_hide},
            {R.string.remove_from_history, R.drawable.flex_ic_trash},
            {R.string.clear_history, R.drawable.flex_ic_trash},
            {R.string.flex_move, R.drawable.flex_ic_move},
            {R.string.flex_move_top, R.drawable.flex_ic_up},
            {R.string.content_block_exclude_channel, R.drawable.flex_ic_set_sponsors},
            {R.string.dialog_block_channel, R.drawable.flex_ic_block},
            {R.string.dialog_unblock_channel, R.drawable.flex_ic_block},
            {R.string.pin_unpin_from_sidebar, R.drawable.flex_ic_pin},
            {R.string.pin_unpin_playlist, R.drawable.flex_ic_pin},
            {R.string.pin_unpin_channel, R.drawable.flex_ic_pin},
            {R.string.pin_playlist, R.drawable.flex_ic_pin},
            {R.string.pin_channel, R.drawable.flex_ic_pin},
            {R.string.unpin_from_sidebar, R.drawable.flex_ic_pin},
            {R.string.unpin_group_from_sidebar, R.drawable.flex_ic_pin},
            {R.string.play_video, R.drawable.flex_ic_play},
            {R.string.play_video_incognito, R.drawable.flex_ic_play},
            {R.string.return_to_background_video, R.drawable.flex_ic_play},
            {R.string.play_from_start, R.drawable.flex_ic_restart},
            {R.string.refresh_section, R.drawable.flex_ic_restart},
            {R.string.mark_as_watched, R.drawable.flex_ic_check},
            {R.string.mark_channel_as_watched, R.drawable.flex_ic_check},
            {R.string.mark_all_channels_watched, R.drawable.flex_ic_check},
            {R.string.share_link, R.drawable.flex_ic_share},
            {R.string.share_embed_link, R.drawable.flex_ic_share},
            {R.string.share_qr_link, R.drawable.flex_ic_share},
            {R.string.action_video_info, R.drawable.flex_ic_info},
            {R.string.open_comments, R.drawable.flex_ic_chat},
            {R.string.dialog_account_list, R.drawable.flex_ic_person},
            {R.string.check_for_updates, R.drawable.flex_ic_update},
            {R.string.move_section_up, R.drawable.flex_ic_up},
            {R.string.move_section_down, R.drawable.flex_ic_down},
            {R.string.rename_section, R.drawable.flex_ic_pencil},
            {R.string.rename_playlist, R.drawable.flex_ic_pencil},
            {R.string.rename_group, R.drawable.flex_ic_pencil},
    };

    /** These have the name of a channel or a playlist in them */
    private static final int[][] ICONS_WITH_NAME = {
            {R.string.flex_catch_up_leave_out, R.drawable.flex_ic_hide},
            {R.string.dialog_add_to, R.drawable.flex_ic_list_add},
            {R.string.dialog_remove_from, R.drawable.flex_ic_trash},
    };

    static class Action {
        final int order;
        final int nameResId;
        final int iconResId;
        final OptionItem item;

        Action(int order, OptionItem item) {
            this.order = order;
            this.nameResId = BUTTONS[order][1];
            this.iconResId = BUTTONS[order][2];
            this.item = item;
        }
    }

    private final List<Action> mActions = new ArrayList<>();

    /**
     * SmartTube has a line for Watch later and one for the last playlist something was added to. When that was
     * Watch later, both have the same name and do the same, so there's one button for them.
     * @return false if this one stays a line
     */
    boolean add(Context context, OptionItem item) {
        for (int i = 0; i < BUTTONS.length; i++) {
            if (is(context, item.getTitle(), BUTTONS[i][0])) {
                for (Action action : mActions) {
                    if (action.nameResId == BUTTONS[i][1]) {
                        return true;
                    }
                }
                mActions.add(new Action(i, item));
                Collections.sort(mActions, (first, second) -> first.order - second.order);
                return true;
            }
        }
        return false;
    }

    int size() {
        return mActions.size();
    }

    List<Action> get() {
        return mActions;
    }

    /** @return 0 for a line that Flex doesn't know */
    static int icon(Context context, CharSequence title) {
        for (int[] icon : ICONS) {
            if (is(context, title, icon[0])) {
                return icon[1];
            }
        }
        for (int[] icon : ICONS_WITH_NAME) {
            String[] parts = context.getString(icon[0]).split("%s", -1);
            if (title != null && parts.length == 2 && title.toString().startsWith(parts[0]) && title.toString().endsWith(parts[1])) {
                return icon[1];
            }
        }
        return 0;
    }

    private static boolean is(Context context, CharSequence title, int nameResId) {
        return title != null && TextUtils.equals(title.toString(), context.getString(nameResId));
    }
}
