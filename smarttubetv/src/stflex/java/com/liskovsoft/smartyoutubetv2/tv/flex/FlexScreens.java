package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.app.CoreComponentFactory;

/**
 * Android creates SmartTube's screens through this, which is early enough to make them light.
 * Androids before 9 don't use it, and stay dark.
 */
@SuppressLint("RestrictedApi")
@RequiresApi(28)
public class FlexScreens extends CoreComponentFactory {
    @NonNull
    @Override
    public Activity instantiateActivity(@NonNull ClassLoader loader, @NonNull String name, @Nullable Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        Activity activity = super.instantiateActivity(loader, name, intent);
        FlexDay.prepare(activity);
        return activity;
    }
}
