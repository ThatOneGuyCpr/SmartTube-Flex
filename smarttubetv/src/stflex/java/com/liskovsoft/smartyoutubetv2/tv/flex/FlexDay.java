package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;

import com.liskovsoft.sharedutils.locale.LocaleUpdater;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.adddevice.AddDeviceActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.channel.ChannelActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.channeluploads.ChannelUploadsActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.SearchTagsActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.signin.SignInActivity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The light look, and when it's on.
 * <p>
 * Its colors are in values-mcc999, a country code no device has. A screen that should be light is told it's there
 * (see {@link FlexScreens}), so everything it reads from resources changes, SmartTube's own screens included.
 * Whatever isn't told, like the player, stays dark.
 */
class FlexDay {
    private static final String TAG = FlexDay.class.getSimpleName();
    static final int DARK = 0;
    static final int LIGHT = 1;
    static final int TIMES = 2;
    static final int SUN = 3;
    static final int DAY_MINUTES = 24 * 60;
    private static final int STEP_MINUTES = 15;
    private static final int LIGHT_CODE = 999;
    private static final double HORIZON = -0.833; // the sun's upper edge, seen through the air
    private static final long HALF_YEAR_MS = 182 * 24 * 60 * 60 * 1_000L; // from winter to summer time or back
    private static final long CHECK_MS = 20_000;
    private static final long IDLE_MS = 30_000;
    private static final Handler sHandler = new Handler(Looper.getMainLooper());
    private static final Runnable sCheck = FlexDay::check;
    private static Activity sBrowse; // while it's in front
    private static boolean sPlayerInFront;
    private static long sTouchedMs;

    static class Place {
        final String name;
        final double latitude;
        final double longitude;

        Place(String name, double latitude, double longitude) {
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
        }

        static Place from(String line) {
            String[] parts = line != null ? line.split("\\|") : new String[0];
            try {
                return parts.length == 3 ? new Place(parts[0], Double.parseDouble(parts[1]), Double.parseDouble(parts[2])) : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }

        @Override
        public String toString() {
            return name + "|" + latitude + "|" + longitude;
        }
    }

    // region Light or dark

    /** The light look belongs to Flex's own colors. SmartTube's other color schemes are all dark. */
    static boolean isLight(Context context) {
        FlexPrefs prefs = new FlexPrefs(context);
        return prefs.isFlexColors() && isLight(context, prefs.getDayMode(), prefs.getDayStart(), prefs.getDayEnd(), prefs.getPlace(),
                System.currentTimeMillis());
    }

    static boolean isLight(Context context, int mode, int start, int end, Place place, long nowMs) {
        switch (mode) {
            case LIGHT:
                return true;
            case SUN:
                place = place != null ? place : guessPlace(context);
                if (place != null) {
                    return isSunUp(place, nowMs);
                }
                // no idea where this is
            case TIMES:
                Calendar now = Calendar.getInstance();
                now.setTimeInMillis(nowMs);
                return isBetween(now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE), start, end);
            default:
                return false;
        }
    }

    /** The end can be past midnight */
    static boolean isBetween(int minute, int start, int end) {
        return start <= end ? minute >= start && minute < end : minute >= start || minute < end;
    }

    static boolean isSunUp(Place place, long timeMs) {
        return sunHeight(place.latitude, place.longitude, timeMs) > HORIZON;
    }

    /**
     * How far the sun is above the horizon, in degrees. Good to about a minute of time.
     */
    static double sunHeight(double latitude, double longitude, long timeMs) {
        double days = (timeMs / 1_000d - 946_728_000d) / 86_400d; // since noon on January 1, 2000
        double anomaly = Math.toRadians(357.529 + 0.98560028 * days);
        double along = Math.toRadians(280.459 + 0.98564736 * days + 1.915 * Math.sin(anomaly) + 0.02 * Math.sin(2 * anomaly));
        double tilt = Math.toRadians(23.439 - 0.00000036 * days);
        double right = Math.atan2(Math.cos(tilt) * Math.sin(along), Math.cos(along));
        double up = Math.asin(Math.sin(tilt) * Math.sin(along));
        double turn = Math.toRadians((18.697374558 + 24.06570982441908 * days) * 15 + longitude) - right;
        double lat = Math.toRadians(latitude);
        return Math.toDegrees(Math.asin(Math.sin(lat) * Math.sin(up) + Math.cos(lat) * Math.cos(up) * Math.cos(turn)));
    }

    /**
     * @return when the sun rises and sets on that day, or null if it doesn't
     */
    static Date[] sunTimes(Place place, long timeMs) {
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(timeMs);
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        long midnight = day.getTimeInMillis();
        Date rise = null;
        Date set = null;
        boolean before = isSunUp(place, midnight);
        for (int minute = 1; minute <= DAY_MINUTES; minute++) {
            long time = midnight + minute * 60_000L;
            boolean up = isSunUp(place, time);
            if (up && !before) {
                rise = new Date(time);
            } else if (!up && before) {
                set = new Date(time);
            }
            before = up;
        }
        return rise != null && set != null ? new Date[]{rise, set} : null;
    }

    // endregion

    // region Places

    /** The largest city in the TV's time zone */
    static Place guessPlace(Context context) {
        List<Place> places = places(context);
        return places.isEmpty() ? null : places.get(0);
    }

