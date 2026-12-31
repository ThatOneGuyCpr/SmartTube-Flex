package com.liskovsoft.smartyoutubetv2.tv.flex;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.view.KeyEvent;
import android.widget.TextView;
import android.view.ViewGroup;
import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.leanback.widget.PlaybackControlsRow;
import androidx.test.runner.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.ErrorFixerController;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Drives the main screen with remote control keys and saves a picture of each step.
 * The videos are made up, except for their thumbnails.
 */
@RunWith(AndroidJUnit4.class)
public class FlexScreensTest {
    private static final String[][] VIDEOS = {
            {"aqz-KE-bpKQ", "Big Buck Bunny: the whole short film in one sitting", "Open Films", "10:35"},
            {"eRsGyueVLvQ", "Sintel", "Open Films", "14:48"},
            {"R6MlUcmOul8", "Tears of Steel, and how a small team made it", "Studio Notes", "12:14"},
            {"WhWc3b3KhnY", "Spring", "Open Films", "7:44"},
            {"mN0zPOpADL4", "Agent 327: Operation Barbershop", "Studio Notes", "3:51"},
            {"Y-rmzh0PI3c", "Cosmos Laundromat, first cycle", "Open Films", "12:10"},
            {"_cMxraX_5RE", "Sprite Fright", "Night Reels", "10:30"},
            {"UXqq0ZvbOnk", "Charge", "Night Reels", "4:19"},
    };
    private static final String SAMPLE = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4";
    private Instrumentation mTest;
    private Context mContext;
    private FragmentActivity mActivity;

    @Before
    public void start() {
        mTest = InstrumentationRegistry.getInstrumentation();
        mContext = mTest.getTargetContext();
        PreferenceManager.getDefaultSharedPreferences(mContext).edit().clear().commit();
        new FlexPrefs(mContext).setDay(FlexDay.DARK, 7 * 60, 19 * 60, null); // the same at any hour
        mTest.runOnMainSync(() -> {
            GeneralData.instance(mContext).setSettingsPassword(null); // left over from another test
            VideoStateService states = VideoStateService.instance(mContext);
            states.clear();
            for (int i = 2; i >= 0; i--) {
                states.save(new State(video(i), 200_000 + i * 60_000, 640_000));
            }
        });
        launch();
    }

    private void launch() {
        Intent intent = new Intent(mContext, BrowseActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        mActivity = (FragmentActivity) mTest.startActivitySync(intent);
        sleep(3_000);
    }

    @Test
    public void screens() {
        fillHome();
        assertTrue("Home should have the focus", contentHasFocus());
        shot("01-home");

        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(2_000);
        shot("02-home-next-video");

        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(2_000);
        shot("03-home-second-row");

        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(800);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(700);
        assertTrue("Up from the first row should reach the banner", hasFocus(R.id.flex_banner));
        shot("04-banner-buttons");

        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(700);
        assertTrue("Up from the banner should reach the menu", menuHasFocus());
        shot("05-menu");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        shot("05b-menu-moving"); // only the name in focus should stand out
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(600);

        // Search and the account: past the end of the menu, or straight up
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(500);
        assertTrue("Up from the menu should reach search", barHasFocus());
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(500);
        assertFalse("Left from search should go back to the menu", barHasFocus());
        assertTrue(menuHasFocus());
        for (int i = 0; i < 20 && !barHasFocus(); i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(200);
        }
        assertTrue("Right from Settings should reach search", barHasFocus());
        shot("05c-search-and-account");

        // The top line goes in circles
        for (int i = 0; i < 4 && barHasFocus(); i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(500);
        }
        String home = mContext.getString(R.string.header_home);
        assertTrue("Right from the account should reach the menu", menuHasFocus());
        assertTrue("and start at Home", focusSays(home));
        shot("05d-around-to-home");
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(500);
        assertTrue("Left from Home should reach the account", barHasFocus());
        shot("05e-around-to-account");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(500);
        assertTrue(focusSays(home));
        sleep(4_000);
        fillHome();
        press(KeyEvent.KEYCODE_BACK);
        sleep(500);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(500);
        assertTrue(contentHasFocus());
        press(KeyEvent.KEYCODE_BACK);
        sleep(500);
        assertTrue("Back should reach the menu", menuHasFocus());

        openSettings();
        shot("06-settings");

        press(KeyEvent.KEYCODE_DPAD_CENTER); // the first tile
        sleep(1_000);
        shot("07-customize-rows");

        // Turn off the banner, move Recommended up
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        for (int i = 0; i < 9; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(300);
        shot("08-customize-moving");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(500);
        shot("09-customize-menu");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // menu to the side
        sleep(300);
        shot("10-customize-menu-side");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // the next font
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // the next size
        sleep(300);
        shot("11-customize-cards");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(300);
        shot("12-customize-colors");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        shot("12b-customize-player");

        press(KeyEvent.KEYCODE_BACK); // saves, and builds the screen anew
        sleep(5_000);
        FlexPrefs prefs = new FlexPrefs(mContext);
        List<FlexPrefs.Row> rows = prefs.getRows();
        assertEquals(FlexPrefs.ROW_BANNER, rows.get(0).key);
        assertFalse(rows.get(0).enabled);
        assertEquals(FlexPrefs.ROW_RECOMMENDED, rows.get(1).key);
        assertTrue(prefs.isSideMenu());
        assertEquals(1.1f, MainUIData.instance(mContext).getVideoGridScale(), 0.01f);
        assertEquals(FlexPrefs.FONT_FIGTREE, prefs.getFont());
        shot("13-side-settings");

        launch();
        fillHome();
        shot("14-side-home-no-banner");
        press(KeyEvent.KEYCODE_BACK);
        sleep(700);
        assertTrue(menuHasFocus());
        shot("15-side-menu");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(700);
        assertTrue("Right should leave the side menu", contentHasFocus());
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(700);
        assertTrue("Left should reach the side menu", menuHasFocus());
    }

    @Test
    public void menuEdits() {
        // Take Shorts out of the menu and put it back
        openSettings();
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(800);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertFocus(R.string.flex_time_button);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        assertFocus(R.string.header_shorts);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_BACK);
        sleep(2_500);
        assertFalse(SidebarService.instance(mContext).isSectionPinned(MediaGroup.TYPE_SHORTS));
        shot("20-menu-without-shorts");
        assertFalse(new FlexPrefs(mContext).isTimeButton());
        boolean[] button = new boolean[1];
        mTest.runOnMainSync(() -> button[0] = ((FlexBarView) ((ViewGroup) mActivity.findViewById(R.id.flex_bar)).getChildAt(1)).getTimeButton().getVisibility() == View.VISIBLE);
        assertFalse("The button should be gone", button[0]);
        new FlexPrefs(mContext).setTimeButton(true);
        mTest.runOnMainSync(() -> {
            SidebarService.instance(mContext).enableSection(MediaGroup.TYPE_SHORTS, true);
            com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.instance(mContext).updateSections();
        });
        sleep(1_500);

        // Every section should open without trouble, then a fast run through them
        FlexBrowseFragment browse = browse();
        for (int i = 0; i < 12; i++) {
            int index = i;
            mTest.runOnMainSync(() -> browse.selectSection(index, i(index)));
            sleep(2_500);
            if (i == 1 || i == 7) {
                shot("21-section-" + i);
            }
        }
        press(KeyEvent.KEYCODE_BACK);
        for (int i = 0; i < 10; i++) {
            press(KeyEvent.KEYCODE_DPAD_LEFT);
        }
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(3_000);
        shot("22-after-fast-run");
        assertFalse(mActivity.isFinishing());
    }

    @Test
    public void extras() {
        // Flex's choices survive a restored backup, which replaces the preferences file
        FlexPrefs prefs = new FlexPrefs(mContext);
        prefs.setFont(FlexPrefs.FONT_NUNITO);
        prefs.setSideMenu(true);
        prefs.setBannerVideo(FlexPrefs.VIDEO_MUTED);
        prefs.keepCopy();
        PreferenceManager.getDefaultSharedPreferences(mContext).edit().clear().commit();
        prefs.restoreCopy();
        assertEquals(FlexPrefs.FONT_NUNITO, prefs.getFont());
        assertTrue(prefs.isSideMenu());
        assertEquals(FlexPrefs.VIDEO_MUTED, prefs.getBannerVideo());

        // With video in the banner, home should hold up even if YouTube doesn't answer
        prefs.setSideMenu(false);
        launch();
        fillHome();
        sleep(8_000);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(6_000);
        shot("40-banner-video-nunito");
        assertTrue(contentHasFocus());

        openImport();
        shot("41-settings-import");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("42-import");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_500);
        shot("43-import-found");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        press(KeyEvent.KEYCODE_BACK);

        // Filled cards are SmartTube's look
        prefs.setCardOutline(false);
        prefs.setBannerVideo(FlexPrefs.VIDEO_OFF);
        prefs.setFont(FlexPrefs.FONT_SYSTEM);
        launch();
        fillHome();
        shot("44-filled-system-font");
    }

    /** Goes through with the import, which ends the app. screens.sh looks at what came over. */
    @Test
    public void importBackup() {
        FlexPrefs prefs = new FlexPrefs(mContext);
        prefs.setFont(FlexPrefs.FONT_NUNITO);
        openImport();
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // look on this TV, without access to files yet
        sleep(4_000);
        shot("44b-import-access");
        shell("appops set " + mContext.getPackageName() + " MANAGE_EXTERNAL_STORAGE allow");
        sleep(1_000);
        shell("input keyevent 4");
        sleep(4_000);
        shot("44c-import-back-with-access");
        press(KeyEvent.KEYCODE_DPAD_CENTER); // without such a screen it's asked for again. Otherwise this does nothing.
        sleep(2_500);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // the backup
        sleep(2_000);
        shot("45-import-confirm");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // confirm
        sleep(10_000);
        throw new AssertionError("The import should have closed the app");
    }

    @Test
    public void player() {
        // Into the player and back, from a real section and from Continue watching
        FlexBrowseFragment browse = browse();
        mTest.runOnMainSync(() -> browse.selectSection(7, true)); // Music
        sleep(6_000);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(800);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(12_000);
        shot("30-player");
        // Around the buttons: down to both rows, along them, and back up to the seek bar
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(700);
        shot("30b-player-play");
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        sleep(700);
        shot("30c-player-speed");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(700);
        shot("30d-player-second-row");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_500);
        shot("30e-player-suggestions");
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(700);
        shot("30f-player-seek-bar");
        backToMenuScreen();
        shot("31-back-from-player");
        assertTrue("Focus should return to the row", contentHasFocus());

