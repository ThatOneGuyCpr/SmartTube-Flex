package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogActivity;

/**
 * Android's installer can get lost while the update dialog closes, mostly the first time it's needed.
 * If Flex is back in front right after asking for it, it's asked for once more.
 */
class FlexInstall {
    private static final String TAG = FlexInstall.class.getSimpleName();
    private static final String PACKAGE_TYPE = "application/vnd.android.package-archive";
    /** Later than that, somebody closed the installer */
    private static final int LOST_WITHIN_MS = 4_000;
    private static final int SETTLE_MS = 1_200;
    private static final Handler sHandler = new Handler(Looper.getMainLooper());
    private static Intent sIntent;
    private static long sAskedAtMs;

    static void onStartActivity(Intent intent) {
        if (intent != null && PACKAGE_TYPE.equals(intent.getType())) {
            sHandler.removeCallbacksAndMessages(null);
            sIntent = new Intent(intent);
            sAskedAtMs = SystemClock.elapsedRealtime();
        }
    }

    static void onActivityResumed(Activity activity) {
        if (sIntent == null || activity instanceof AppDialogActivity) {
            return;
        }
        if (SystemClock.elapsedRealtime() - sAskedAtMs > LOST_WITHIN_MS) {
            sIntent = null;
            return;
        }
        sHandler.removeCallbacksAndMessages(null);
        sHandler.postDelayed(() -> {
            Intent intent = sIntent;
            sIntent = null;
            if (intent != null && activity.hasWindowFocus() && !activity.isFinishing()) {
                Log.d(TAG, "The installer didn't open. Asking again.");
                try {
                    activity.startActivity(intent);
                } catch (RuntimeException e) {
                    Log.e(TAG, "Can't open the installer: %s", e.getMessage());
                }
            }
        }, SETTLE_MS);
    }

    static void onActivityPaused(Activity activity) {
        if (!(activity instanceof AppDialogActivity)) { // something came up after all
            sHandler.removeCallbacksAndMessages(null);
            sIntent = null;
        }
    }
}
