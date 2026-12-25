package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.helpers.PermissionHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.BackupAndRestoreManager;
import com.liskovsoft.smartyoutubetv2.common.misc.GDriveBackupManager;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Brings settings over from a regular SmartTube. SmartTube's own restore does the work. It can read
 * a backup made by another version, so this only finds the right one and explains the steps.
 */
class FlexImport {
    static void show(Context context) {
        new FlexPrefs(context).keepCopy(); // the restore replaces Flex's choices too
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_import_look), option -> look(context)));
        dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_import_drive),
                option -> GDriveBackupManager.instance(context).restore()));
        dialog.showDialog(context.getString(R.string.flex_import));
    }

    private static void look(Context context) {
        BackupAndRestoreManager manager = new BackupAndRestoreManager(context);
        if (!PermissionHelpers.hasStoragePermissions(context)) {
            MessageHelpers.showLongMessage(context, context.getString(R.string.flex_import_access));
        }
        manager.getBackupNames(names -> { // asks for access to files first
            List<OptionItem> options = new ArrayList<>();
            for (String name : names) {
                if (!name.equals(context.getPackageName())) { // Flex's own backups are under Backup/Restore
                    options.add(UiOptionItem.from(name, option -> AppDialogUtil.showConfirmationDialog(
                            context, context.getString(R.string.flex_import), () -> manager.checkPermAndRestore(name))));
                }
            }

            AppDialogPresenter dialog = AppDialogPresenter.instance(context);
            if (options.isEmpty()) {
                dialog.appendLongTextCategory(context.getString(R.string.flex_import),
                        UiOptionItem.from(context.getString(R.string.flex_import_none)));
            } else {
                options.add(0, UiOptionItem.from(context.getString(R.string.flex_import_from)));
                dialog.appendStringsCategory(context.getString(R.string.flex_import), options);
            }
            dialog.showDialog(context.getString(R.string.flex_import));
        });
    }
}