        mTest.runOnMainSync(() -> browse.selectSection(0, true));
        sleep(6_000);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(10_000);
        shot("32-player-from-home");
        PlaybackPresenter presenter = PlaybackPresenter.instance(mContext);
        assertNotNull("The player should have opened", presenter.getView());
        stayOnThisVideo(presenter);
        sleep(2_000);
        mTest.runOnMainSync(() -> presenter.getView().showOverlay(false));
        sleep(1_500);
        assertFalse("The controls should be hidden", presenter.getView().isOverlayShown());
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(1_000);
        shot("32b-player-up");
        assertTrue("Up should bring up the controls", presenter.getView().isControlsShown());
        View[] focus = new View[1];
        mTest.runOnMainSync(() -> focus[0] = ((Fragment) presenter.getView()).requireView().findFocus());
        assertTrue("and start at the seek bar", focus[0] != null && focus[0].getId() == R.id.playback_progress);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(1_500);
        assertFalse("Up again should hide them", presenter.getView().isOverlayShown());
        backToMenuScreen();
        shot("33-back-on-home");
        assertTrue("Focus should return to home", contentHasFocus());
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("34-video-menu");
    }

    /** YouTube doesn't play on test machines, so a sample video stands in for one. */
    @Test
    public void playing() {
        FlexBrowseFragment browse = browse();
        PlaybackPresenter presenter = PlaybackPresenter.instance(mContext);
        mTest.runOnMainSync(() -> browse.selectSection(7, true)); // Music
        for (int i = 0; i < 4 && presenter.getView() == null; i++) { // YouTube can take its time with the section
            sleep(6_000);
            shot("50-section-" + i);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(800);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(5_000);
        }
        assertNotNull("The player should have opened", presenter.getView());
        long[] duration = new long[1];
        stayOnThisVideo(presenter);
        for (int i = 0; i < 4 && duration[0] <= 0; i++) {
            mTest.runOnMainSync(() -> presenter.getView().openUrlList(Collections.singletonList(SAMPLE)));
            sleep(6_000);
            mTest.runOnMainSync(() -> duration[0] = presenter.getView().getDurationMs());
        }
        assertTrue("The sample should play", duration[0] > 0);
        mTest.runOnMainSync(() -> {
            presenter.getView().setPositionMs(duration[0] * 2 / 5);
            presenter.getView().setSpeed(1.25f);
            Object glue = Helpers.getField(presenter.getView(), "mPlayerGlue");
            PlaybackControlsRow row = ((VideoPlayerGlue) glue).getControlsRow();
            row.setDuration(duration[0]); // in case the test machine can't decode it
            row.setCurrentPosition(duration[0] * 2 / 5);
            row.setBufferedPosition(duration[0] / 2);
            presenter.getView().setTitle("Big Buck Bunny: the whole short film in one sitting, with every scene in order");
            presenter.getView().setSeekPreviewTitle("The butterfly");
            presenter.getView().showControls(true);
        });
        sleep(2_500);
        shot("50-playing");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        shot("51-seeking");
        press(KeyEvent.KEYCODE_DPAD_UP); // brings back the rest instead of hiding it all
        sleep(700);
        shot("52-after-seeking");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        for (int i = 0; i < 9; i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        sleep(700);
        shot("53-sleep-timer");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("54-sleep-timer-choices");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        mTest.runOnMainSync(() -> presenter.getView().showControls(true));
        sleep(1_000);
        shot("55-sleep-timer-set");
        assertTrue(PlayerData.instance(mContext).getSleepTimerHours() > 0);
        PlayerData.instance(mContext).setSleepTimerHours(0);
    }

    /** Search, a channel, a playlist, rows of one's own, Catch me up and the ambient screen */
    @Test
    public void pages() {
        // Picking new uploads
        long now = System.currentTimeMillis();
        List<Video> uploads = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            uploads.add(upload("a" + i, "one", now - i * 3_600_000L));
        }
        uploads.add(upload("b0", "two", now - 40 * 24 * 3_600_000L)); // too old
        uploads.add(upload("b1", "two", now - 3_600_000L));
        List<Video> picked = FlexRowsLoader.pickNew(uploads, new java.util.HashSet<>(Collections.singletonList("a0")), now);
        assertEquals("Four from one channel at most, none seen or old", 5, picked.size());
        assertEquals("a1", picked.get(0).videoId);
        assertEquals("b1", picked.get(4).videoId);
        assertEquals("one", FlexRowsLoader.topChannels(Arrays.asList(
                upload("x", "two", 0), upload("y", "one", 0), upload("z", "one", 0)), 1).get(0));

        // How old a video is, the way channel pages write it
        Video aged = new Video();
        String[] texts = {"373K views • 2 days ago", "12K 3h ago", "5m ago", "1w ago", "1mo ago", "2 months ago", "1 year ago"};
        long[] hours = {48, 3, 0, 7 * 24, -1, -1, -1};
        for (int i = 0; i < texts.length; i++) {
            aged.secondTitle = texts[i];
            long age = FlexWatched.age(aged, 0);
            assertEquals(texts[i], hours[i], age == -1 ? -1 : age / 3_600_000L);
        }

        // Continue watching: a week at most
        long day = FlexWatched.DAY_MS;
        List<Video> history = Arrays.asList(upload("phone", "one", 0), upload("fresh", "one", now - 3 * day),
                upload("unsure", "one", 0), upload("old", "one", 0));
        java.util.Map<String, Long> times = new java.util.HashMap<>();
        java.util.Set<String> week = FlexWatched.since(history, times, now - 7 * day, now);
        assertEquals("Above something that came out this week", new java.util.HashSet<>(Arrays.asList("phone", "fresh")), week);
        times.put("old", now - 8 * day);
        times.put("unsure", now - 2 * day);
        week = FlexWatched.since(history, times, now - 7 * day, now);
        assertTrue(week.contains("unsure"));
        assertFalse(week.contains("old"));
        Video ago = new Video();
        ago.title = "A video";
        ago.secondTitle = "Someone \u2022 12K views \u2022 5 days ago";
        assertEquals(now - 6 * day, FlexWatched.published(ago, now));
        ago.secondTitle = "Someone \u2022 12K views \u2022 5 months ago";
        assertEquals(0, FlexWatched.published(ago, now));
        FlexPrefs saved = new FlexPrefs(mContext);
        FlexWatched.noteHistory(mContext, history.subList(1, 4), now - 2 * day);
        FlexWatched.noteHistory(mContext, history, now); // "phone" is new on top
        assertEquals(now / 1_000, saved.getWatched().get("phone") / 1_000);
        assertFalse(saved.getWatched().containsKey("old"));

        // The new row takes its place in a list saved by an older version
        PreferenceManager.getDefaultSharedPreferences(mContext).edit()
                .putString("flex_home_rows", "banner=1,recommended=1,continue=0,subscriptions=1").commit();
        List<String> keys = new ArrayList<>();
        for (FlexPrefs.Row row : new FlexPrefs(mContext).getRows()) {
            keys.add(row.key);
        }
        assertEquals(keys.indexOf(FlexPrefs.ROW_CONTINUE) + 1, keys.indexOf(FlexPrefs.ROW_CATCH_UP));
        PreferenceManager.getDefaultSharedPreferences(mContext).edit().clear().commit();
        new FlexPrefs(mContext).setDay(FlexDay.DARK, 7 * 60, 19 * 60, null);

        mTest.runOnMainSync(() -> SearchPresenter.instance(mActivity).startSearch(null));
        sleep(4_000);
        shot("60-search-empty");
        mTest.runOnMainSync(() -> SearchPresenter.instance(mActivity).startSearch("big buck bunny"));
        sleep(9_000);
        shot("61-search-results");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_000);
        shot("62-search-down");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_500);
        shot("63-search-further-down");

        Video channel = new Video();
        channel.channelId = "UCSMOQeBJ2RAnuFungnQOxLg"; // Blender
        channel.title = "Blender";
        mTest.runOnMainSync(() -> ChannelPresenter.instance(mActivity).openChannel(channel));
        sleep(12_000);
        shot("64-channel");
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(700);
        shot("65-channel-buttons");
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER); // the last one: add to home
        sleep(1_000);
        shot("66-channel-added");
        assertTrue("The channel should be on home", FlexOwnRows.isOnHome(mContext, channel));
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_500);
        shot("67-channel-scrolled");
        for (int i = 0; i < 5; i++) {
            press(KeyEvent.KEYCODE_DPAD_UP);
            sleep(300);
        }
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_LEFT);
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER); // search in the channel
        sleep(1_500);
        shot("68-channel-search");
        mTest.sendStringSync("sintel");
        sleep(500);
        shot("68b-channel-search-typed");
        StringBuilder log = new StringBuilder();
        press(KeyEvent.KEYCODE_ENTER);
        for (int i = 0; i < 12; i++) {
            log.append(channelRows()).append("\n");
            sleep(500);
        }
        shot("69-channel-search-results");
        assertTrue("The results should be in focus\n" + log, ((FlexChannelFragment) ChannelPresenter.instance(mContext).getView()).getPosition() == 0);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        press(KeyEvent.KEYCODE_BACK); // the keyboard, then the field
        press(KeyEvent.KEYCODE_BACK);
        sleep(700);
        shot("69b-channel-after-search");

        Video playlist = new Video();
        playlist.playlistId = "PLa1F2ddGya_-UvuAqHAksYnB0qL9yWDO6"; // Blender Fundamentals
        playlist.title = "Blender Fundamentals";
        mTest.runOnMainSync(() -> ChannelUploadsPresenter.instance(mActivity).openChannel(playlist));
        sleep(8_000);
        shot("70-playlist");
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        shot("71-playlist-added");
        assertTrue("The playlist should be on home", FlexOwnRows.isOnHome(mContext, playlist));

        // What moving a video in a playlist relies on
        FlexPlaylistOrder.Place place;
        try {
            place = FlexPlaylistOrder.find(playlist.playlistId, "ILqOWe3zAbk");
        } catch (Exception e) {
            throw new AssertionError("YouTube should tell the place of a video", e);
        }
        assertNotNull("YouTube should tell the place of a video", place);
        assertEquals(1, place.index);
        assertEquals("289F4A46DF0A30D2", place.id);

        // Both rows on home, and Catch me up from a channel with new videos every day
        mTest.runOnMainSync(() -> {
            Video news = video(3);
            news.channelId = "UC16niRr50-MSBwiO3YDb3RA";
            VideoStateService.instance(mContext).save(new State(news, 60_000, 640_000));
        });
        launch();
        fillHome();
        sleep(10_000); // longer if YouTube's feeds are down
        for (int i = 0; i < 3; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
            sleep(1_500);
            shot("72-home-own-row-" + i);
        }

        // Leave the channel out of Catch me up, from the menu of one of its videos
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(1_000);
        shot("72b-catch-up");
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("72c-catch-up-menu");
        press(KeyEvent.KEYCODE_DPAD_DOWN); // past the buttons
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(3_000);
        shot("72d-catch-up-without-it");
        assertTrue("The channel should be left out",
                new FlexPrefs(mContext).getCatchUpOff().containsKey("UC16niRr50-MSBwiO3YDb3RA"));

        // Customize: the rows and the picker, then one off
        openSettings();
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        for (int i = 0; i < 5; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        shot("73a-customize-choices");
        press(KeyEvent.KEYCODE_DPAD_CENTER); // channels in Catch me up
        sleep(3_000);
        shot("73b-catch-up-channels");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        shot("73-customize-add-row");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("74-picker");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        sleep(300);
        shot("75-customize-own-row");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_BACK);
        sleep(2_000);
        assertEquals("Turning a row off should let go of it", 1, new FlexPrefs(mContext).getOwnItems().size());

        // The ambient screen
        launch();
        fillHome();
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        GeneralData.instance(mContext).setScreensaverTimeoutMs(5_000);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(10_000);
        shot("76-ambient");
        sleep(10_000);
        shot("77-ambient-later");
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(1_000);
        shot("78-ambient-gone");
        GeneralData.instance(mContext).setScreensaverTimeoutMs(60_000);
        GeneralData.instance(mContext).persistNow(); // otherwise saved 10 seconds later, when the test is over
        sleep(1_000);
    }

    /** Every screensaver, choosing one, and the real thing */
    @Test
    public void savers() {
        assertEquals(FlexSavers.ALL.length, FlexSavers.NAMES.length);
        for (String kind : FlexSavers.ALL) {
            assertFalse("Another one each time", kind.equals(FlexSavers.pick(kind, new java.util.Random())));
        }

        // Two hours of bouncing
        FlexSavers.Bounce bounce = (FlexSavers.Bounce) FlexSavers.create(mContext, FlexSavers.LOGO);
        bounce.width = 960;
        int turns = 0;
        for (int i = 0; i < 2 * 60 * 60 * 60; i++) {
            int color = bounce.color;
            float speedX = bounce.speedX;
            float speedY = bounce.speedY;
            bounce.move(1 / 60f);
            assertTrue(bounce.x >= 0 && bounce.x <= 960 - bounce.itemWidth());
            assertTrue(bounce.y >= 0 && bounce.y <= FlexSavers.HEIGHT - bounce.itemHeight());
            if (i > 0) {
                boolean turned = speedX != bounce.speedX || speedY != bounce.speedY;
                assertEquals("A new color with every bounce, and only then", turned, color != bounce.color);
                turns += turned ? 1 : 0;
            }
        }
        android.util.Log.i("TestRunner", "bounces: " + turns + ", corners: " + bounce.corners);
        assertTrue("It should bounce often", turns > 1_000);
        assertTrue("It should find a corner now and then", bounce.corners > 0);
        assertEquals("A full moon", 0.5, FlexSavers.Sky.moonPhase(1_609_300_000_000L), 0.03); // December 30, 2020

        new FlexPrefs(mContext).setDay(FlexDay.DARK, 7 * 60, 19 * 60, new FlexDay.Place("Miami", 25.77, -80.19));
        long midnight = 1_798_779_600_000L; // January 1, 2027 in Miami
        for (int hour : new int[]{1, 7, 9, 13, 17, 18, 21}) {
            draw("130-sky-" + hour, FlexSavers.SKY, 3, midnight + hour * 3_600_000L + (hour == 7 ? 900_000 : hour == 17 ? 1_800_000 : 0));
        }
        draw("131-warp", FlexSavers.WARP, 12, 0);
        draw("132-logo-corner", FlexSavers.LOGO, -1, 0);

        // Choosing one
        fillHome();
        openSettings();
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        for (int i = 0; i < 4; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        sleep(3_000);
        shot("133-choose-card");
        for (String name : new String[]{"logo", "thumb", "wall", "sky", "warp"}) {
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(3_500);
            shot("133-choose-" + name);
        }
        for (int i = 0; i < 5; i++) { // on past Surprise me and Off to the wall
            press(KeyEvent.KEYCODE_DPAD_CENTER);
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // later than it was
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // full screen
        sleep(5_000);
        assertTrue("It should fill the screen", FlexAmbientView.find(mActivity).isTryingOut());
        shot("134-full-screen");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        assertFalse("Any button ends it", FlexAmbientView.find(mActivity).isPlaying());
        assertTrue("and does nothing else", browse().isCovered());
        shot("135-back-from-full-screen");
        press(KeyEvent.KEYCODE_BACK);
        sleep(5_000);
        assertEquals(FlexSavers.WALL, new FlexPrefs(mContext).getSaver());

        // The real thing
        for (String kind : new String[]{FlexSavers.WALL, FlexSavers.LOGO, FlexSavers.THUMB, FlexSavers.OFF}) {
            new FlexPrefs(mContext).setSaver(kind);
            launch();
            fillHome();
            GeneralData.instance(mContext).setScreensaverTimeoutMs(5_000);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(9_000);
            FlexAmbientView screen = FlexAmbientView.find(mActivity);
            assertEquals(kind, !kind.equals(FlexSavers.OFF), screen.isPlaying());
            shot("136-" + kind);
            sleep(3_000);
            shot("137-" + kind + "-later");
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            sleep(800);
            assertFalse(screen.isPlaying());
            GeneralData.instance(mContext).setScreensaverTimeoutMs(60_000);
        }
        GeneralData.instance(mContext).persistNow();
        sleep(1_000);
    }

    /** One picture of a screensaver, some seconds in. Less than 0 waits for a corner. */
    private void draw(String name, String kind, float seconds, long nowMs) {
        FlexSavers.Saver saver = FlexSavers.create(mContext, kind);
        saver.density = 1;
        saver.width = 960;
        saver.onSize();
        if (saver instanceof FlexSavers.Sky) {
            ((FlexSavers.Sky) saver).nowMs = nowMs;
        }
        if (seconds < 0) {
            FlexSavers.Bounce bounce = (FlexSavers.Bounce) saver;
            while (bounce.corners == 0) {
                bounce.move(1 / 60f);
            }
            seconds = 0.5f;
        }
        Bitmap picture = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(picture);
        for (float time = 0; time < seconds; time += 0.05f) {
            canvas.drawColor(0xFF000000);
            saver.draw(canvas, 0.05f);
        }
        save(name, picture);
    }

    /** The notice about an update and its page, the menu of a video, and the panels */
    @Test
    public void panels() {
        assertEquals(Collections.singletonList("Player: show the clock"), FlexUpdate.tidy("feat(player): show the clock; chore: update SharedModules"));
        assertEquals(Collections.singletonList("Accept comma"), FlexUpdate.tidy("fix: accept comma"));
        assertEquals(Collections.emptyList(), FlexUpdate.tidy("bump 33.07"));
        FlexUpdate parsed = new FlexUpdate("1.0", Arrays.asList("Mine", "Update to SmartTube 33.07", "bump 33.07", "Yours"), () -> {});
        assertEquals(Collections.singletonList("Mine"), parsed.own);
        assertEquals("33.07", parsed.base);
        assertEquals(Collections.singletonList("Yours"), parsed.theirs);

        // An update that SmartTube has found
        fillHome();
        int[] installs = new int[1];
        findUpdate("99.01-flex.99", installs);
        mTest.runOnMainSync(() -> assertFalse("Not in the menu, home tells about it",
                says(browse().requireView().findViewById(R.id.flex_bar), mContext.getString(R.string.update_found))));
        assertTrue(contentHasFocus());
        shot("140-update-notice");
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(700);
        assertTrue("Up once should reach the button", focusSays(mContext.getString(R.string.flex_update_install)));
        shot("141-update-notice-up");
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(500);
        assertTrue("Up again should reach the banner", hasFocus(R.id.flex_banner));
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(500);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(500);
        assertTrue(focusSays(mContext.getString(R.string.flex_update_news)));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("142-update-page");
        assertTrue(focusSays(mContext.getString(R.string.flex_update_install)));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        assertEquals(1, installs[0]);
        shot("143-update-installing");
        assertTrue("Nothing should come in between", focusSays(mContext.getString(R.string.flex_update_install)));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(500);
        assertEquals("It should ask again", 2, installs[0]);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        assertTrue("Back should return to home", contentHasFocus());
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // later
        sleep(1_000);
        shot("144-update-put-off");
        assertTrue(contentHasFocus());
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(500);
        assertTrue("The notice should be gone", hasFocus(R.id.flex_banner));
        findUpdate("99.01-flex.99", installs);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(500);
        assertTrue("and stay gone", hasFocus(R.id.flex_banner));
        findUpdate("99.02-flex.100", installs);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(500);
        assertTrue("until there's a newer one", focusSays(mContext.getString(R.string.flex_update_install)));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        assertEquals("Straight from home", 3, installs[0]);
        assertFalse("with nothing in between", browse().isCovered());
        mTest.runOnMainSync(() -> FlexUpdate.setFound(null));
        launch();
        fillHome();

        // The menu of a video
        assertTrue("Watch later should be on", MainUIData.instance(mContext).isMenuItemEnabled(MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER));
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_500);
        shot("145-video-menu");
        assertTrue(panelSays(mContext.getString(R.string.play_next)));
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        int[] picked = {-1};
        mTest.runOnMainSync(() -> {
            Video video = video(4);
            com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.sVideoHolder = new java.lang.ref.WeakReference<>(video);
            mHeld = video;
            com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter dialog =
                    com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mActivity);
            int[] names = {R.string.add_video_to_watch_later, R.string.dialog_add_to_playlist, R.string.add_video_to_new_playlist, R.string.not_interested,
                    R.string.dialog_block_channel, R.string.play_next, R.string.open_channel, R.string.unsubscribe_from_channel, R.string.pin_channel,
                    R.string.add_video_to_watch_later, R.string.content_block_exclude_channel}; // Watch later is the last playlist that was used, too
            for (int i = 0; i < names.length; i++) {
                int index = i;
                dialog.appendSingleButton(com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem.from(
                        mContext.getString(names[i]), option -> picked[0] = index));
            }
            dialog.showDialog(video.getTitle());
        });
        sleep(2_500);
        shot("146-video-menu-signed-in");
        String[] cut = new String[1];
        int[] buttons = new int[1];
        mTest.runOnMainSync(() -> {
            Object panel = com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mContext).getView();
            ViewGroup row = (ViewGroup) ((FlexDialogFragment) panel).getActivity().getCurrentFocus().getParent();
            buttons[0] = row.getChildCount();
            for (int i = 0; i < row.getChildCount(); i++) {
                TextView name = (TextView) ((ViewGroup) row.getChildAt(i)).getChildAt(1);
                if (name.getLayout().getEllipsisCount(0) > 0) {
                    cut[0] = name.getText().toString();
                }
            }
        });
        assertEquals("One button for each, even with two lines for Watch later", 5, buttons[0]);
        assertNull("Every name should fit", cut[0]);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        assertEquals("Play next should come first", 5, picked[0]);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        assertEquals("then Watch later", 0, picked[0]);
        shot("147-video-menu-right");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        assertEquals(2, picked[0]);
        shot("148-video-menu-down");
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        assertEquals("Right should stop at the last one", 7, picked[0]);
        for (int i = 0; i < 5; i++) {
            press(KeyEvent.KEYCODE_DPAD_LEFT);
        }
        sleep(1_000);
        assertFalse("Left of the first one should close it",
                com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mContext).isDialogShown());

        // Panels of settings, over a screen and over a video
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.GeneralSettingsPresenter.instance(mActivity).show());
        sleep(2_000);
        shot("149-panel");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("149b-panel-choices");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        shot("149c-panel-changed");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("149d-panel-checks");
        press(KeyEvent.KEYCODE_BACK);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        mTest.runOnMainSync(() -> SidebarService.instance(mContext).setBootSectionId(MediaGroup.TYPE_HOME));
        mTest.runOnMainSync(() -> PlaybackPresenter.instance(mActivity).openVideo(video(0)));
        sleep(6_000);
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.PlayerSettingsPresenter.instance(mContext).show());
        sleep(2_000);
        shot("149e-panel-over-video");
        press(KeyEvent.KEYCODE_BACK);
        sleep(500);
    }

    @SuppressWarnings({"FieldCanBeLocal", "unused"})
    private Video mHeld; // SmartTube only keeps a weak reference

    private boolean panelSays(String text) {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> {
            Object panel = com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mContext).getView();
            result[0] = panel instanceof FlexDialogFragment && says(((FlexDialogFragment) panel).getView(), text);
        });
        return result[0];
    }

    /** What SmartTube does once it has downloaded one */
    private void findUpdate(String version, int[] installs) {
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.instance(mActivity).pinItem(
                mContext.getString(R.string.update_found), R.drawable.action_info,
                new com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData() {
            @Override
            public void onAction() {
                installs[0]++;
            }

            @Override
            public String getMessage() {
                return mContext.getString(R.string.app_name) + " " + version + " " + mContext.getString(R.string.update_changelog)
                        + ":\n- Six screensavers to choose from, including a bouncing logo and a bouncing thumbnail\n- The menu of a video has a row of buttons"
                        + "\n- Update to SmartTube 33.07\n- bump 33.07\n- fix(DIAL): add missing ACCESS_NETWORK_STATE permission"
                        + "\n- chore: update SharedModules\n- fix(casting): recover DIAL discovery after socket and LAN changes"
                        + "\n- feat(player): comment count; update MediaServiceCore\n- Reuse the decoded SABR player config for the session\n";
            }

            @Override
            public String getActionText() {
                return mContext.getString(R.string.install_update);
            }
        }));
        sleep(1_000);
    }

    private String channelRows() {
        StringBuilder result = new StringBuilder();
        mTest.runOnMainSync(() -> {
            FlexChannelFragment page = (FlexChannelFragment) ChannelPresenter.instance(mContext).getView();
            result.append(page.getPosition()).append('/').append(page.getVerticalGridView().getSelectedPosition())
                    .append(" focus ").append(page.requireActivity().getCurrentFocus()).append(':');
            for (int i = 0; i < page.getAdapter().size(); i++) {
                androidx.leanback.widget.ListRow row = (androidx.leanback.widget.ListRow) page.getAdapter().get(i);
                result.append(' ').append(row.getHeaderItem().getName()).append('=').append(row.getAdapter().size());
            }
        });
        return result.toString();
    }

    private static Video upload(String id, String channel, long published) {
        com.liskovsoft.youtubeapi.service.data.YouTubeMediaItem item = new com.liskovsoft.youtubeapi.service.data.YouTubeMediaItem();
        item.setVideoId(id);
        item.setChannelId(channel);
        item.setPublishedDate(published);
        return Video.from(item);
    }

    @Test
    public void settings() {
        // From the menu bar and back
        FlexBrowseFragment browse = browse();
        mTest.runOnMainSync(() -> browse.selectSection(100, true));
        sleep(2_500);
        assertFocus(R.string.flex_customize);
        shot("150-settings");
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(500);
        assertTrue("Up should reach the menu", menuHasFocus());
        shot("150b-settings-menu");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(500);
        assertFocus(R.string.flex_customize);
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        assertFocus(R.string.flex_customize);

        // Each one shows what's in it
        int[] names = {R.string.settings_main_ui, R.string.settings_player, R.string.subtitle_category_title, R.string.auto_frame_rate,
                R.string.content_block_provider, R.string.dearrow_provider, R.string.settings_general, R.string.settings_search,
                R.string.settings_remote_control, R.string.settings_language_country, R.string.settings_accounts,
                R.string.app_backup_restore, R.string.flex_import_tile, R.string.settings_about};
        for (int i = 0; i < names.length; i++) {
            goTo(names[i]);
            if (names[i] == R.string.settings_accounts) {
                sleep(2_500);
            }
            shot("151-settings-" + (char) ('a' + i));
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(400);
            assertEquals("There should be something in " + mContext.getString(names[i]), // only the categories have icons
                    View.GONE, mActivity.getCurrentFocus().findViewById(R.id.icon_frame).getVisibility());
            press(KeyEvent.KEYCODE_DPAD_LEFT);
            sleep(200);
            assertFocus(names[i]);
        }
        assertFalse("None of them should open a panel by itself",
                com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mContext).isDialogShown());

        // A list of choices opens in a panel, and its new value shows
        launch();
        openSettings();
        goTo(R.string.settings_general);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(500);
        assertFocus(R.string.boot_to_section);
        shot("152-settings-in");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("153-settings-choices");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        shot("154-settings-changed");
        assertFocus(R.string.boot_to_section);
        assertFocus(R.string.header_shorts);
        mTest.runOnMainSync(() -> SidebarService.instance(mContext).setBootSectionId(MediaGroup.TYPE_HOME));
        press(KeyEvent.KEYCODE_BACK);
        sleep(300);
        assertFocus(R.string.settings_general);

        // Switches work right there. The first two in DeArrow rule each other out.
        for (int i = 0; i < 20 && !says(mActivity.getCurrentFocus(), mContext.getString(R.string.dearrow_provider)); i++) {
            press(KeyEvent.KEYCODE_DPAD_UP);
        }
        sleep(800);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(400);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(500);
        assertTrue(MainUIData.instance(mContext).isUnlocalizedTitlesEnabled());
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(800);
        assertFalse(MainUIData.instance(mContext).isUnlocalizedTitlesEnabled());
        shot("155-settings-switches");
        android.widget.CheckBox[] checks = new android.widget.CheckBox[2];
        mTest.runOnMainSync(() -> {
            ViewGroup lines = (ViewGroup) mActivity.getCurrentFocus().getParent();
            for (int i = 0; i < 2; i++) {
                checks[i] = lines.getChildAt(i).findViewById(android.R.id.checkbox);
            }
        });
        assertFalse("The other one should show as off", checks[0].isChecked());
        assertTrue(checks[1].isChecked());
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);

        // With the menu at the side, and in light
        FlexPrefs prefs = new FlexPrefs(mContext);
        prefs.setSideMenu(true);
        prefs.setDay(FlexDay.LIGHT, 7 * 60, 19 * 60, null);
        launch();
        openSettings();
        goTo(R.string.settings_player);
        shot("156-settings-side-light");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(300);
        assertFocus(R.string.settings_player);
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(700);
        assertTrue("Left should reach the side menu", menuHasFocus());
        shot("157-settings-side-menu");
        prefs.setSideMenu(false);

        // Behind a password
        GeneralData.instance(mContext).setSettingsPassword("1234");
        launch();
        openSettings();
        goTo(R.string.settings_player);
        shot("158-settings-locked");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(500);
        assertFocus(R.string.enter_settings_password);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("159-settings-password");
        GeneralData.instance(mContext).setSettingsPassword(null);
    }

    /** Past the sections faster than they open, to search */
    @Test
    public void fastMenu() {
        fillHome();
        hurryToSearch();
        shot("170-fast-to-search");
        assertEquals("Only search should stand out", 0, countMarked());

        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(2_500);
        assertFocus(R.string.header_settings);
        shot("171-back-to-settings");
        assertTrue("Settings should open", says(browse().requireView().findViewById(R.id.flex_content), mContext.getString(R.string.flex_customize)));

        // Down from search is still the section that's open, and so is up from there
        mTest.runOnMainSync(() -> browse().selectSection(0, true));
        sleep(2_500);
        fillHome();
        hurryToSearch();
        assertEquals("Only search should stand out", 0, countMarked());
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_000);
        assertTrue(contentHasFocus());
        shot("172-down-from-search");
        assertEquals("The open section should be marked", 1, countMarked());
        String open = ((com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection)
                Helpers.getField(browse(), "mCurrent")).getTitle();
        for (int i = 0; i < 4 && !menuHasFocus(); i++) {
            press(KeyEvent.KEYCODE_DPAD_UP);
            sleep(300);
        }
        shot("173-up-again");
        assertTrue("Up should reach " + open, focusSays(open));
    }

    private void hurryToSearch() {
        for (int i = 0; i < 4 && !menuHasFocus(); i++) {
            press(KeyEvent.KEYCODE_DPAD_UP);
            sleep(300);
        }
        assertTrue(menuHasFocus());
        for (int i = 0; i < 25 && !barHasFocus(); i++) {
            mTest.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT); // without a break
        }
        assertTrue(barHasFocus());
        sleep(1_000);
    }

    /** The sections that look like the open one */
    private int countMarked() {
        int[] result = new int[1];
        mTest.runOnMainSync(() -> {
            ViewGroup menu = (ViewGroup) Helpers.getField(browse(), "mMenuGrid");
            for (int i = 0; i < menu.getChildCount(); i++) {
                if (menu.getChildAt(i).isActivated()) {
                    result[0]++;
                }
            }
        });
        return result[0];
    }

    /** Moving videos in a playlist, in one that SmartTube keeps on the TV */
    /** Got 30 minutes? */
    @Test
    public void time() {
        List<Video> later = new ArrayList<>();
        for (int i = 0; i < VIDEOS.length; i++) {
            later.add(video(i));
        }
        assertEquals("10:35 + 14:48 + 3:51", Arrays.asList(0, 1, 4), chosen(later, FlexTime.choose(later, 30, 1)));
        assertEquals(Arrays.asList(0, 1, 2, 3, 4, 5), chosen(later, FlexTime.choose(later, 60, 1)));
        assertEquals("Faster takes more", Arrays.asList(0, 1, 2, 3, 4, 5), chosen(later, FlexTime.choose(later, 30, 2)));
        for (int minutes : FlexTime.MINUTES) {
            for (int i = 0; i < 20; i++) {
                List<Video> shuffled = new ArrayList<>(later);
                Collections.shuffle(shuffled);
                long total = FlexTime.totalMs(FlexTime.choose(shuffled, minutes, 1));
                assertTrue(minutes + " minutes became " + total / 1_000 + " seconds", Math.abs(total - minutes * 60_000L) <= 5 * 60_000L);
            }
        }
        assertEquals("As much as there is", Collections.singletonList(0), chosen(later, FlexTime.choose(later.subList(0, 1), 60, 1)));
        assertTrue("Too long for the time", FlexTime.choose(later.subList(1, 2), 5, 1).isEmpty());
        Video half = video(6);
        half.percentWatched = 50;
        assertEquals("Only what's left counts", 315_000, FlexTime.leftMs(half));
        Video live = video(7);
        live.isLive = true;
        Video finished = video(5);
        finished.percentWatched = 100;
        assertEquals("One of each in turn, once, and nothing that's over or live", Arrays.asList(0, 6, 1), chosen(later,
                FlexTime.mix(Arrays.asList(Arrays.asList(video(0), live, video(1)), Arrays.asList(half, finished, video(0))))));

        java.util.Map<String, List<Video>> places = new java.util.HashMap<>();
        places.put(FlexTime.WATCH_LATER, later);
        places.put(FlexPrefs.ROW_CONTINUE, Collections.singletonList(half));
        FlexTime.sTestVideos = places;
        try {
            fillHome();
            FlexBrowseFragment browse = browse();
            press(KeyEvent.KEYCODE_BACK); // to the menu
            press(KeyEvent.KEYCODE_DPAD_UP);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(300);
            shot("200-time-button");
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(3_000);
            shot("201-time");
            assertTrue(browse.isCovered());
            assertFocus(R.string.flex_play);
            assertEquals(Arrays.asList(0, 1, 4), lineup(later));

            press(KeyEvent.KEYCODE_DPAD_DOWN); // the first video, for another one
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(1_200);
            shot("202-time-swapped");
            assertEquals(Arrays.asList(2, 1, 4), lineup(later));
            assertTrue("The new one should have the focus", focusSays(VIDEOS[2][1]));

            press(KeyEvent.KEYCODE_DPAD_UP);
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            assertFocus(R.string.flex_time_another);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(1_200);
            shot("203-time-another");
            assertFalse(Arrays.asList(2, 1, 4).equals(lineup(later)));

            press(KeyEvent.KEYCODE_DPAD_LEFT);
            press(KeyEvent.KEYCODE_DPAD_LEFT); // the times
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(1_200);
            shot("204-time-hour");
            assertEquals("An hour", Arrays.asList(0, 1, 2, 3, 4, 5), lineup(later));
            assertEquals(60, new FlexPrefs(mContext).getTimeMinutes());

            press(KeyEvent.KEYCODE_DPAD_DOWN); // Watch later off, Continue watching on
            shot("205-time-places");
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(700);
            shot("206-time-nothing");
            assertTrue(lineup(later).isEmpty());
            for (int i = 0; i < 3; i++) {
                press(KeyEvent.KEYCODE_DPAD_DOWN);
            }
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(1_200);
            shot("207-time-unfinished");
            assertEquals(Collections.singletonList(6), lineup(later));
            assertEquals(Collections.singletonList(FlexPrefs.ROW_CONTINUE), new FlexPrefs(mContext).getTimeSources());
            for (int i = 0; i < 3; i++) {
                press(KeyEvent.KEYCODE_DPAD_UP);
            }
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(1_200);
            shot("208-time-two-places");

            // Plays all of it, one after the other, and that's it
            Video own = new Video();
            own.videoId = "someoneElse";
            mTest.runOnMainSync(() -> Playlist.instance().add(own));
            List<Integer> expected = lineup(later);
            assertTrue(expected.size() > 1);
            for (int i = 0; i < 3; i++) {
                press(KeyEvent.KEYCODE_DPAD_RIGHT);
            }
            press(KeyEvent.KEYCODE_DPAD_UP);
            for (int i = 0; i < 6 && !focusSays(mContext.getString(R.string.flex_play)); i++) {
                press(i < 4 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_LEFT);
            }
            assertFocus(R.string.flex_play);
            press(KeyEvent.KEYCODE_DPAD_CENTER);
            sleep(5_000);
            shot("209-time-playing");
            PlaybackPresenter presenter = PlaybackPresenter.instance(mContext);
            assertNotNull("The player should have opened", presenter.getView());
            List<?> controllers = (List<?>) Helpers.getField(presenter, "mEventListeners");
            VideoLoaderController[] loader = new VideoLoaderController[1];
            mTest.runOnMainSync(() -> {
                for (Object controller : controllers) {
                    if (controller instanceof VideoLoaderController) {
                        loader[0] = (VideoLoaderController) controller;
                    }
                }
                controllers.removeIf(item -> item instanceof ErrorFixerController); // it moves on by itself
            });
            List<Integer> played = new ArrayList<>();
            for (int i = 0; i < expected.size(); i++) {
                mTest.runOnMainSync(() -> {
                    played.addAll(chosen(later, Collections.singletonList(presenter.getVideo())));
                    loader[0].onEngineReleased(); // whatever it's still loading
                    loader[0].onPlayEnd();
                });
                sleep(1_000);
            }
            assertEquals(expected, played);
            sleep(2_500);
            shot("210-time-over");
            mTest.runOnMainSync(() -> assertTrue("It should be back on the main screen", browse().isResumed()));
            assertFalse(browse().isCovered());
            mTest.runOnMainSync(() -> assertTrue("What was in the queue stays", Playlist.instance().contains(own)));
        } finally {
            FlexTime.sTestVideos = null;
            mTest.runOnMainSync(() -> Playlist.instance().clear());
        }
    }

    private static List<Integer> chosen(List<Video> from, List<Video> videos) {
        List<Integer> result = new ArrayList<>();
        for (Video video : videos) {
            for (int i = 0; i < from.size(); i++) {
                if (from.get(i).videoId.equals(video.videoId)) {
                    result.add(i);
                }
            }
        }
        return result;
    }

    private List<Integer> lineup(List<Video> from) {
        List<Integer> result = new ArrayList<>();
        mTest.runOnMainSync(() -> {
            ViewGroup root = (ViewGroup) browse().requireView();
            for (int i = 0; i < root.getChildCount(); i++) {
                if (root.getChildAt(i) instanceof FlexTimeView) {
                    result.addAll(chosen(from, ((FlexTimeView) root.getChildAt(i)).getLineup()));
                }
            }
        });
        return result;
    }

    @Test
    public void rearrange() {
        List<com.liskovsoft.mediaserviceinterfaces.data.ItemGroup.Item> items = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            Video video = video(i % VIDEOS.length);
            String id = i < VIDEOS.length ? video.videoId : "madeUpVid" + (10 + i);
            items.add(new com.liskovsoft.youtubeapi.channelgroups.models.ItemImpl(null, i < VIDEOS.length ? video.title : "Film " + (i + 1),
                    video.cardImageUrl, id, video.secondTitle, video.badge, -1));
        }
        com.liskovsoft.mediaserviceinterfaces.data.ItemGroup group =
                com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.createPlaylistGroup("Film night", null, items);
        com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.addPlaylistGroup(group);
        List<String> order = new ArrayList<>();
        for (com.liskovsoft.mediaserviceinterfaces.data.ItemGroup.Item item : items) {
            order.add(item.getVideoId());
        }
        Video playlist = new Video();
        playlist.playlistId = group.getId();
        playlist.title = "Film night";
        mTest.runOnMainSync(() -> ChannelUploadsPresenter.instance(mActivity).openChannel(playlist));
        sleep(6_000);
        shot("180-own-playlist");
        assertEquals(order, shownOrder());
        int columns = uploads().getGridPresenter().getNumberOfColumns();

        // With the button on top, one after the other
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        assertTrue("There should be a button for it", pageFocusSays(R.string.flex_rearrange));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        shot("181-rearranging");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(300);
        shot("182-picked-up");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(700);
        shot("183-moved");
        order.add(1 + columns, order.remove(0));
        assertEquals(order, shownOrder());
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("184-put-down");
        assertEquals(order, keptOrder(group));
        assertEquals("The one that was moved should keep the focus", 1 + columns, uploads().getPosition());

        // To the very end, where the last row isn't full, and back again instead
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        for (int i = 2; i < columns; i++) { // to the last column, which has nothing below it
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        for (int i = 0; i < 3; i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        sleep(700);
        shot("185-at-the-end");
        List<String> moving = new ArrayList<>(order);
        moving.add(moving.remove(1 + columns));
        assertEquals(moving, shownOrder());
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        shot("186-put-back");
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));
        press(KeyEvent.KEYCODE_BACK);
        sleep(700);
        assertNotNull("Back should only end the rearranging", uploads());
        shot("187-done");

        // From the menu of a video
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_500);
        shot("188-menu");
        pickInPanel(R.string.flex_move);
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(700);
        shot("189-just-one");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        order.add(columns, order.remove(1 + columns));
        assertEquals(order, shownOrder());
        shot("189b-just-one-saved");
        sleep(2_500);
        assertEquals(order, keptOrder(group));

        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_500);
        pickInPanel(R.string.flex_move_top);
        order.add(0, order.remove(1 + columns));
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));
        int[] focused = new int[1];
        mTest.runOnMainSync(() -> focused[0] = uploads().getBrowseGrid().getChildAdapterPosition(uploads().getBrowseGrid().getFocusedChild()));
        assertEquals("The focus should stay in its place", 1 + columns, focused[0]);
        assertEquals(1 + columns, uploads().getPosition());
        shot("189c-to-the-top");

        // The same on YouTube, which this can only pretend
        List<String> theirs = new ArrayList<>(Arrays.asList("a", "b", "c", "d", "e"));
        boolean[] stubborn = new boolean[1];
        FlexPlaylistOrder.sTestYouTube = (call, data) -> {
            try {
                org.json.JSONObject question = new org.json.JSONObject(data);
                assertEquals("PL_a_playlist_on_youtube", question.getString("playlistId"));
                if (call.equals("next")) {
                    String id = question.getString("videoId");
                    return "{\"currentVideoEndpoint\":{\"watchEndpoint\":{\"videoId\":\"" + id + "\",\"index\":" + theirs.indexOf(id)
                            + ",\"playlistSetVideoId\":\"place-" + id + "\"}}}";
                }
                assertEquals("browse/edit_playlist", call);
                org.json.JSONObject action = question.getJSONArray("actions").getJSONObject(0);
                boolean after = action.getString("action").equals("ACTION_MOVE_VIDEO_AFTER");
                if (!stubborn[0]) {
                    String moved = action.getString("setVideoId").replace("place-", "");
                    theirs.remove(moved);
                    String neighbor = action.getString(after ? "movedSetVideoIdPredecessor" : "movedSetVideoIdSuccessor").replace("place-", "");
                    theirs.add(theirs.indexOf(neighbor) + (after ? 1 : 0), moved);
                }
                return "{\"status\":\"STATUS_SUCCEEDED\"}";
            } catch (org.json.JSONException e) {
                throw new AssertionError(e);
            }
        };
        assertEquals(FlexPlaylistOrder.SAVED, moveOnYouTube("a", "d", true));
        assertEquals(Arrays.asList("b", "c", "d", "a", "e"), theirs);
        assertEquals(FlexPlaylistOrder.SAVED, moveOnYouTube("e", "b", false));
        assertEquals(Arrays.asList("e", "b", "c", "d", "a"), theirs);
        stubborn[0] = true;
        assertEquals("It should notice that nothing changed", FlexPlaylistOrder.KEPT, moveOnYouTube("a", "b", true));
        FlexPlaylistOrder.sTestYouTube = (call, data) -> {
            throw new java.io.IOException("YouTube answered 403");
        };
        assertEquals(FlexPlaylistOrder.FAILED, moveOnYouTube("a", "b", true));
        FlexPlaylistOrder.sTestYouTube = null;
        com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.removePlaylistGroup(group.getId());
    }

    /** Several videos of a playlist at once */
    @Test
    public void clean() {
        com.liskovsoft.mediaserviceinterfaces.data.ItemGroup other = localPlaylist("Rainy days", 7);
        com.liskovsoft.mediaserviceinterfaces.data.ItemGroup group = localPlaylist("Film night", 0, 1, 2, 3, 4, 5, 6);
        List<String> order = keptOrder(group);
        openPlaylist(group);
        shot("220-playlist-total");
        assertTrue("The length should be there", pageSays("7 videos \u2022 1 h 12 min"));

        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(300);
        assertTrue(pageFocusSays(R.string.flex_clean));
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        shot("221-clean");
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        shot("222-clean-ticked");
        assertTrue(pageSays("2 videos \u2022 23 min"));

        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("223-clean-actions");
        pickInPanel(R.string.flex_clean_bottom);
        order.add(order.remove(1));
        order.add(order.remove(2));
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));
        shot("224-clean-at-the-end");

        // The last one, somewhere in between
        int columns = uploads().getGridPresenter().getNumberOfColumns();
        mTest.runOnMainSync(() -> uploads().setPosition(6));
        sleep(500);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        pickInPanel(R.string.flex_clean_place);
        mTest.runOnMainSync(() -> uploads().setPosition(2));
        sleep(700);
        shot("225-clean-place");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        order.add(2, order.remove(6));
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));
        assertTrue(columns > 1);

        // A copy in the other playlist, which already has one of them or not
        mTest.runOnMainSync(() -> uploads().setPosition(0));
        sleep(500);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        pickInPanel(R.string.flex_clean_copy_to);
        sleep(1_000);
        shot("226-clean-playlists");
        pickInPanel("Rainy days");
        assertEquals(order, shownOrder());
        assertEquals(Arrays.asList(order.get(0), order.get(1), VIDEOS[7][0]), keptOrder(other));

        // Gone, after a question
        mTest.runOnMainSync(() -> uploads().setPosition(4));
        sleep(2_500);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        pickInPanel(R.string.flex_clean_remove);
        shot("227-clean-question");
        assertEquals("Not without asking", order, keptOrder(group));
        pickInPanel(R.string.btn_confirm);
        String removed = order.remove(4);
        shot("228-clean-removed");
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));

        // From here to there
        mTest.runOnMainSync(() -> uploads().setPosition(3));
        sleep(2_500);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        pickInPanel(R.string.flex_clean_move_to);
        sleep(1_000);
        pickInPanel("Rainy days");
        String moved = order.remove(3);
        assertEquals(order, shownOrder());
        assertEquals(order, keptOrder(group));
        assertEquals(moved, keptOrder(other).get(0));
        assertFalse(keptOrder(other).contains(removed));

        // Back unticks, and then it's over
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        press(KeyEvent.KEYCODE_BACK);
        press(KeyEvent.KEYCODE_BACK);
        sleep(700);
        shot("229-clean-done");
        assertNotNull("Back should only end the cleaning", uploads());
        assertFalse(pageSays(mContext.getString(R.string.flex_clean_done)));

        com.liskovsoft.mediaserviceinterfaces.data.ItemGroup doubles = localPlaylist("Doubles", 0, 1, 0, 2, 1, 0);
        openPlaylist(doubles);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(700);
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("229b-clean-doubles");
        assertTrue(panelSays("Remove 3 duplicates"));

        cleanOnYouTube();
        for (com.liskovsoft.mediaserviceinterfaces.data.ItemGroup made : Arrays.asList(group, other, doubles)) {
            com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.removePlaylistGroup(made.getId());
        }
    }

    /** The same on YouTube, which this can only pretend. A video is one letter, and its place has a number too. */
    private void cleanOnYouTube() {
        List<String> theirs = new ArrayList<>(Arrays.asList("a1", "b2", "c3", "a4", "d5", "a6", "e7"));
        String playlist = "PL_a_playlist_on_youtube";
        List<String> edits = new ArrayList<>();
        FlexPlaylistOrder.sTestYouTube = (call, data) -> {
            try {
                org.json.JSONObject question = new org.json.JSONObject(data);
                if (call.equals("next")) {
                    for (int i = 0; i < theirs.size(); i++) {
                        if (theirs.get(i).startsWith(question.getString("videoId"))) {
                            return "{\"currentVideoEndpoint\":{\"watchEndpoint\":{\"videoId\":\"" + question.getString("videoId")
                                    + "\",\"index\":" + i + ",\"playlistSetVideoId\":\"" + theirs.get(i) + "\"}}}";
                        }
                    }
                    return "{}";
                }
                if (call.equals("playlist/get_add_to_playlist")) {
                    String id = question.getJSONArray("videoIds").getString(0);
                    boolean has = false;
                    for (String place : theirs) {
                        has |= place.startsWith(id);
                    }
                    return "{\"contents\":[{\"addToPlaylistRenderer\":{\"playlists\":[{\"playlistAddToOptionRenderer\":{\"playlistId\":\"WL\","
                            + "\"title\":{\"simpleText\":\"Watch later\"},\"containsSelectedVideos\":\"NONE\"}},{\"playlistAddToOptionRenderer\":{\"playlistId\":\""
                            + playlist + "\",\"title\":{\"simpleText\":\"Theirs\"},\"containsSelectedVideos\":\"" + (has ? "ALL" : "NONE") + "\"}}]}}]}";
                }
                assertEquals("browse/edit_playlist", call);
                assertEquals(playlist, question.getString("playlistId"));
                org.json.JSONArray actions = question.getJSONArray("actions");
                edits.add(actions.length() + "");
                for (int i = 0; i < actions.length(); i++) {
                    org.json.JSONObject action = actions.getJSONObject(i);
                    switch (action.getString("action")) {
                        case "ACTION_REMOVE_VIDEO_BY_VIDEO_ID":
                            String id = action.getString("removedVideoId");
                            theirs.removeIf(place -> place.startsWith(id));
                            break;
                        case "ACTION_REMOVE_VIDEO":
                            assertTrue(theirs.remove(action.getString("setVideoId")));
                            break;
                        case "ACTION_ADD_VIDEO":
                            theirs.add(action.getString("addedVideoId") + "9");
                            break;
                        default:
                            boolean after = action.getString("action").equals("ACTION_MOVE_VIDEO_AFTER");
                            theirs.remove(action.getString("setVideoId"));
                            theirs.add(theirs.indexOf(action.getString(after ? "movedSetVideoIdPredecessor" : "movedSetVideoIdSuccessor")) + (after ? 1 : 0),
                                    action.getString("setVideoId"));
                            break;
                    }
                }
                return "{\"status\":\"STATUS_SUCCEEDED\"}";
            } catch (org.json.JSONException e) {
                throw new AssertionError(e);
            }
        };
        try {
            FlexPlaylistOrder.Progress none = (done, all) -> { };
            assertEquals(FlexPlaylistOrder.SAVED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.remove(playlist, Collections.emptyList(), Collections.singletonMap("a", 2), none, callback)));
            assertEquals("One of them stays", Arrays.asList("b2", "c3", "d5", "a6", "e7"), theirs);
            edits.clear();
            assertEquals(FlexPlaylistOrder.SAVED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.moveAll(playlist, Arrays.asList("d", "e"), "b", false, none, callback)));
            assertEquals(Arrays.asList("d5", "e7", "b2", "c3", "a6"), theirs);
            assertEquals("All in one go", Collections.singletonList("2"), edits);
            assertEquals(FlexPlaylistOrder.SAVED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.moveAll(playlist, Arrays.asList("d", "b"), "a", true, none, callback)));
            assertEquals(Arrays.asList("e7", "c3", "a6", "d5", "b2"), theirs);
            assertEquals(FlexPlaylistOrder.SAVED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.remove(playlist, Arrays.asList("c", "b"), Collections.emptyMap(), none, callback)));
            assertEquals(Arrays.asList("e7", "a6", "d5"), theirs);
            Video known = new Video();
            known.videoId = "a";
            Video fresh = new Video();
            fresh.videoId = "x";
            assertEquals(FlexPlaylistOrder.SAVED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.add(playlist, Arrays.asList(known, fresh), none, callback)));
            assertEquals("Only what's not in there yet", Arrays.asList("e7", "a6", "d5", "x9"), theirs);
            java.util.Map<String, String> own = asked(callback -> FlexPlaylistOrder.getOwn("a", callback));
            assertEquals("Theirs", own.get(playlist));
            assertTrue(own.containsValue("Film night"));

            FlexPlaylistOrder.sTestYouTube = (call, data) -> {
                throw new java.io.IOException("YouTube answered 403");
            };
            assertEquals(FlexPlaylistOrder.FAILED, (int) FlexScreensTest.<Integer>asked(callback ->
                    FlexPlaylistOrder.remove(playlist, Collections.singletonList("a"), Collections.emptyMap(), none, callback)));
        } finally {
            FlexPlaylistOrder.sTestYouTube = null;
        }
    }

    private interface Asked<T> {
        void ask(FlexPlaylistOrder.Callback<T> callback);
    }

    private static <T> T asked(Asked<T> asked) {
        List<T> result = new ArrayList<>();
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        asked.ask(answer -> {
            result.add(answer);
            done.countDown();
        });
        try {
            assertTrue(done.await(20, java.util.concurrent.TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        return result.get(0);
    }

    private static com.liskovsoft.mediaserviceinterfaces.data.ItemGroup localPlaylist(String name, int... indexes) {
        List<com.liskovsoft.mediaserviceinterfaces.data.ItemGroup.Item> items = new ArrayList<>();
        for (int index : indexes) {
            Video video = video(index);
            items.add(new com.liskovsoft.youtubeapi.channelgroups.models.ItemImpl(null, video.title, video.cardImageUrl, video.videoId, video.secondTitle, video.badge, -1));
        }
        com.liskovsoft.mediaserviceinterfaces.data.ItemGroup group =
                com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.createPlaylistGroup(name, null, items);
        com.liskovsoft.youtubeapi.playlistgroups.PlaylistGroupServiceImpl.addPlaylistGroup(group);
        return group;
    }

    private void openPlaylist(com.liskovsoft.mediaserviceinterfaces.data.ItemGroup group) {
        Video playlist = new Video();
        playlist.playlistId = group.getId();
        playlist.title = group.getTitle();
        mTest.runOnMainSync(() -> ChannelUploadsPresenter.instance(mActivity).openChannel(playlist));
        sleep(6_000);
    }

    private boolean pageSays(String text) {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> result[0] = says(uploads().getView(), text));
        return result[0];
    }

    private int moveOnYouTube(String id, String neighborId, boolean after) {
        int[] result = {-1};
        java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
        FlexPlaylistOrder.move("PL_a_playlist_on_youtube", id, neighborId, after, answer -> {
            result[0] = answer;
            done.countDown();
        });
        try {
            assertTrue(done.await(20, java.util.concurrent.TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        return result[0];
    }

    private FlexUploadsFragment uploads() {
        return (FlexUploadsFragment) ChannelUploadsPresenter.instance(mContext).getView();
    }

    private List<String> shownOrder() {
        List<String> result = new ArrayList<>();
        mTest.runOnMainSync(() -> {
            for (Video video : ((com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter) uploads().getAdapter()).getAll()) {
                result.add(video.videoId);
            }
        });
        return result;
    }

    private static List<String> keptOrder(com.liskovsoft.mediaserviceinterfaces.data.ItemGroup group) {
        List<String> result = new ArrayList<>();
        for (com.liskovsoft.mediaserviceinterfaces.data.ItemGroup.Item item : group.getItems()) {
            result.add(item.getVideoId());
        }
        return result;
    }

    private boolean pageFocusSays(int nameResId) {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> result[0] = says(uploads().requireActivity().getCurrentFocus(), mContext.getString(nameResId)));
        return result[0];
    }

    /** Goes down the lines of a panel to this one, and picks it */
    private void pickInPanel(int nameResId) {
        pickInPanel(mContext.getString(nameResId));
    }

    private void pickInPanel(String name) {
        boolean[] found = new boolean[1];
        for (int i = 0; i < 12 && !found[0]; i++) {
            if (i > 0) {
                press(KeyEvent.KEYCODE_DPAD_DOWN);
            }
            mTest.runOnMainSync(() -> {
                Object panel = com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(mContext).getView();
                found[0] = panel instanceof FlexDialogFragment && says(((FlexDialogFragment) panel).getActivity().getCurrentFocus(), name);
            });
        }
        assertTrue(name + " should be in the menu", found[0]);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_800);
    }

    /** Nothing typed, nobody signed in, nothing loaded */
    @Test
    public void blanks() {
        com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter presenter =
                com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter.instance(mContext);
        com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError signIn =
                new com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError(mActivity);
        FlexBrowseFragment browse = browse();
        FlexMenuAdapter menu = (FlexMenuAdapter) Helpers.getField(browse, "mMenu");
        assertNotNull(menu);
        int[] sections = {MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_USER_PLAYLISTS, MediaGroup.TYPE_CHANNEL_UPLOADS};
        for (int section : sections) {
            mTest.runOnMainSync(() -> browse.selectSection(menu.indexOf(section), false));
            sleep(4_000);
            shot("160-empty-" + section);
        }
        mTest.runOnMainSync(() -> browse.selectSection(menu.indexOf(MediaGroup.TYPE_SUBSCRIPTIONS), true));
        sleep(3_000);
        if (!contentHasFocus()) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
            sleep(500);
        }
        assertFocus(R.string.flex_sign_in);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(300);
        assertTrue("Up should reach the menu", menuHasFocus());
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(300);
        assertFocus(R.string.flex_sign_in);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertFocus(R.string.flex_hide_section);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_500);
        assertFalse(SidebarService.instance(mContext).isSectionPinned(MediaGroup.TYPE_SUBSCRIPTIONS));
        assertEquals("It should be gone from the menu", -1, menu.indexOf(MediaGroup.TYPE_SUBSCRIPTIONS));
        shot("161-hidden");
        mTest.runOnMainSync(() -> presenter.enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, true));
        sleep(1_000);

        // Without anything played yet, and something that went wrong
        mTest.runOnMainSync(() -> {
            VideoStateService.instance(mContext).clear();
            browse.selectSection(menu.indexOf(MediaGroup.TYPE_HISTORY), true);
        });
        sleep(4_000);
        shot("162-empty-history");
        mTest.runOnMainSync(() -> browse.showError(new com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError(
                mActivity, new IllegalStateException("Unable to resolve host www.youtube.com"))));
        sleep(1_500);
        shot("163-failed");
        mTest.runOnMainSync(() -> browse.showError(new com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError(mActivity, null)));
        sleep(1_500);
        shot("164-nothing");

        // Signing in, as far as that goes without an account
        mTest.runOnMainSync(signIn::onAction);
        sleep(9_000);
        shot("165-sign-in");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("166-sign-in-checking");
        assertFalse("It should wait for YouTube",
                shellText("dumpsys activity activities").matches("(?s).*mResumedActivity[^\n]*BrowseActivity.*"));
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        assertTrue(shellText("dumpsys activity activities").matches("(?s).*mResumedActivity[^\n]*BrowseActivity.*"));

        // Search, before typing
        mTest.runOnMainSync(() -> {
            Video news = video(3);
            news.channelId = "UC16niRr50-MSBwiO3YDb3RA";
            VideoStateService.instance(mContext).save(new State(news, 60_000, 640_000));
            VideoStateService.instance(mContext).save(new State(video(0), 60_000, 640_000));
        });
        mTest.runOnMainSync(() -> SearchPresenter.instance(mActivity).startSearch(null));
        sleep(12_000);
        shot("167-search-blank");
        press(KeyEvent.KEYCODE_BACK); // the keyboard, if it's up
        sleep(1_000);
        shot("168-search-blank-no-keyboard");
    }

    /** Downloads the latest release for real, the way a person would, and goes as far as Android's installer. */
    @Test
    public void update() {
        openSettings();
        goTo(R.string.settings_about);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("80-about");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(300);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // check for updates
        sleep(45_000);
        shot("81-update-found");
        assertTrue("The update should have its page", browse().isCovered());
        press(KeyEvent.KEYCODE_DPAD_CENTER); // install
        for (int i = 0; i < 6; i++) {
            sleep(1_000);
            shot("82-after-install-" + i);
        }
        String front = shellText("dumpsys activity activities");
        for (String line : front.split("\n")) {
            if (line.contains("mResumedActivity") || line.contains("ResumedActivity:") || line.contains("* Hist")) {
                android.util.Log.i("TestRunner", "front: " + line.trim());
            }
        }
        assertTrue("Android's installer should be in front", front.matches("(?s).*mResumedActivity[^\n]*packageinstaller.*"));
        shell("input keyevent 4");
        sleep(2_500);
        shot("83b-after-installer");
    }

    /** What used to go wrong */
    @Test
    public void regressions() {
        Playlist queue = Playlist.instance();
        VideoStateService states = VideoStateService.instance(mContext);
        Video half = video(0);
        List<State> before = new ArrayList<>();
        boolean[] played = new boolean[1];
        mTest.runOnMainSync(() -> {
            // The queue is at its first video, and a short one is half watched
            queue.clear();
            for (int i = 4; i < 7; i++) {
                queue.add(video(i));
            }
            queue.setCurrent(video(4));
            states.clear();
            states.save(new State(half, 150_000, 300_000));
            states.save(new State(video(1), 200_000, 640_000));
            half.percentWatched = 50;
            before.addAll(states.getStates());

            FlexBannerPlayer player = new FlexBannerPlayer(mActivity, null);
            player.setMute(true);
            player.openVideo(half);
            played[0] = player.isEngineInitialized();
            player.finish();
        });
        assertTrue("The preview should have started", played[0]);
        assertEquals("A preview shouldn't get into the queue", 3, queue.getAll().size());
        assertEquals(video(4), queue.getCurrent());
        assertEquals(video(5), queue.getNext());
        assertEquals("A preview shouldn't touch what was watched", before, new ArrayList<>(states.getStates()));
        assertEquals(150_000, states.getByVideoId(half.videoId).positionMs);
        assertEquals(50, half.percentWatched, 0.1);

        // Two channels in a row
        Video first = new Video();
        first.channelId = "UCSMOQeBJ2RAnuFungnQOxLg";
        first.title = "Blender";
        mTest.runOnMainSync(() -> {
            ChannelPresenter.instance(mActivity).openChannel(first);
            ChannelPresenter.instance(mActivity).openChannel("UC16niRr50-MSBwiO3YDb3RA");
        });
        assertEquals("UC16niRr50-MSBwiO3YDb3RA", ChannelPresenter.instance(mActivity).getChannelId());
        sleep(9_000);
        shot("84-second-channel");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
    }

    /** The light look, and when it's on */
    @Test
    public void dayNight() {
        // Sunrise and sunset in Miami on December 26, 2026: 7:05 AM and 5:37 PM
        java.util.TimeZone zone = java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/New_York"));
            List<FlexDay.Place> places = FlexDay.places(mContext);
            FlexDay.Place miami = null;
            for (FlexDay.Place place : places) {
                miami = place.name.equals("Miami, FL") ? place : miami;
            }
            assertNotNull(miami);
            assertEquals("New York, NY", places.get(0).name);
            assertEquals(miami.toString(), FlexDay.Place.from(miami.toString()).toString());
            long day = 1_798_300_800_000L; // 11 AM there
            java.util.Date[] times = FlexDay.sunTimes(miami, day);
            java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
            assertEquals("07:06 17:38", format.format(times[0]) + " " + format.format(times[1]));
            assertTrue(FlexDay.isLight(mContext, FlexDay.SUN, 0, 0, miami, day));
            assertFalse(FlexDay.isLight(mContext, FlexDay.SUN, 0, 0, miami, day + 7 * 3_600_000L));
            assertTrue(FlexDay.isLight(mContext, FlexDay.TIMES, 9 * 60, 13 * 60, null, day));
            assertFalse(FlexDay.isLight(mContext, FlexDay.TIMES, 13 * 60, 9 * 60, null, day));
            assertTrue("Past midnight", FlexDay.isBetween(30, 20 * 60, 60));
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("US/Eastern")); // the same under an old name
            assertFalse(FlexDay.places(mContext).isEmpty());
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT"));
            assertFalse(FlexDay.places(mContext).isEmpty());
            for (FlexDay.Place place : FlexDay.places(mContext)) {
                assertTrue(place.name, Math.abs(place.longitude) < 35);
            }
        } finally {
            java.util.TimeZone.setDefault(zone);
        }
        assertFalse(FlexDay.isLightScreen(mActivity));

        // Every screen
        new FlexPrefs(mContext).setDay(FlexDay.LIGHT, 7 * 60, 19 * 60, null);
        launch();
        assertTrue(FlexDay.isLightScreen(mActivity));
        fillHome();
        shot("100-light-home");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        sleep(1_500);
        shot("101-light-second-row");
        hold(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("102-light-video-menu");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(800);
        shot("103-light-banner");
        press(KeyEvent.KEYCODE_DPAD_UP);
        sleep(800);
        shot("104-light-menu");
        openSettings();
        shot("105-light-settings");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("106-light-customize");
        for (int i = 0; i < 3; i++) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT);
            sleep(400);
        }
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // always light, always dark
        sleep(500);
        shot("107-light-colors-dark");
        press(KeyEvent.KEYCODE_DPAD_CENTER); // the sun
        sleep(500);
        shot("108-light-colors-sun");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("109-light-cities");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("110-light-city-picked");
        press(KeyEvent.KEYCODE_DPAD_UP);
        press(KeyEvent.KEYCODE_DPAD_CENTER); // times
        sleep(500);
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(2_000);
        shot("111-light-times");
        press(KeyEvent.KEYCODE_DPAD_DOWN);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_500);
        shot("112-light-time-picked");
        press(KeyEvent.KEYCODE_BACK);
        sleep(4_000);
        FlexPrefs prefs = new FlexPrefs(mContext);
        assertEquals(FlexDay.TIMES, prefs.getDayMode());
        assertEquals(7 * 60 + 15, prefs.getDayStart());
        assertNotNull(prefs.getPlace());

        // SmartTube's own screens
        prefs.setDay(FlexDay.LIGHT, 7 * 60, 19 * 60, null);
        prefs.setSideMenu(true);
        launch();
        fillHome();
        press(KeyEvent.KEYCODE_DPAD_LEFT);
        sleep(1_000);
        shot("113-light-side-menu");
        prefs.setSideMenu(false);
        prefs.setCardOutline(false);
        launch();
        fillHome();
        shot("113b-light-filled");
        openSettings();
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        shot("113c-light-filled-settings");
        prefs.setCardOutline(true);
        launch();
        mTest.runOnMainSync(() -> SearchPresenter.instance(mActivity).startSearch("blender"));
        sleep(9_000);
        shot("114-light-search");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        mTest.runOnMainSync(() -> ChannelPresenter.instance(mActivity).openChannel("UCSMOQeBJ2RAnuFungnQOxLg"));
        sleep(9_000);
        shot("115-light-channel");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.SignInPresenter.instance(mActivity).start());
        sleep(6_000);
        shot("116-light-sign-in");
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_500);
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.PlayerSettingsPresenter.instance(mActivity).show());
        sleep(2_000);
        shot("117-light-settings-dialog");
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("118-light-settings-dialog-in");
        press(KeyEvent.KEYCODE_BACK);
        press(KeyEvent.KEYCODE_BACK);
        sleep(1_000);

        // The player and what opens over it stay dark
        mTest.runOnMainSync(() -> PlaybackPresenter.instance(mActivity).openVideo(video(0)));
        sleep(6_000);
        press(KeyEvent.KEYCODE_DPAD_CENTER);
        sleep(1_000);
        shot("119-light-player");
        mTest.runOnMainSync(() -> com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.PlayerSettingsPresenter.instance(mContext).show());
        sleep(2_000);
        shot("120-light-player-dialog");

        // It changes over by itself, once nobody has touched anything for a while
        launch();
        fillHome();
        assertTrue(FlexDay.isLightScreen(mActivity));
        Instrumentation.ActivityMonitor next = mTest.addMonitor(BrowseActivity.class.getName(), null, false);
        prefs.setDay(FlexDay.DARK, 7 * 60, 19 * 60, null);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        sleep(10_000);
        assertEquals("Not while it's in use", 0, next.getHits());
        android.app.Activity dark = next.waitForActivityWithTimeout(70_000);
        assertNotNull("It should have changed over", dark);
        assertFalse(FlexDay.isLightScreen(dark));
        mActivity = (FragmentActivity) dark;
        sleep(5_000);
        fillHome();
        assertTrue(contentHasFocus());
        shot("121-back-to-dark");
    }

    /** Cards that have scrolled into view should have their pictures right away. */
    @Test
    public void scrolling() {
        FlexBrowseFragment browse = browse();
        mTest.runOnMainSync(() -> browse.selectSection(7, true)); // Music: rows from YouTube, no sign-in
        sleep(12_000);
        press(KeyEvent.KEYCODE_DPAD_RIGHT);
        StringBuilder report = new StringBuilder();
        shellText("dumpsys gfxinfo " + mContext.getPackageName() + " reset");
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < 5; i++) {
                press(round == 0 ? KeyEvent.KEYCODE_DPAD_DOWN : KeyEvent.KEYCODE_DPAD_UP);
                sleep(100);
                report.append(round).append('.').append(i).append(' ').append(pictures());
                sleep(350);
                report.append(", then ").append(pictures()).append('\n');
                sleep(700);
            }
        }
        for (String line : shellText("dumpsys gfxinfo " + mContext.getPackageName()).split("\n")) {
            if (line.contains("frames") || line.contains("percentile") || line.contains("Slow") || line.startsWith("HISTOGRAM")) {
                report.append(line.trim()).append('\n');
            }
        }
        shot("83-scrolled");
        try (FileOutputStream out = new FileOutputStream(new File(mContext.getFilesDir(), "shots/scrolling.txt"))) {
            out.write(report.toString().getBytes());
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private String pictures() {
        int[] count = new int[2];
        mTest.runOnMainSync(() -> countPictures(mActivity.getWindow().getDecorView(), count));
        return count[0] + " of " + count[1] + " cards have a picture";
    }

    private static void countPictures(View view, int[] count) {
        if (view.getId() == R.id.main_image && view.getGlobalVisibleRect(new android.graphics.Rect())) {
            count[1]++;
            count[0] += ((android.widget.ImageView) view).getDrawable() != null ? 1 : 0;
        } else if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                countPictures(((ViewGroup) view).getChildAt(i), count);
            }
        }
    }

    private boolean focusSays(String text) {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> result[0] = says(mActivity.getCurrentFocus(), text));
        return result[0];
    }

    private String shellText(String command) {
        try (java.io.InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(
                mTest.getUiAutomation().executeShellCommand(command));
             java.util.Scanner scanner = new java.util.Scanner(in).useDelimiter("\\A")) {
            return scanner.hasNext() ? scanner.next() : "";
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void backToMenuScreen() {
        for (int i = 0; i < 4; i++) { // the player's controls take the first press
            boolean[] resumed = new boolean[1];
            mTest.runOnMainSync(() -> resumed[0] = browse().isResumed());
            if (resumed[0]) {
                break;
            }
            press(KeyEvent.KEYCODE_BACK);
            sleep(2_500);
        }
    }

    private static boolean i(int index) {
        return index % 2 == 0;
    }

    private void openImport() {
        openSettings();
        goTo(R.string.flex_import_tile);
    }

    /** Down the list of settings, or of what's in one of them */
    private void goTo(int nameResId) {
        String name = mContext.getString(nameResId);
        for (int i = 0; i < 20 && !says(mActivity.getCurrentFocus(), name); i++) {
            press(KeyEvent.KEYCODE_DPAD_DOWN);
        }
        assertFocus(nameResId);
        sleep(800);
    }

    private void assertFocus(int nameResId) {
        String name = mContext.getString(nameResId);
        assertTrue(name + " should have the focus", says(mActivity.getCurrentFocus(), name));
    }

    private static boolean says(View view, String text) {
        if (view instanceof TextView) {
            return text.contentEquals(((TextView) view).getText());
        }
        if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                if (says(((ViewGroup) view).getChildAt(i), text)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void openSettings() {
        FlexBrowseFragment browse = browse();
        mTest.runOnMainSync(() -> browse.selectSection(100, true)); // the last one
        sleep(2_500);
        assertTrue("Settings should have the focus", contentHasFocus());
    }

    /**
     * Signed out there's no home feed, so the test plays the part of SmartTube's presenter.
     */
    private void fillHome() {
        FlexBrowseFragment browse = browse();
        BrowseSection home = new BrowseSection(MediaGroup.TYPE_HOME, mContext.getString(R.string.header_home), BrowseSection.TYPE_ROW, R.drawable.icon_home);
        mTest.runOnMainSync(() -> browse.selectSection(0, true));
        sleep(4_000);
        mTest.runOnMainSync(() -> {
            VideoGroup first = VideoGroup.from(home);
            first.setAction(VideoGroup.ACTION_REPLACE);
            browse.updateSection(first);
            for (int row = 0; row < 3; row++) {
                List<Video> videos = new ArrayList<>();
                for (int i = 0; i < VIDEOS.length; i++) {
                    videos.add(video((i + row * 3 + 3) % VIDEOS.length));
                }
                VideoGroup group = VideoGroup.from(videos, home, row);
                group.setId(1000 + row);
                group.setTitle(new String[]{"Recommended", "Animation", "New to you"}[row]);
                browse.updateSection(group);
            }
            browse.isEmpty(); // SmartTube asks once its feed ends
        });
        sleep(4_000);
    }

    private static Video video(int index) {
        String[] data = VIDEOS[index];
        Video video = new Video();
        video.videoId = data[0];
        video.title = data[1];
        video.author = data[2];
        video.secondTitle = data[2] + " \u2022 " + (index + 1) * 37 + "K views \u2022 " + (index + 2) + " days ago";
        video.badge = data[3];
        video.cardImageUrl = "https://i.ytimg.com/vi/" + data[0] + "/hqdefault.jpg";
        return video;
    }

    private FlexBrowseFragment browse() {
        FragmentActivity activity = mActivity;
        return (FlexBrowseFragment) activity.getSupportFragmentManager().findFragmentById(R.id.main_frame);
    }

    private boolean contentHasFocus() {
        return hasFocus(R.id.flex_content);
    }

    private boolean menuHasFocus() {
        return hasFocus(R.id.flex_bar);
    }

    private boolean barHasFocus() {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> {
            View view = mActivity.getCurrentFocus();
            result[0] = view != null && view.getParent() instanceof FlexBarView;
        });
        return result[0];
    }

    /** SmartTube tries again and moves on when a video doesn't load, which brings up the controls. */
    private void stayOnThisVideo(PlaybackPresenter presenter) {
        List<?> controllers = (List<?>) Helpers.getField(presenter, "mEventListeners");
        assertNotNull(controllers);
        mTest.runOnMainSync(() -> {
            for (Object controller : controllers) {
                if (controller instanceof VideoLoaderController) {
                    ((VideoLoaderController) controller).onEngineReleased();
                }
            }
            controllers.removeIf(item -> item instanceof VideoLoaderController || item instanceof ErrorFixerController);
        });
    }

    private boolean hasFocus(int id) {
        boolean[] result = new boolean[1];
        mTest.runOnMainSync(() -> {
            View view = mActivity.findViewById(id);
            result[0] = view != null && view.hasFocus();
        });
        return result[0];
    }

    private void press(int key) {
        mTest.sendKeyDownUpSync(key);
        sleep(180);
    }

    private void shell(String command) {
        try {
            mTest.getUiAutomation().executeShellCommand(command).close();
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void hold(int key) {
        long start = SystemClock.uptimeMillis();
        mTest.sendKeySync(new KeyEvent(start, start, KeyEvent.ACTION_DOWN, key, 0));
        sleep(900);
        mTest.sendKeySync(new KeyEvent(start, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, key, 0));
        sleep(200);
    }

    private void shot(String name) {
        save(name, mTest.getUiAutomation().takeScreenshot());
    }

    private void save(String name, Bitmap picture) {
        File folder = new File(mContext.getFilesDir(), "shots");
        folder.mkdirs();
        if (picture == null) {
            return;
        }
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".jpg"))) {
            picture.compress(Bitmap.CompressFormat.JPEG, 85, out);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void sleep(long ms) {
        SystemClock.sleep(ms);
    }
}
