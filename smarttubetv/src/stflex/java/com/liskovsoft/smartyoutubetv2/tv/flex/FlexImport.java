package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateUtils;

import com.liskovsoft.sharedutils.helpers.FileHelpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.helpers.PermissionHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.GDriveBackupManager;
import com.liskovsoft.smartyoutubetv2.common.misc.ZipHelper2;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Brings settings over from a regular SmartTube. Depending on its version and on Android's, a backup is
 * a zip in Documents/SmartTubeBackup, or a folder in the app's own media folder or in the shared storage.
 */
class FlexImport {
    private static final String TAG = FlexImport.class.getSimpleName();
    private static final String PREFS_DIR = "shared_prefs";
    private static final String FILES_DIR = "files";
    private static final String PREFS_SUFFIX = "_preferences.xml";
    private static final int MAX_DEPTH = 5;
    /** Set while the person is away in Android's settings, allowing Flex to use files */
    private static boolean sWaiting;
    /** One of Flex's own screens may come back for a moment before Android's settings open */
    private static final long SETTLE_MS = 1_500;
    private static Activity sFront;

    static void show(Context context) {
        new FlexPrefs(context).keepCopy(); // the import replaces Flex's choices too
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_import_look), option -> look(context)));
        dialog.appendSingleButton(UiOptionItem.from(context.getString(R.string.flex_import_drive),
                option -> GDriveBackupManager.instance(context).restore()));
        dialog.showDialog(context.getString(R.string.flex_import));
    }

    private static void look(Context context) {
        if (PermissionHelpers.hasStoragePermissions(context)) {
            showFound(context);
            return;
        }
        sWaiting = true;
        if (Build.VERSION.SDK_INT < 30) {
            PermissionHelpers.verifyStoragePermissions(context);
        } else if (!open(context, Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:" + context.getPackageName())
                && !open(context, Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION, null)) { // no direct way there on this TV
            sWaiting = false;
            showText(context, R.string.flex_import_no_access);
            return;
        }
        MessageHelpers.showLongMessage(context, context.getString(R.string.flex_import_access));
        checkSoon(2 * SETTLE_MS); // some TVs accept the request and show nothing
    }

    private static boolean open(Context context, String action, String uri) {
        try {
            context.startActivity(new Intent(action, uri != null ? Uri.parse(uri) : null));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    /**
     * Android doesn't tell when the access was given, so this is checked on the way back.
     */
    static void onActivityResumed(Activity activity) {
        sFront = activity;
        if (sWaiting) {
            checkSoon(PermissionHelpers.hasStoragePermissions(activity) ? 300 : SETTLE_MS);
        }
    }

    private static void checkSoon(long delayMs) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!sWaiting || sFront == null || sFront.isFinishing()) { // still in the settings
                return;
            }
            sWaiting = false;
            if (PermissionHelpers.hasStoragePermissions(sFront)) {
                showFound(sFront);
            } else { // it was left off, or this TV has nothing to show
                showText(sFront, R.string.flex_import_no_access);
            }
        }, delayMs);
    }

    static void onActivityPaused(Activity activity) {
        if (sFront == activity) {
            sFront = null;
        }
    }

    private static void showFound(Context context) {
        List<File> found = find(context);
        if (found.isEmpty()) {
            showText(context, R.string.flex_import_none);
            return;
        }

        List<OptionItem> options = new ArrayList<>();
        options.add(UiOptionItem.from(context.getString(R.string.flex_import_from)));
        for (File backup : found) {
            options.add(UiOptionItem.from(describe(context, backup), option -> AppDialogUtil.showConfirmationDialog(
                    context, context.getString(R.string.flex_import), () -> restore(context, backup))));
        }
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendStringsCategory(context.getString(R.string.flex_import), options);
        dialog.showDialog(context.getString(R.string.flex_import));
    }

    private static void showText(Context context, int resId) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendLongTextCategory(context.getString(R.string.flex_import), UiOptionItem.from(context.getString(resId)));
        dialog.showDialog(context.getString(R.string.flex_import));
    }

    // region Finding

    /**
     * @return zips and folders with a backup in them, the newest first
     */
    private static List<File> find(Context context) {
        File root = Environment.getExternalStorageDirectory();
        List<File> result = new ArrayList<>();

        addZips(result, new File(root, Environment.DIRECTORY_DOCUMENTS + "/SmartTubeBackup"));
        addZips(result, new File(root, Environment.DIRECTORY_DOCUMENTS));
        addZips(result, new File(root, Environment.DIRECTORY_DOWNLOADS));
        addZips(result, root);
        addFolders(result, new File(root, "data"));
        for (File app : list(new File(root, "Android/media"))) {
            addZips(result, app);
            addFolders(result, new File(app, "data"));
        }

        // Flex's own are under Backup/Restore
        String own = context.getPackageName();
        for (int i = result.size() - 1; i >= 0; i--) {
            if (result.get(i).getPath().contains(own)) {
                result.remove(i);
            }
        }
        Collections.sort(result, (first, second) -> Long.compare(modified(second), modified(first)));
        return result;
    }

    private static void addZips(List<File> result, File dir) {
        for (File file : list(dir)) {
            String name = file.getName().toLowerCase(java.util.Locale.ROOT);
            if (file.isFile() && name.endsWith(".zip") && name.contains("smarttube")) {
                result.add(file);
            }
        }
    }

    /** data/(app id)/Backup/shared_prefs */
    private static void addFolders(List<File> result, File dir) {
        for (File app : list(dir)) {
            File backup = new File(app, "Backup");
            if (list(new File(backup, PREFS_DIR)).length > 0) {
                result.add(backup);
            }
        }
    }

    private static File[] list(File dir) {
        File[] files = dir.listFiles();
        return files != null ? files : new File[0];
    }

    private static long modified(File backup) {
        long result = backup.lastModified();
        for (File file : list(new File(backup, PREFS_DIR))) {
            result = Math.max(result, file.lastModified());
        }
        return result;
    }

    private static String describe(Context context, File backup) {
        String date = DateUtils.formatDateTime(context, modified(backup),
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
        File named = backup.isDirectory() && backup.getParentFile() != null ? backup.getParentFile() : backup;
        return date + "\n" + named.getName();
    }

    // endregion

    // region Restoring

    private static void restore(Context context, File backup) {
        File unpacked = new File(context.getCacheDir(), "flex_import");
        FileHelpers.delete(unpacked);
        File source = backup;
        if (backup.isFile()) {
            unpacked.mkdirs();
            ZipHelper2.unzip(backup, unpacked);
            source = findBackup(unpacked, 0);
        }

        File prefs = source != null ? new File(source, PREFS_DIR) : null;
        if (prefs == null || list(prefs).length == 0) {
            Log.e(TAG, "Nothing to import in %s", backup);
            MessageHelpers.showLongMessage(context, context.getString(R.string.flex_import_broken));
            return;
        }

        MessageHelpers.showLongMessage(context, context.getString(R.string.flex_import_done));
        // What's in memory would overwrite the new files, so they come last and the app ends right there
        File from = source;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            replace(context, from);
            FileHelpers.delete(unpacked);
            Runtime.getRuntime().halt(0);
        }, 2_000);
    }

    /**
     * The same steps as SmartTube's own restore
     */
    private static void replace(Context context, File source) {
        File prefs = new File(source, PREFS_DIR);
        File target = new File(context.getApplicationInfo().dataDir, PREFS_DIR);
        FileHelpers.delete(target);
        FileHelpers.copy(prefs, target);
        File files = new File(source, FILES_DIR);
        if (list(files).length > 0) {
            FileHelpers.copy(files, FileHelpers.getFilesDir(context));
        }
        String own = context.getPackageName() + PREFS_SUFFIX;
        for (File file : list(target)) {
            if (file.getName().endsWith(PREFS_SUFFIX) && !file.getName().equals(own)) { // named after the other app
                FileHelpers.copy(file, new File(target, own));
                FileHelpers.delete(file);
            }
        }
    }

    private static File findBackup(File dir, int depth) {
        if (list(new File(dir, PREFS_DIR)).length > 0) {
            return dir;
        }
        for (File child : list(dir)) {
            File result = child.isDirectory() && depth < MAX_DEPTH ? findBackup(child, depth + 1) : null;
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    // endregion
}
