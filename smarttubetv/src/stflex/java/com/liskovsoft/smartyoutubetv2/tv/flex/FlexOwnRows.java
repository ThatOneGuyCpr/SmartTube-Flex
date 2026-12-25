package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Channels, playlists and subscription groups with a row of their own on home.
 */
class FlexOwnRows {
    static String key(Video item) {
        String id = item.channelGroupId != null ? item.channelGroupId : item.playlistId != null ? item.playlistId :
                item.channelId != null ? item.channelId : String.valueOf(item.getReloadPageKey()).hashCode() + "";
        return FlexPrefs.ROW_OWN_PREFIX + id.replace(',', '_').replace('=', '_');
    }

    /**
     * Keeps what's needed to load it later, the way SmartTube does for pinned items.
     */
    static Video clean(Video item) {
        Video result = Video.from(item);
        result.videoId = null;
        result.channelGroupId = item.channelGroupId;
        result.title = title(item);
        if (item.channelGroupId != null) {
            result.playlistId = null;
        } else if (item.hasPlaylist()) {
            result.channelId = result.reloadPageKey = null;
        } else {
            result.playlistId = null;
        }
        result.badge = null;
        result.percentWatched = -1;
        result.setGroup(null);
        return result;
    }

    static String title(Video item) {
        String title = item.channelGroupId != null ? item.getTitle() :
                item.hasPlaylist() ? item.createPlaylistTitle() : item.createChannelTitle();
        if (title == null) {
            return item.getTitle();
        }
        int middle = title.indexOf(" - "); // SmartTube adds the author, which may be the same
        while (middle != -1) {
            if (title.substring(0, middle).equals(title.substring(middle + 3))) {
                return title.substring(0, middle);
            }
            middle = title.indexOf(" - ", middle + 1);
        }
        return title;
    }

    static Video find(Context context, String key) {
        for (Video item : new FlexPrefs(context).getOwnItems()) {
            if (key(item).equals(key)) {
                return item;
            }
        }
        return null;
    }

    /** Remembers the item. Whether it shows is up to the list of rows. */
    static String keep(Context context, Video item) {
        Video clean = clean(item);
        String key = key(clean);
        if (find(context, key) == null) {
            FlexPrefs prefs = new FlexPrefs(context);
            List<Video> items = prefs.getOwnItems();
            items.add(clean);
            prefs.setOwnItems(items);
        }
        return key;
    }

    /** Forgets the items whose row is off. */
    static void tidy(Context context, List<FlexPrefs.Row> rows) {
        FlexPrefs prefs = new FlexPrefs(context);
        List<Video> kept = new ArrayList<>();
        for (Video item : prefs.getOwnItems()) {
            if (isOn(rows, key(item))) {
                kept.add(item);
            }
        }
        prefs.setOwnItems(kept);
    }

    static boolean isOnHome(Context context, Video item) {
        return isOn(new FlexPrefs(context).getRows(), key(clean(item)));
    }

    private static boolean isOn(List<FlexPrefs.Row> rows, String key) {
        for (FlexPrefs.Row row : rows) {
            if (row.key.equals(key)) {
                return row.enabled;
            }
        }
        return false;
    }

    /**
     * From a channel's or playlist's own page.
     * @return whether it's on home now
     */
    static boolean toggle(Context context, Video item) {
        String key = keep(context, item);
        FlexPrefs prefs = new FlexPrefs(context);
        List<FlexPrefs.Row> rows = prefs.getRows();
        boolean add = !isOn(rows, key);
        remove(rows, key);
        if (add) {
            rows.add(indexForNew(rows), new FlexPrefs.Row(key, true));
        }
        prefs.setRows(rows);
        tidy(context, rows);
        MessageHelpers.showMessage(context, context.getString(add ? R.string.flex_added_home : R.string.flex_removed_home));
        FlexHomeFragment.reloadOnReturn();
        return add;
    }

    static void remove(List<FlexPrefs.Row> rows, String key) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            if (rows.get(i).key.equals(key)) {
                rows.remove(i);
            }
        }
    }

    /** Below what's personal already, above what YouTube recommends */
    static int indexForNew(List<FlexPrefs.Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (FlexPrefs.ROW_RECOMMENDED.equals(rows.get(i).key)) {
                return i;
            }
        }
        return rows.size();
    }
}
