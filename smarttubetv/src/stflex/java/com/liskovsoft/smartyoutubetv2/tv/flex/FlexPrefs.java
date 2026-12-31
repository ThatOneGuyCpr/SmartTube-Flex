package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * What the user picked in Customize home.<br/>
 * Kept in the default preferences file because SmartTube's backup includes that one.
 */
@SuppressWarnings("deprecation")
public class FlexPrefs {
    private static final String TAG = FlexPrefs.class.getSimpleName();
    public static final String ROW_BANNER = "banner";
    public static final String ROW_CONTINUE = "continue";
    public static final String ROW_SUBSCRIPTIONS = "subscriptions";
    public static final String ROW_RECOMMENDED = "recommended";
    public static final String ROW_SHORTS = "shorts";
    public static final String ROW_HISTORY = "history";
    public static final String ROW_TRENDING = "trending";
    public static final String ROW_MUSIC = "music";
    public static final String ROW_GAMING = "gaming";
    public static final String ROW_NEWS = "news";
    /** New uploads from the channels watched most */
    public static final String ROW_CATCH_UP = "catchup";
    /** A channel, playlist or group added to home by hand. Its id follows. */
    public static final String ROW_OWN_PREFIX = "own:";
    /** A pinned channel or playlist. The pinned item's id follows. */
    public static final String ROW_PIN_PREFIX = "pin:";
    private static final List<String> DEFAULT_ON = Arrays.asList(
            ROW_BANNER, ROW_CONTINUE, ROW_CATCH_UP, ROW_SUBSCRIPTIONS, ROW_RECOMMENDED, ROW_SHORTS);
    private static final List<String> DEFAULT_OFF = Arrays.asList(
            ROW_HISTORY, ROW_TRENDING, ROW_MUSIC, ROW_GAMING, ROW_NEWS);
    private static final String KEY_ROWS = "flex_home_rows";
    private static final String KEY_SIDE_MENU = "flex_side_menu";
    private static final String KEY_COLORS = "flex_colors";
    private static final String KEY_CARD_OUTLINE = "flex_card_outline";
    private static final String KEY_FONT = "flex_font";
    private static final String KEY_BANNER_VIDEO = "flex_banner_video";
    private static final String KEY_BANNER_SECONDS = "flex_banner_seconds";
    private static final String KEY_CONTINUE_DAYS = "flex_continue_days";
    private static final String KEY_CATCH_UP_OFF = "flex_catch_up_off";
    private static final String KEY_WATCHED = "flex_watched";
    private static final String KEY_HISTORY_TOP = "flex_history_top";
    private static final String KEY_OWN_ROWS = "flex_own_rows";
    private static final String KEY_AMBIENT = "flex_ambient"; // before there was a choice
    private static final String KEY_SAVER = "flex_saver";
    private static final String KEY_LATER = "flex_later";
    private static final String KEY_TIME_BUTTON = "flex_time_button";
    private static final String KEY_TIME_MINUTES = "flex_time_minutes";
    private static final String KEY_TIME_SOURCES = "flex_time_sources";
    private static final String KEY_TIME_ITEMS = "flex_time_items";
    private static final String KEY_PLAYER_LABELS = "flex_player_labels";
    private static final String KEY_PLAYER_SLEEP = "flex_player_sleep";
    private static final String KEY_PLAYER_BAR_THIN = "flex_player_bar_thin";
    private static final String KEY_DAY_MODE = "flex_day_mode";
    private static final String KEY_DAY_START = "flex_day_start";
    private static final String KEY_DAY_END = "flex_day_end";
    private static final String KEY_DAY_PLACE = "flex_day_place";
    private static final String PREFIX = "flex_";
    public static final String FONT_SORA = "sora";
    public static final String FONT_FIGTREE = "figtree";
    public static final String FONT_NUNITO = "nunito";
    public static final String FONT_SYSTEM = "system";
    public static final int VIDEO_OFF = 0;
    public static final int VIDEO_MUTED = 1;
    public static final int VIDEO_SOUND = 2;
    private final SharedPreferences mPrefs;
    private final File mCopy;

    public static class Row {
        public final String key;
        public boolean enabled;

