package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.res.Resources;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * One of the categories in Settings, and where Flex puts it.
 */
class FlexSettingsCategory {
    private static final int PANEL = 0;
    /** Its panel shows up a moment after it's asked for */
    private static final int LATE_PANEL = 1;
    /** Something else happens, so only when it's asked for */
    private static final int OPEN = 2;
    /** name, group, icon, kind, note. In the order they're listed. */
    private static final int[][] KNOWN = {
            {R.string.flex_customize, R.string.flex_group_look, R.drawable.flex_ic_set_home, OPEN, R.string.flex_customize_note},
            {R.string.settings_main_ui, R.string.flex_group_look, R.drawable.flex_ic_set_look, PANEL, 0},
            {R.string.settings_player, R.string.flex_group_watching, R.drawable.flex_ic_set_player, PANEL, 0},
            {R.string.subtitle_category_title, R.string.flex_group_watching, R.drawable.flex_ic_set_subtitles, PANEL, 0},
            {R.string.auto_frame_rate, R.string.flex_group_watching, R.drawable.flex_ic_set_frames, PANEL, 0},
            {R.string.content_block_provider, R.string.flex_group_watching, R.drawable.flex_ic_set_sponsors, PANEL, 0},
            {R.string.dearrow_provider, R.string.flex_group_watching, R.drawable.flex_ic_set_titles, PANEL, 0},
            {R.string.settings_general, R.string.flex_group_app, R.drawable.flex_ic_set_general, PANEL, 0},
            {R.string.settings_search, R.string.flex_group_app, R.drawable.flex_ic_set_search, PANEL, 0},
            {R.string.settings_remote_control, R.string.flex_group_app, R.drawable.flex_ic_set_remote, PANEL, 0},
            {R.string.settings_language_country, R.string.flex_group_app, R.drawable.flex_ic_set_language, PANEL, 0},
            {R.string.settings_accounts, R.string.flex_group_you, R.drawable.flex_ic_person, LATE_PANEL, 0},
            {R.string.app_backup_restore, R.string.flex_group_you, R.drawable.flex_ic_set_backup, PANEL, 0},
            {R.string.flex_import_tile, R.string.flex_group_you, R.drawable.flex_ic_update, OPEN, R.string.flex_import_note},
            {R.string.settings_about, R.string.flex_group_you, R.drawable.flex_ic_info, PANEL, 0},
    };
    final SettingsItem item;
    final int place;
    final int group;
    final int icon;
    final boolean isPanel;
    final boolean isAsync;
    final int note;
    /** Only the account and the version say more than the category's own name */
    final boolean keepName;

    FlexSettingsCategory(SettingsItem item, Resources resources) {
        int found = -1;
        for (int i = 0; i < KNOWN.length; i++) {
            if (resources.getString(KNOWN[i][0]).equals(item.title)) {
                found = i;
                break;
            }
        }
        this.item = item;
        if (found == -1) { // new in SmartTube, so there's no telling what it does
            place = KNOWN.length;
            group = R.string.flex_group_more;
            icon = R.drawable.flex_ic_set_general;
            isPanel = false;
            isAsync = false;
            note = 0;
            keepName = true;
            return;
        }
        int[] known = KNOWN[found];
        place = found;
        group = known[1];
        icon = known[2];
        isPanel = known[3] != OPEN;
        isAsync = known[3] == LATE_PANEL;
        note = known[4];
        keepName = !isAsync && known[0] != R.string.settings_about;
    }
}
