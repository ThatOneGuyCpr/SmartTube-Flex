package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.common.app.views.SignInView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.main.MainApplication;

public class FlexApplication extends MainApplication {
    private static FlexApplication sInstance;

    /** @return null until it has started */
    static FlexApplication get() {
        return sInstance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        new FlexPrefs(this).restoreCopy();
        FlexColors.install(this);
        FlexDialogPresenter.install(this);
        ViewManager.instance(this).register(SignInView.class, FlexSignInActivity.class, BrowseActivity.class);
        if (new FlexPrefs(this).isFirstTime("watch_later")) { // SmartTube has it, but turned off
            MainUIData.instance(this).setMenuItemEnabled(MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER);
        }
        registerActivityLifecycleCallbacks(new Screens());
    }

    /** SmartTube opens Android's installer from here */
    @Override
    public void startActivity(Intent intent) {
        FlexInstall.onStartActivity(intent);
        super.startActivity(intent);
    }

    private static class Screens implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
            // Before the screen builds its views. Its own theme, set right after, says nothing about fonts.
            int font = FlexColors.fontTheme(activity);
            if (font != 0 && Build.VERSION.SDK_INT >= 26) {
                activity.getTheme().applyStyle(font, true);
            }
        }

        @Override
        public void onActivityPaused(@NonNull Activity activity) {
            FlexWatched.note(activity);
            new FlexPrefs(activity).keepCopy();
            FlexInstall.onActivityPaused(activity);
            FlexImport.onActivityPaused(activity);
            FlexDay.onActivityPaused(activity);
        }

        @Override
        public void onActivityStarted(@NonNull Activity activity) {
        }

        @Override
        public void onActivityResumed(@NonNull Activity activity) {
            FlexImport.onActivityResumed(activity);
            FlexInstall.onActivityResumed(activity);
            FlexDay.onActivityResumed(activity);
        }

        @Override
        public void onActivityStopped(@NonNull Activity activity) {
            FlexWatched.note(activity); // the player saves its position while it stops
        }

        @Override
        public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
        }

        @Override
        public void onActivityDestroyed(@NonNull Activity activity) {
        }
    }
}