        public Row(String key, boolean enabled) {
            this.key = key;
            this.enabled = enabled;
        }
    }

    public FlexPrefs(Context context) {
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        // Outside the folders that a restored backup replaces
        mCopy = new File(context.getApplicationInfo().dataDir, "flex_choices.properties");
    }

    /**
     * Saved rows in order, then any this version knows and the saved list doesn't.
     */
    public List<Row> getRows() {
        List<Row> rows = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        String saved = mPrefs.getString(KEY_ROWS, null);

        if (saved != null) {
            for (String item : saved.split(",")) {
                int end = item.lastIndexOf('=');
                if (end > 0 && !seen.contains(item.substring(0, end))) {
                    seen.add(item.substring(0, end));
                    rows.add(new Row(item.substring(0, end), item.endsWith("=1")));
                }
            }
        }

        for (String key : DEFAULT_ON) {
            if (!seen.contains(key)) { // new in this version: goes after the one it follows by default
                int before = DEFAULT_ON.indexOf(key) - 1;
                int index = rows.size();
                for (int i = 0; before >= 0 && i < rows.size(); i++) {
                    if (rows.get(i).key.equals(DEFAULT_ON.get(before))) {
                        index = i + 1;
                    }
                }
                rows.add(index, new Row(key, true));
            }
        }
        for (String key : DEFAULT_OFF) {
            if (!seen.contains(key)) {
                rows.add(new Row(key, false));
            }
        }

        return rows;
    }

    public void setRows(List<Row> rows) {
        StringBuilder result = new StringBuilder();
        for (Row row : rows) {
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(row.key).append(row.enabled ? "=1" : "=0");
        }
        mPrefs.edit().putString(KEY_ROWS, result.toString()).apply();
    }

    public boolean isSideMenu() {
        return mPrefs.getBoolean(KEY_SIDE_MENU, false);
    }

    public void setSideMenu(boolean side) {
        mPrefs.edit().putBoolean(KEY_SIDE_MENU, side).apply();
    }

    public boolean isFlexColors() {
        return mPrefs.getBoolean(KEY_COLORS, true);
    }

    public void setFlexColors(boolean enabled) {
        if (isFlexColors() != enabled) {
            mPrefs.edit().putBoolean(KEY_COLORS, enabled).apply();
        }
    }

    public boolean isCardOutline() {
        return mPrefs.getBoolean(KEY_CARD_OUTLINE, true);
    }

    public void setCardOutline(boolean outline) {
        mPrefs.edit().putBoolean(KEY_CARD_OUTLINE, outline).apply();
    }

    public String getFont() {
        return mPrefs.getString(KEY_FONT, FONT_SORA);
    }

    public void setFont(String font) {
        mPrefs.edit().putString(KEY_FONT, font).apply();
    }

    public int getBannerVideo() {
        return mPrefs.getInt(KEY_BANNER_VIDEO, VIDEO_OFF);
    }

    public void setBannerVideo(int mode) {
        mPrefs.edit().putInt(KEY_BANNER_VIDEO, mode).apply();
    }

    /** How long a video plays in the banner, 0 for as long as it stays there */
    public int getBannerSeconds() {
        return mPrefs.getInt(KEY_BANNER_SECONDS, 15);
    }

    public void setBannerSeconds(int seconds) {
        mPrefs.edit().putInt(KEY_BANNER_SECONDS, seconds).apply();
    }

    /** How far back Continue watching goes, 0 for no limit */
    public int getContinueDays() {
        return mPrefs.getInt(KEY_CONTINUE_DAYS, 7);
    }

    public void setContinueDays(int days) {
        mPrefs.edit().putInt(KEY_CONTINUE_DAYS, days).apply();
    }

