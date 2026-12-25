package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What the user picked in Customize home.<br/>
 * Kept in the default preferences file because SmartTube's backup includes that one.
 */
@SuppressWarnings("deprecation")
public class FlexPrefs {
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
    /** A pinned channel or playlist. The pinned item's id follows. */
    public static final String ROW_PIN_PREFIX = "pin:";
    private static final List<String> DEFAULT_ON = Arrays.asList(
            ROW_BANNER, ROW_CONTINUE, ROW_SUBSCRIPTIONS, ROW_RECOMMENDED, ROW_SHORTS);
    private static final List<String> DEFAULT_OFF = Arrays.asList(
            ROW_HISTORY, ROW_TRENDING, ROW_MUSIC, ROW_GAMING, ROW_NEWS);
    private static final String KEY_ROWS = "flex_home_rows";
    private static final String KEY_SIDE_MENU = "flex_side_menu";
    private static final String KEY_COLORS = "flex_colors";
    private final SharedPreferences mPrefs;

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
            if (!seen.contains(key)) {
                rows.add(new Row(key, true));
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
        mPrefs.edit().putBoolean(KEY_COLORS, enabled).apply();
    }
}