    /**
     * Cities in the TV's time zone, largest first
     */
    static List<Place> places(Context context) {
        List<Place> result = new ArrayList<>();
        TimeZone here = TimeZone.getDefault();
        List<Place> similar = new ArrayList<>(); // where clocks show the same, for a zone that isn't in the list
        long now = System.currentTimeMillis();
        boolean matches = false;
        boolean alike = false;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getResources().openRawResource(R.raw.flex_cities), "UTF-8"))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("@")) {
                    String id = line.substring(1);
                    matches = id.equals(here.getID());
                    TimeZone zone = TimeZone.getTimeZone(id); // GMT for one this TV doesn't know yet
                    alike = zone.getID().equals(id) && zone.getOffset(now) == here.getOffset(now)
                            && zone.getOffset(now + HALF_YEAR_MS) == here.getOffset(now + HALF_YEAR_MS);
                } else if (matches || alike) {
                    Place place = Place.from(line);
                    if (place != null) {
                        (matches ? result : similar).add(place);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "Can't read the cities: %s", e.getMessage());
        }
        return result.isEmpty() ? similar : result;
    }

    // endregion

    // region Choosing

    interface OnTime {
        void onTime(int minutes);
    }

    interface OnPlace {
        void onPlace(Place place);
    }

    static void pickTime(Context context, String title, int current, OnTime callback) {
        List<OptionItem> options = new ArrayList<>();
        for (int i = 0; i < DAY_MINUTES; i += STEP_MINUTES) {
            int minutes = i;
            options.add(UiOptionItem.from(format(context, minutes), option -> {
                callback.onTime(minutes);
                AppDialogPresenter.instance(context).closeDialog();
            }, minutes == current));
        }
        show(context, title, options);
    }

    static void pickPlace(Context context, String current, OnPlace callback) {
        List<Place> places = places(context);
        Collections.sort(places, (first, second) -> first.name.compareToIgnoreCase(second.name));
        List<OptionItem> options = new ArrayList<>();
        for (Place place : places) {
            options.add(UiOptionItem.from(place.name, option -> {
                callback.onPlace(place);
                AppDialogPresenter.instance(context).closeDialog();
            }, place.name.equals(current)));
        }
        show(context, context.getString(R.string.flex_day_place), options);
    }

    private static void show(Context context, String title, List<OptionItem> options) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        dialog.appendRadioCategory(title, options);
        dialog.showDialog(title);
    }

    static String format(Context context, int minutes) {
        Calendar time = Calendar.getInstance();
        time.set(2026, Calendar.JANUARY, 15, minutes / 60, minutes % 60, 0); // no clock change on this day
        return DateFormat.getTimeFormat(context).format(time.getTime());
    }

    // endregion

    // region Screens

    /** For a screen that was just created and has no resources yet */
    static void prepare(Activity activity) {
        Context context = FlexApplication.get();
        if (context == null || !canBeLight(activity) || !isLight(context)) {
            return;
        }
        Configuration light = new Configuration();
        light.fontScale = 0; // leave it alone
        light.mcc = LIGHT_CODE;
        Locale locale = LocaleUpdater.getSavedLocale(context); // SmartTube's own doesn't reach a screen with a configuration
        if (locale != null) {
            light.setLocale(locale);
        }
        activity.applyOverrideConfiguration(light);
    }

    private static boolean canBeLight(Activity activity) {
        return activity instanceof AppDialogActivity ? !sPlayerInFront // not over a video
                : activity instanceof BrowseActivity || activity instanceof SearchTagsActivity
                || activity instanceof ChannelActivity || activity instanceof ChannelUploadsActivity
                || activity instanceof SignInActivity || activity instanceof FlexSignInActivity || activity instanceof AddDeviceActivity;
    }

    /** For the preview in Customize home */
    static Context context(Context context, boolean light) {
        if (Build.VERSION.SDK_INT < 28) {
            return context;
        }
        Configuration result = new Configuration(context.getResources().getConfiguration());
        result.mcc = light ? LIGHT_CODE : 0;
        return context.createConfigurationContext(result);
    }

    static boolean isLightScreen(Context context) {
        return context.getResources().getConfiguration().mcc == LIGHT_CODE;
    }

    static void onActivityResumed(Activity activity) {
        if (!(activity instanceof AppDialogActivity)) {
            sPlayerInFront = activity instanceof PlaybackActivity;
        }
        if (activity instanceof BrowseActivity) {
            sBrowse = activity;
            sTouchedMs = 0; // nobody minds if it changes as it opens
            sHandler.removeCallbacks(sCheck);
            sHandler.post(sCheck);
        }
    }

    static void onActivityPaused(Activity activity) {
        if (sBrowse == activity) {
            sBrowse = null;
            sHandler.removeCallbacks(sCheck);
        }
    }

    static boolean isPlayerInFront() {
        return sPlayerInFront;
    }

    static void onTouched() {
        sTouchedMs = System.currentTimeMillis();
    }

    /**
     * Changes the screen over when it's time, but not under the user's fingers.
     */
    private static void check() {
        Activity activity = sBrowse;
        if (activity == null || activity.isFinishing()) {
            return;
        }
        sHandler.postDelayed(sCheck, CHECK_MS);
        if (isLight(activity) == isLightScreen(activity) || System.currentTimeMillis() - sTouchedMs < IDLE_MS
                || ((MotherActivity) activity).getScreensaverManager().isScreenOff()) {
            return;
        }
        FlexBrowseFragment fragment = FlexBrowseFragment.find(activity);
        if (fragment != null && !fragment.isCustomizing()) {
            sHandler.removeCallbacks(sCheck);
            activity.recreate();
        }
    }

    // endregion
}