    /** Channels left out of Catch me up: id to name */
    Map<String, String> getCatchUpOff() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String item : mPrefs.getString(KEY_CATCH_UP_OFF, "").split("\n")) {
            int end = item.indexOf(' ');
            if (end > 0) {
                result.put(item.substring(0, end), item.substring(end + 1));
            }
        }
        return result;
    }

    void setCatchUpOff(Map<String, String> channels) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : channels.entrySet()) {
            result.append(entry.getKey()).append(' ').append(entry.getValue().replace('\n', ' ')).append('\n');
        }
        mPrefs.edit().putString(KEY_CATCH_UP_OFF, result.toString()).apply();
    }

    /** When videos were last watched, oldest first */
    Map<String, Long> getWatched() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String item : mPrefs.getString(KEY_WATCHED, "").split(",")) {
            int end = item.lastIndexOf('=');
            if (end > 0) {
                result.put(item.substring(0, end), Helpers.parseLong(item.substring(end + 1)) * 1_000);
            }
        }
        return result;
    }

    void setWatched(Map<String, Long> times) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, Long> entry : times.entrySet()) {
            result.append(result.length() > 0 ? "," : "").append(entry.getKey()).append('=').append(entry.getValue() / 1_000);
        }
        mPrefs.edit().putString(KEY_WATCHED, result.toString()).apply();
    }

    /** The first video of the history when Flex last saw it */
    String getHistoryTop() {
        String saved = mPrefs.getString(KEY_HISTORY_TOP, "");
        int end = saved.lastIndexOf('=');
        return end > 0 ? saved.substring(0, end) : null;
    }

    long getHistoryTopTime() {
        String saved = mPrefs.getString(KEY_HISTORY_TOP, "");
        return Helpers.parseLong(saved.substring(saved.lastIndexOf('=') + 1)) * 1_000;
    }

    void setHistoryTop(String videoId, long timeMs) {
        mPrefs.edit().putString(KEY_HISTORY_TOP, videoId + "=" + timeMs / 1_000).apply();
    }

    /**
     * Channels, playlists and groups that have, or can have, a row of their own.
     */
    List<Video> getOwnItems() {
        return getItems(KEY_OWN_ROWS);
    }

    void setOwnItems(List<Video> items) {
        setItems(KEY_OWN_ROWS, items);
    }

    private List<Video> getItems(String key) {
        List<Video> result = new ArrayList<>();
        for (String item : mPrefs.getString(key, "").split("\n")) {
            Video video = item.isEmpty() ? null : Video.fromString(item);
            if (video != null) {
                result.add(video);
            }
        }
        return result;
    }

    private void setItems(String key, List<Video> items) {
        StringBuilder result = new StringBuilder();
        for (Video item : items) {
            result.append(item.toString().replace('\n', ' ')).append('\n');
        }
        mPrefs.edit().putString(key, result.toString()).apply();
    }

    /** Whether "Got 30 minutes?" is next to the search button */
    boolean isTimeButton() {
        return mPrefs.getBoolean(KEY_TIME_BUTTON, true);
    }

    void setTimeButton(boolean show) {
        mPrefs.edit().putBoolean(KEY_TIME_BUTTON, show).apply();
    }

    int getTimeMinutes() {
        return mPrefs.getInt(KEY_TIME_MINUTES, 30);
    }

    void setTimeMinutes(int minutes) {
        mPrefs.edit().putInt(KEY_TIME_MINUTES, minutes).apply();
    }

    /** The ones of FlexTime that are on */
    List<String> getTimeSources() {
        String saved = mPrefs.getString(KEY_TIME_SOURCES, FlexTime.WATCH_LATER);
        return new ArrayList<>(Arrays.asList(saved.split(",")));
    }

    void setTimeSources(List<String> sources) {
        StringBuilder result = new StringBuilder();
        for (String source : sources) {
            result.append(result.length() > 0 ? "," : "").append(source);
        }
        mPrefs.edit().putString(KEY_TIME_SOURCES, result.toString()).apply();
    }

    /** Playlists, channels and groups to take videos from */
    List<Video> getTimeItems() {
        return getItems(KEY_TIME_ITEMS);
    }

    void setTimeItems(List<Video> items) {
        setItems(KEY_TIME_ITEMS, items);
    }

    /** One of the FlexDay constants */
    int getDayMode() {
        return mPrefs.getInt(KEY_DAY_MODE, FlexDay.SUN);
    }

    /** Minutes since midnight */
    int getDayStart() {
        return mPrefs.getInt(KEY_DAY_START, 7 * 60);
    }

    int getDayEnd() {
        return mPrefs.getInt(KEY_DAY_END, 19 * 60);
    }

    /** @return null to go by the time zone */
    FlexDay.Place getPlace() {
        return FlexDay.Place.from(mPrefs.getString(KEY_DAY_PLACE, null));
    }

    void setDay(int mode, int start, int end, FlexDay.Place place) {
        mPrefs.edit().putInt(KEY_DAY_MODE, mode).putInt(KEY_DAY_START, start).putInt(KEY_DAY_END, end)
                .putString(KEY_DAY_PLACE, place != null ? place.toString() : null).apply();
    }

    /** The update that was put off, or null */
    String getLater() {
        return mPrefs.getString(KEY_LATER, null);
    }

    void setLater(String version) {
        mPrefs.edit().putString(KEY_LATER, version).apply();
    }

    /**
     * True once, and once more after settings came over from SmartTube, which is why it isn't in the copy.
     */
    boolean isFirstTime(String what) {
        boolean first = !mPrefs.getBoolean("first_" + what, false);
        if (first) {
            mPrefs.edit().putBoolean("first_" + what, true).apply();
        }
        return first;
    }

    /** @return one of {@link FlexSavers#ALL} */
    String getSaver() {
        String result = mPrefs.getString(KEY_SAVER, null);
        return result != null ? result : mPrefs.getBoolean(KEY_AMBIENT, true) ? FlexSavers.CARD : FlexSavers.OFF;
    }

    void setSaver(String saver) {
        mPrefs.edit().putString(KEY_SAVER, saver).apply();
    }

    public boolean isPlayerLabels() {
        return mPrefs.getBoolean(KEY_PLAYER_LABELS, true);
    }

    public void setPlayerLabels(boolean show) {
        mPrefs.edit().putBoolean(KEY_PLAYER_LABELS, show).apply();
    }

    public boolean isPlayerSleepButton() {
        return mPrefs.getBoolean(KEY_PLAYER_SLEEP, true);
    }

    public void setPlayerSleepButton(boolean show) {
        mPrefs.edit().putBoolean(KEY_PLAYER_SLEEP, show).apply();
    }

    public boolean isPlayerBarThin() {
        return mPrefs.getBoolean(KEY_PLAYER_BAR_THIN, false);
    }

    public void setPlayerBarThin(boolean thin) {
        mPrefs.edit().putBoolean(KEY_PLAYER_BAR_THIN, thin).apply();
    }

    /**
     * Restoring a SmartTube backup replaces the whole preferences file. This copy brings Flex's part back.
     */
    void keepCopy() {
        Properties copy = new Properties();
        for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
            Object value = entry.getValue();
            if (entry.getKey().startsWith(PREFIX) && value != null) {
                String type = value instanceof Boolean ? "b" : value instanceof Integer ? "i" : "s";
                copy.setProperty(entry.getKey(), type + value);
            }
        }
        File next = new File(mCopy.getPath() + ".new"); // half a copy is worse than an old one
        try (FileOutputStream out = new FileOutputStream(next)) {
            copy.store(out, null);
        } catch (IOException e) {
            Log.e(TAG, "Can't keep a copy: %s", e.getMessage());
            return;
        }
        if (!next.renameTo(mCopy)) {
            Log.e(TAG, "Can't replace the copy");
        }
    }

    void restoreCopy() {
        for (String key : mPrefs.getAll().keySet()) {
            if (key.startsWith(PREFIX)) { // nothing was lost
                return;
            }
        }
        if (!mCopy.exists()) {
            return;
        }

        Properties copy = new Properties();
        try (FileInputStream in = new FileInputStream(mCopy)) {
            copy.load(in);
        } catch (IOException | IllegalArgumentException e) {
            Log.e(TAG, "Can't read the copy: %s", e.getMessage());
            return;
        }

        SharedPreferences.Editor editor = mPrefs.edit();
        for (String key : copy.stringPropertyNames()) {
            String value = copy.getProperty(key);
            if (value.startsWith("b")) {
                editor.putBoolean(key, Boolean.parseBoolean(value.substring(1)));
            } else if (value.startsWith("i")) {
                editor.putInt(key, Integer.parseInt(value.substring(1)));
            } else if (value.startsWith("s")) {
                editor.putString(key, value.substring(1));
            }
        }
        editor.apply();
    }
}
