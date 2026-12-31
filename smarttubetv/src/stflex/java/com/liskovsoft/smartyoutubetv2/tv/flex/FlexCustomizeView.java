package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.ContextThemeWrapper;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.ColorScheme;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Customize home: rows, menu, cards, colors and player, with a preview that follows along. Nothing is saved until it closes.
 */
@SuppressLint("ViewConstructor")
class FlexCustomizeView extends FrameLayout {
    private static final int TAB_ROWS = 0;
    private static final int TAB_MENU = 1;
    private static final int TAB_CARDS = 2;
    private static final int TAB_COLORS = 3;
    private static final int TAB_PLAYER = 4;
    private static final float[] SCALES = {0.6f, 0.7f, 0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f, 1.4f, 1.5f};
    private static final int[] THUMBS = {ClickbaitRemover.THUMB_QUALITY_DEFAULT, ClickbaitRemover.THUMB_QUALITY_START,
            ClickbaitRemover.THUMB_QUALITY_MIDDLE, ClickbaitRemover.THUMB_QUALITY_END};
    private static final int[] THUMB_NAMES = {R.string.flex_default, R.string.flex_thumb_start,
            R.string.flex_thumb_middle, R.string.flex_thumb_end};
    private static final int[] PREVIEWS = {MainUIData.CARD_PREVIEW_DISABLED, MainUIData.CARD_PREVIEW_MUTED, MainUIData.CARD_PREVIEW_FULL};
    private static final int[] PREVIEW_NAMES = {R.string.flex_off, R.string.flex_preview_muted, R.string.flex_preview_sound};
    private static final String[] FONTS = {FlexPrefs.FONT_SORA, FlexPrefs.FONT_FIGTREE, FlexPrefs.FONT_NUNITO, FlexPrefs.FONT_SYSTEM};
    private static final int[] FONT_NAMES = {R.string.flex_font_sora, R.string.flex_font_figtree,
            R.string.flex_font_nunito, R.string.flex_font_system};
    private static final int[] VIDEOS = {FlexPrefs.VIDEO_OFF, FlexPrefs.VIDEO_MUTED, FlexPrefs.VIDEO_SOUND};
    private static final int[] VIDEO_NAMES = {R.string.flex_off, R.string.flex_preview_muted, R.string.flex_preview_sound};
    private static final int[] SECONDS = {15, 30, 60, 0};
    private static final int[] DAYS = {3, 7, 14, 30, 0};
    private static final int[] DAY_MODES = {FlexDay.SUN, FlexDay.TIMES, FlexDay.LIGHT, FlexDay.DARK};
    private static final int[] DAY_NAMES = {R.string.flex_day_sun, R.string.flex_day_times, R.string.flex_day_light, R.string.flex_day_dark};
    private static final int[] SAVER_AFTER_MS = {30_000, 60_000, 120_000, 300_000, 600_000, 900_000};
    private static final Object SAVER = new Object(); // lines that show the screensaver next to them
    private final FlexColors mColors;
    private final FlexPrefs mPrefs;
    private final MainUIData mData;
    private final TextView[] mTabs = new TextView[5];
    private VerticalGridView mList;
    private final ListAdapter mAdapter = new ListAdapter();
    private TextView mHint;
    private FlexPreviewView mPreview;
    private FlexSaverView mSaverPreview;
    private String mSaverShown;
    private boolean mSwallowKey;
    private final List<Entry> mEntries = new ArrayList<>();
    private int mTab = -1;
    private Entry mMoving;
    private boolean mSwallowOkUp;

    // Choices made so far
    private final List<FlexPrefs.Row> mRows = new ArrayList<>();
    private final List<MenuItem> mMenu = new ArrayList<>();
    private final String mMenuBefore;
    private final boolean mSideBefore;
    private boolean mSide;
    private float mScale;
    private boolean mTitleLines;
    private boolean mSubtitleLines;
    private boolean mCorners;
    private boolean mScroll;
    private int mThumb;
    private int mCardPreview;
    private ColorScheme mScheme;
    private boolean mOutline;
    private String mFont;
    private int mBannerVideo;
    private int mBannerSeconds;
    private int mContinueDays;
    private boolean mCatchUpChanged;
    private boolean mPlayerLabels;
    private boolean mPlayerSleep;
    private boolean mPlayerThin;
    private boolean mTimeButton;
    private String mSaver;
    private int mSaverAfterMs;
    private int mDayMode;
    private int mDayStart;
    private int mDayEnd;
    private FlexDay.Place mPlace;
    private String mGuess; // the city that the time zone suggests
    private final String mDayBefore;

    private static class MenuItem {
        final int id;
        final Video pinned; // null for SmartTube's own sections
        final String title;
        boolean on;

        MenuItem(int id, Video pinned, String title, boolean on) {
            this.id = id;
            this.pinned = pinned;
            this.title = title;
            this.on = on;
        }
    }

    private static class Entry {
        Object source;
        final String label;
        boolean movable;
        Runnable onClick;
        Value value;

        interface Value {
            String get();
        }

        Entry(Object source, String label) {
            this.source = source;
            this.label = label;
        }
    }

    FlexCustomizeView(Context context) {
        super(context);
        mColors = FlexColors.from(context);
        mPrefs = new FlexPrefs(context);
        mData = MainUIData.instance(context);

        readRows();
        readMenu();
        mSide = mSideBefore = mPrefs.isSideMenu();
        mMenuBefore = menuKey();
        mScale = mData.getVideoGridScale();
        mTitleLines = mData.isCardMultilineTitleEnabled();
        mSubtitleLines = mData.isCardMultilineSubtitleEnabled();
        mCorners = mData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
        mScroll = mData.isCardTextAutoScrollEnabled();
        mThumb = mData.getThumbQuality();
        mCardPreview = mData.getCardPreviewType();
        mScheme = mData.getColorScheme();
        mOutline = mPrefs.isCardOutline();
        mFont = mPrefs.getFont();
        mBannerVideo = mPrefs.getBannerVideo();
        if (mCardPreview != MainUIData.CARD_PREVIEW_DISABLED) { // set in SmartTube's own settings since
            mBannerVideo = FlexPrefs.VIDEO_OFF;
        }
        mBannerSeconds = mPrefs.getBannerSeconds();
        mContinueDays = mPrefs.getContinueDays();
        mPlayerLabels = mPrefs.isPlayerLabels();
        mPlayerSleep = mPrefs.isPlayerSleepButton();
        mPlayerThin = mPrefs.isPlayerBarThin();
        mTimeButton = mPrefs.isTimeButton();
        mSaver = mPrefs.getSaver();
        mSaverAfterMs = GeneralData.instance(context).getScreensaverTimeoutMs();
        mDayMode = mPrefs.getDayMode();
        mDayStart = mPrefs.getDayStart();
        mDayEnd = mPrefs.getDayEnd();
        mPlace = mPrefs.getPlace();
        mDayBefore = dayKey();

        setBackgroundColor(mColors.background);
        setClickable(true); // touches don't fall through

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView title = FlexUi.text(context, 24, true, mColors.text);
        title.setText(R.string.flex_customize);
        left.addView(title);

        LinearLayout tabs = new LinearLayout(context);
        int[] names = {R.string.flex_tab_rows, R.string.flex_tab_menu, R.string.flex_tab_cards,
                R.string.flex_tab_colors, R.string.flex_tab_player};
        for (int i = 0; i < names.length; i++) {
            int tab = i;
            TextView view = FlexUi.button(context, mColors, 13);
            view.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, dp(20)),
                    FlexUi.shape(mColors.text, dp(20)), FlexUi.shape(0, dp(20))));
            view.setPadding(dp(11), 0, dp(11), 0);
            view.setText(names[i]);
            view.setOnFocusChangeListener((v, focused) -> {
                if (focused) {
                    showTab(tab);
                }
            });
            view.setOnClickListener(v -> mList.requestFocus());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
            params.rightMargin = dp(2);
            tabs.addView(view, params);
            mTabs[i] = view;
        }
        LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tabsParams.topMargin = dp(16);
        left.addView(tabs, tabsParams);

        mList = new VerticalGridView(context);
        mList.setItemSpacing(dp(6));
        mList.setItemAnimator(null);
        mList.setAdapter(mAdapter);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        listParams.topMargin = dp(14);
        left.addView(mList, listParams);

        mHint = FlexUi.text(context, 12, false, mColors.dimText);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(10);
        left.addView(mHint, hintParams);

        LayoutParams leftParams = new LayoutParams(dp(348), LayoutParams.MATCH_PARENT);
        leftParams.setMargins(dp(48), dp(32), 0, dp(28));
        addView(left, leftParams);

        TextView label = FlexUi.text(context, 12, false, mColors.dimText);
        label.setText(R.string.flex_preview);
        LayoutParams labelParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        labelParams.setMargins(dp(436), dp(88), 0, 0);
        addView(label, labelParams);

        mPreview = new FlexPreviewView(context);
        LayoutParams previewParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(340), Gravity.TOP);
        previewParams.setMargins(dp(436), dp(110), dp(48), 0);
        addView(mPreview, previewParams);

        mSaverPreview = new FlexSaverView(context);
        mSaverPreview.setVisibility(GONE);
        int saverWidth = context.getResources().getDisplayMetrics().widthPixels - dp(436 + 48);
        LayoutParams saverParams = new LayoutParams(saverWidth, saverWidth * 9 / 16);
        saverParams.setMargins(dp(436), dp(110), 0, 0);
        addView(mSaverPreview, saverParams);

        showTab(TAB_ROWS);
    }

    void focusFirst() {
        mTabs[TAB_ROWS].requestFocus();
    }

    // region Reading

    private void readRows() {
        for (FlexPrefs.Row row : mPrefs.getRows()) {
            if (FlexRowsLoader.title(getContext(), row.key) != null) {
                mRows.add(row);
            }
        }
        for (Video item : SidebarService.instance(getContext()).getPinnedItems()) {
            if (item != null && item.sectionId == -1 && !hasRow(FlexRowsLoader.pinKey(item))) {
                mRows.add(new FlexPrefs.Row(FlexRowsLoader.pinKey(item), false));
            }
        }
        // The banner is always on top
        for (int i = 0; i < mRows.size(); i++) {
            if (FlexPrefs.ROW_BANNER.equals(mRows.get(i).key)) {
                mRows.add(0, mRows.remove(i));
                break;
            }
        }
    }

    private boolean hasRow(String key) {
        for (FlexPrefs.Row row : mRows) {
            if (row.key.equals(key)) {
                return true;
            }
        }
        return false;
    }

    private void readMenu() {
        SidebarService service = SidebarService.instance(getContext());
        Map<Integer, Integer> sections = service.getDefaultSections(); // name to id

        for (Video item : service.getPinnedItems()) {
            if (item == null) {
                continue;
            }
            if (item.sectionId == -1) {
                mMenu.add(new MenuItem(item.getId(), item, item.getTitle(), true));
            } else {
                for (Map.Entry<Integer, Integer> section : sections.entrySet()) {
                    if (section.getValue() == item.sectionId) {
                        mMenu.add(new MenuItem(item.sectionId, null, getContext().getString(section.getKey()), true));
                    }
                }
            }
        }
        for (Map.Entry<Integer, Integer> section : sections.entrySet()) {
            if (!service.isSectionPinned(section.getValue())) {
                mMenu.add(new MenuItem(section.getValue(), null, getContext().getString(section.getKey()), false));
            }
        }
    }

    private String menuKey() {
        StringBuilder result = new StringBuilder();
        for (MenuItem item : mMenu) {
            if (item.on) {
                result.append(item.id).append(',');
            }
        }
        return result.toString();
    }

    // endregion

    // region Tabs

    private void showTab(int tab) {
        if (mTab == tab) {
            return;
        }
        mTab = tab;
        for (int i = 0; i < mTabs.length; i++) {
            mTabs[i].setActivated(i == tab);
        }

        mEntries.clear();
        switch (tab) {
            case TAB_ROWS:
                for (FlexPrefs.Row row : mRows) {
                    Entry entry = toggle(row, FlexRowsLoader.title(getContext(), row.key),
                            () -> row.enabled, () -> row.enabled = !row.enabled);
                    entry.movable = !FlexPrefs.ROW_BANNER.equals(row.key);
                    if (!entry.movable) {
                        choice(getString(R.string.flex_banner_video),
                                () -> getString(VIDEO_NAMES[indexOf(VIDEOS, mBannerVideo)]), () -> {
                                    mBannerVideo = next(VIDEOS, mBannerVideo);
                                    if (mBannerVideo != FlexPrefs.VIDEO_OFF) { // one at a time
                                        mCardPreview = MainUIData.CARD_PREVIEW_DISABLED;
                                    }
                                });
                        choice(getString(R.string.flex_banner_seconds), () -> mBannerSeconds == 0 ?
                                        getString(R.string.flex_banner_whole) : getContext().getString(R.string.flex_seconds, mBannerSeconds),
                                () -> mBannerSeconds = next(SECONDS, mBannerSeconds));
                        choice(getString(R.string.flex_continue_days), () -> mContinueDays == 0 ?
                                        getString(R.string.flex_no_limit) : getContext().getString(R.string.flex_days, mContinueDays),
                                () -> mContinueDays = next(DAYS, mContinueDays));
                        choice(getString(R.string.flex_catch_up_channels), () -> "\u203A", () ->
                                FlexCatchUp.show(getContext(), () -> mCatchUpChanged = true));
                        choice(getString(R.string.flex_add_row), () -> "+", () ->
                                FlexRowPicker.show(getContext(), R.string.flex_add_row, this::addRow));
                    }
                }
                break;
            case TAB_MENU:
                choice(getString(R.string.flex_menu_place),
                        () -> getString(mSide ? R.string.flex_menu_side : R.string.flex_menu_top), () -> mSide = !mSide);
                toggle(null, getString(R.string.flex_time_button), () -> mTimeButton, () -> mTimeButton = !mTimeButton);
                for (MenuItem item : mMenu) {
                    Entry entry = toggle(item, item.title, () -> item.on, () -> {
                        if (item.id != MediaGroup.TYPE_SETTINGS) { // the way back here
                            item.on = !item.on;
                        }
                    });
                    entry.movable = true;
                }
                break;
            case TAB_CARDS:
                choice(getString(R.string.flex_card_focus),
                        () -> getString(mOutline ? R.string.flex_card_outline : R.string.flex_card_filled), () -> mOutline = !mOutline);
                choice(getString(R.string.flex_font),
                        () -> getString(FONT_NAMES[Math.max(0, Arrays.asList(FONTS).indexOf(mFont))]), () ->
                                mFont = FONTS[(Arrays.asList(FONTS).indexOf(mFont) + 1) % FONTS.length]);
                choice(getString(R.string.flex_card_size), () -> Math.round(mScale * 100) + "%", () -> mScale = nextScale());
                toggle(null, getString(R.string.flex_card_corners), () -> mCorners, () -> mCorners = !mCorners);
                toggle(null, getString(R.string.flex_card_title_lines), () -> mTitleLines, () -> mTitleLines = !mTitleLines);
                toggle(null, getString(R.string.flex_card_subtitle_lines), () -> mSubtitleLines, () -> mSubtitleLines = !mSubtitleLines);
                toggle(null, getString(R.string.flex_card_scroll), () -> mScroll, () -> mScroll = !mScroll);
                choice(getString(R.string.flex_card_thumb),
                        () -> getString(THUMB_NAMES[indexOf(THUMBS, mThumb)]), () -> mThumb = next(THUMBS, mThumb));
                choice(getString(R.string.flex_card_preview),
                        () -> getString(PREVIEW_NAMES[indexOf(PREVIEWS, mCardPreview)]), () -> {
                            mCardPreview = next(PREVIEWS, mCardPreview);
                            if (mCardPreview != MainUIData.CARD_PREVIEW_DISABLED) {
                                mBannerVideo = FlexPrefs.VIDEO_OFF;
                            }
                        });
                break;
            case TAB_COLORS:
                addDay();
                for (ColorScheme scheme : mData.getColorSchemes()) {
                    Entry entry = new Entry(scheme, getString(scheme.nameResId));
                    entry.value = () -> scheme == mScheme ? getString(R.string.flex_on) : "";
                    entry.onClick = () -> mScheme = scheme;
                    mEntries.add(entry);
                }
                break;
            case TAB_PLAYER:
                toggle(null, getString(R.string.flex_player_labels), () -> mPlayerLabels, () -> mPlayerLabels = !mPlayerLabels);
                toggle(null, getString(R.string.flex_player_sleep), () -> mPlayerSleep, () -> mPlayerSleep = !mPlayerSleep);
                choice(getString(R.string.flex_player_bar),
                        () -> getString(mPlayerThin ? R.string.flex_player_bar_thin : R.string.flex_player_bar_thick),
                        () -> mPlayerThin = !mPlayerThin);
                addSaver();
                break;
        }

        mAdapter.notifyDataSetChanged();
        mList.setSelectedPosition(0);
        updateHint();
        updatePreview(null);
    }

    private void addSaver() {
        List<String> savers = Arrays.asList(FlexSavers.ALL);
        choice(getString(R.string.flex_saver), () -> getString(FlexSavers.NAMES[Math.max(0, savers.indexOf(mSaver))]),
                () -> mSaver = savers.get((savers.indexOf(mSaver) + 1) % savers.size())).source = SAVER;
        choice(getString(R.string.flex_saver_after), this::saverAfter, () -> {
            int next = SAVER_AFTER_MS[0];
            for (int i = SAVER_AFTER_MS.length - 1; i >= 0 && SAVER_AFTER_MS[i] > mSaverAfterMs; i--) {
                next = SAVER_AFTER_MS[i];
            }
            boolean last = mSaverAfterMs >= SAVER_AFTER_MS[SAVER_AFTER_MS.length - 1];
            mSaverAfterMs = last ? GeneralData.SCREENSAVER_TIMEOUT_NEVER : next;
        }).source = SAVER;
        choice(getString(R.string.flex_saver_try), () -> "\u203A", () -> {
            FlexAmbientView screen = FlexAmbientView.find((Activity) getContext());
            if (screen != null && !FlexSavers.OFF.equals(mSaver)) {
                screen.tryOut(mSaver);
            }
        }).source = SAVER;
    }

    private String saverAfter() {
        return mSaverAfterMs == GeneralData.SCREENSAVER_TIMEOUT_NEVER ? getString(R.string.flex_never)
                : mSaverAfterMs < 60_000 ? getContext().getString(R.string.flex_seconds, mSaverAfterMs / 1_000)
                : getContext().getString(R.string.flex_minutes, mSaverAfterMs / 60_000);
    }

    /** Plays next to the lines about it */
    private void updateSaver(boolean show) {
        String wanted = show && !FlexSavers.OFF.equals(mSaver) ? mSaver : null;
        mSaverPreview.setVisibility(show ? VISIBLE : GONE);
        mPreview.setVisibility(show ? INVISIBLE : VISIBLE);
        if (wanted == null) {
            mSaverPreview.stop();
        } else if (!wanted.equals(mSaverShown)) {
            mSaverPreview.start(wanted, null);
        }
        mSaverShown = wanted;
    }

    /** Day and night, which only Flex's own colors have */
    private void addDay() {
        if (Build.VERSION.SDK_INT < 28) {
            return;
        }
        choice(getString(R.string.flex_day), () -> getString(DAY_NAMES[indexOf(DAY_MODES, mDayMode)]), () -> {
            mDayMode = next(DAY_MODES, mDayMode);
            refreshTab(0);
        });
        if (mDayMode == FlexDay.TIMES) {
            choice(getString(R.string.flex_day_start), () -> FlexDay.format(getContext(), mDayStart), () ->
                    FlexDay.pickTime(getContext(), getString(R.string.flex_day_start), mDayStart, minutes -> {
                        mDayStart = minutes;
                        refreshTab(1);
                    }));
            choice(getString(R.string.flex_day_end), () -> FlexDay.format(getContext(), mDayEnd), () ->
                    FlexDay.pickTime(getContext(), getString(R.string.flex_day_end), mDayEnd, minutes -> {
                        mDayEnd = minutes;
                        refreshTab(2);
                    }));
        } else if (mDayMode == FlexDay.SUN) {
            choice(getString(R.string.flex_day_place), this::placeName, () ->
                    FlexDay.pickPlace(getContext(), placeName(), place -> {
                        mPlace = place;
                        refreshTab(1);
                    }));
        }
    }

    private String placeName() {
        if (mPlace != null) {
            return mPlace.name;
        }
        if (mGuess == null) {
            FlexDay.Place guess = FlexDay.guessPlace(getContext());
            mGuess = guess != null ? guess.name : getString(R.string.flex_day_place_none);
        }
        return mGuess;
    }

    /** Lines come and go with the choice above them */
    private void refreshTab(int position) {
        boolean focused = mList.hasFocus();
        mTab = -1;
        showTab(TAB_COLORS);
        mList.setSelectedPosition(position);
        if (focused) {
            mList.requestFocus();
        }
    }

    private String dayKey() {
        return mDayMode + " " + mDayStart + " " + mDayEnd + " " + mPlace;
    }

    private void addRow(Video item) {
        String key = FlexOwnRows.keep(getContext(), item);
        FlexOwnRows.remove(mRows, key);
        FlexPrefs.Row row = new FlexPrefs.Row(key, true);
        mRows.add(FlexOwnRows.indexForNew(mRows), row);
        mTab = -1;
        showTab(TAB_ROWS);
        for (int i = 0; i < mEntries.size(); i++) {
            if (mEntries.get(i).source == row) { // ready to be moved
                mList.setSelectedPosition(i);
            }
        }
        mList.requestFocus();
    }

    private interface Check {
        boolean get();
    }

    private Entry toggle(Object source, String label, Check check, Runnable onClick) {
        Entry entry = new Entry(source, label);
        entry.value = () -> getString(check.get() ? R.string.flex_on : R.string.flex_off);
        entry.onClick = onClick;
        mEntries.add(entry);
        return entry;
    }

    private Entry choice(String label, Entry.Value value, Runnable onClick) {
        Entry entry = new Entry(null, label);
        entry.value = value;
        entry.onClick = onClick;
        mEntries.add(entry);
        return entry;
    }

    private String getString(int resId) {
        return getContext().getString(resId);
    }

    private float nextScale() {
        for (float scale : SCALES) {
            if (scale > mScale + 0.01f) {
                return scale;
            }
        }
        return SCALES[0];
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return 0;
    }

    private static int next(int[] values, int value) {
        return values[(indexOf(values, value) + 1) % values.length];
    }

    private void updateHint() {
        updateHint(null);
    }

    private void updateHint(Entry focused) {
        boolean own = focused != null && focused.source instanceof FlexPrefs.Row
                && ((FlexPrefs.Row) focused.source).key.startsWith(FlexPrefs.ROW_OWN_PREFIX);
        if (mTab == TAB_COLORS && Build.VERSION.SDK_INT >= 28 && (focused == null || focused.source == null)) {
            mHint.setText(dayHint());
            return;
        }
        mHint.setText(mMoving != null ? R.string.flex_hint_moving : own ? R.string.flex_hint_own :
                (mTab == TAB_ROWS || mTab == TAB_MENU) && (focused == null || focused.source != null) ? R.string.flex_hint_move :
                mTab == TAB_PLAYER ? R.string.flex_hint_player : R.string.flex_hint_change);
    }

    private String dayHint() {
        if (mDayMode != FlexDay.SUN && mDayMode != FlexDay.TIMES) {
            return getString(R.string.flex_hint_day);
        }
        FlexDay.Place place = mPlace != null ? mPlace : FlexDay.guessPlace(getContext());
        Date[] times = mDayMode == FlexDay.SUN && place != null ? FlexDay.sunTimes(place, System.currentTimeMillis()) : null;
        java.text.DateFormat format = DateFormat.getTimeFormat(getContext());
        return mDayMode == FlexDay.TIMES || times == null ? getString(R.string.flex_hint_day)
                : getContext().getString(R.string.flex_hint_sun, format.format(times[0]), format.format(times[1]));
    }

    private void updatePreview(Entry focused) {
        FlexPreviewView.State state = new FlexPreviewView.State();
        ColorScheme scheme = mScheme;
        if (mTab == TAB_COLORS && focused != null && focused.source != null) {
            scheme = (ColorScheme) focused.source; // try it on while it's in focus
        }
        boolean light = FlexDay.isLight(getContext(), mDayMode, mDayStart, mDayEnd, mPlace, System.currentTimeMillis());
        FlexColors colors = FlexColors.from(new ContextThemeWrapper(FlexDay.context(getContext(), light),
                scheme.browseThemeResId > 0 ? scheme.browseThemeResId : R.style.App_Theme_Leanback_Browse));
        state.background = colors.background;
        state.accent = colors.accent;
        state.text = colors.text;
        state.dimText = colors.dimText;
        state.side = colors.side;
        state.sideMenu = mSide;
        state.rounded = mCorners;
        state.twoLines = mSubtitleLines;
        state.cardScale = mScale;
        state.outline = mOutline;
        state.player = mTab == TAB_PLAYER;
        state.playerLabels = mPlayerLabels;
        state.playerSleep = mPlayerSleep;
        state.playerThin = mPlayerThin;
        state.typeface = FlexColors.font(getContext(), mFont, true);
        state.marked = focused != null && focused.source != null ? focused.label : null;

        int marked = -1;
        for (FlexPrefs.Row row : mRows) {
            if (FlexPrefs.ROW_BANNER.equals(row.key)) {
                state.banner = row.enabled;
            } else if (row.enabled) {
                if (focused != null && focused.source == row) {
                    marked = state.rows.size();
                }
                state.rows.add(FlexRowsLoader.title(getContext(), row.key));
            }
        }
        for (int i = 1; i < marked; i++) { // scroll down to the row in focus
            state.rows.remove(0);
        }
        for (MenuItem item : mMenu) {
            if (item.on) {
                state.menu.add(item.title);
            }
        }
        if (mTab == TAB_COLORS && !state.rows.isEmpty()) {
            state.marked = state.rows.get(0); // shows the accent color
        }
        mPreview.show(state);
        updateSaver(focused != null && focused.source == SAVER);
    }

    // endregion

    // region Moving

    private void startMove(Entry entry) {
        mMoving = entry;
        updateHint();
        mAdapter.refresh(entry);
    }

    private void endMove() {
        Entry entry = mMoving;
        mMoving = null;
        updateHint();
        mAdapter.refresh(entry);
    }

    private void move(int shift) {
        int from = mEntries.indexOf(mMoving);
        int to = from + shift;
        if (to < 0 || to >= mEntries.size() || !mEntries.get(to).movable) {
            return;
        }
        Collections.swap(mEntries, from, to);
        if (mTab == TAB_ROWS) {
            swap(mRows, mEntries.get(from).source, mMoving.source);
        } else {
            swap(mMenu, mEntries.get(from).source, mMoving.source);
        }
        mAdapter.notifyItemMoved(from, to);
        mList.setSelectedPosition(to);
        updatePreview(mMoving);
    }

    private static <T> void swap(List<T> list, Object first, Object second) {
        int a = -1;
        int b = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == first) {
                a = i;
            } else if (list.get(i) == second) {
                b = i;
            }
        }
        if (a != -1 && b != -1) {
            Collections.swap(list, a, b);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean ok = code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;

        // Whatever ends the screensaver being tried out shouldn't do anything else
        FlexAmbientView screen = FlexAmbientView.find((Activity) getContext());
        if (screen != null && screen.isTryingOut() && down) {
            mSwallowKey = true;
            screen.setVisibility(GONE);
            return true;
        }
        if (mSwallowKey) {
            mSwallowKey = down;
            return true;
        }

        if (mMoving != null && code != KeyEvent.KEYCODE_BACK) {
            if (ok && !down) { // the hold that started this has ended
                return super.dispatchKeyEvent(event);
            }
            if (ok && event.getRepeatCount() == 0) {
                endMove();
                mSwallowOkUp = true;
            } else if (down && code == KeyEvent.KEYCODE_DPAD_UP) {
                move(-1);
            } else if (down && code == KeyEvent.KEYCODE_DPAD_DOWN) {
                move(1);
            }
            return true;
        }
        if (mSwallowOkUp && ok) {
            mSwallowOkUp = down;
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    /**
     * @return false if there's nothing left to back out of
     */
    boolean onBack() {
        if (mMoving != null) {
            endMove();
            return true;
        }
        return false;
    }

    View searchFocus(View focused, int direction) {
        if (mList.hasFocus()) {
            // Left and right change tabs from anywhere in the list
            int tab = direction == FOCUS_LEFT ? mTab - 1 : direction == FOCUS_RIGHT ? mTab + 1 : mTab;
            return direction == FOCUS_DOWN || tab < 0 || tab >= mTabs.length ? null : mTabs[tab];
        }
        if (direction == FOCUS_DOWN) {
            return mList;
        }
        return FocusFinder.getInstance().findNextFocus(this, focused, direction);
    }

    // endregion

    // region Saving

    boolean isMenuPlaceChanged() {
        return mSide != mSideBefore;
    }

    boolean isMenuChanged() {
        return !mMenuBefore.equals(menuKey());
    }

    boolean needsRecreate() {
        return mOutline != mPrefs.isCardOutline() || !mFont.equals(mPrefs.getFont())
                || mBannerVideo != mPrefs.getBannerVideo() || mBannerSeconds != mPrefs.getBannerSeconds()
                || mContinueDays != mPrefs.getContinueDays() || mCatchUpChanged
                || !mDayBefore.equals(dayKey()) || isDataChanged();
    }

    private boolean isDataChanged() {
        return !Helpers.floatEquals(mScale, mData.getVideoGridScale())
                || mTitleLines != mData.isCardMultilineTitleEnabled()
                || mSubtitleLines != mData.isCardMultilineSubtitleEnabled()
                || mCorners != mData.isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS)
                || mScroll != mData.isCardTextAutoScrollEnabled()
                || mThumb != mData.getThumbQuality()
                || mCardPreview != mData.getCardPreviewType()
                || mScheme != mData.getColorScheme();
    }

    void save() {
        mPrefs.setRows(mRows);
        FlexOwnRows.tidy(getContext(), mRows);
        mPrefs.setSideMenu(mSide);
        mPrefs.setCardOutline(mOutline);
        mPrefs.setFont(mFont);
        mPrefs.setBannerVideo(mBannerVideo);
        mPrefs.setBannerSeconds(mBannerSeconds);
        mPrefs.setContinueDays(mContinueDays);
        mPrefs.setPlayerLabels(mPlayerLabels);
        mPrefs.setPlayerSleepButton(mPlayerSleep);
        mPrefs.setPlayerBarThin(mPlayerThin);
        mPrefs.setTimeButton(mTimeButton);
        mPrefs.setSaver(mSaver);
        if (mSaverAfterMs != GeneralData.instance(getContext()).getScreensaverTimeoutMs()) {
            GeneralData.instance(getContext()).setScreensaverTimeoutMs(mSaverAfterMs);
        }
        if (!mDayBefore.equals(dayKey())) {
            mPrefs.setDay(mDayMode, mDayStart, mDayEnd, mPlace);
        }
        if (isMenuChanged()) {
            saveMenu();
        }
        if (isDataChanged()) {
            mData.setVideoGridScale(mScale);
            mData.setCardMultilineTitleEnabled(mTitleLines);
            mData.setCardMultilineSubtitleEnabled(mSubtitleLines);
            if (mCorners) {
                mData.setUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
            } else {
                mData.setUiTweakDisabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
            }
            mData.setCardTextAutoScrollEnabled(mScroll);
            mData.setThumbQuality(mThumb);
            mData.setCardPreviewType(mCardPreview);
            mData.setColorScheme(mScheme);
            mData.persistNow();
            forgetCardSizes();
        }
    }

    private void saveMenu() {
        SidebarService service = SidebarService.instance(getContext());
        for (MenuItem item : mMenu) {
            if (item.pinned == null) {
                service.enableSection(item.id, item.on);
            } else if (item.on) {
                service.addPinnedItem(item.pinned);
            } else {
                service.removePinnedItem(item.pinned);
            }
        }

        int position = 0;
        for (MenuItem item : mMenu) {
            if (item.on) {
                int current = service.getSectionIndex(item.id);
                for (; current > position; current--) {
                    service.moveSectionUp(item.id);
                }
                position++;
            }
        }
    }

    /**
     * SmartTube works out card sizes once and keeps them until the app is restarted.
     */
    private static void forgetCardSizes() {
        for (String name : new String[]{"sCardDimensPx", "sMaxColsNum"}) {
            try {
                Field field = GridFragmentHelper.class.getDeclaredField(name);
                field.setAccessible(true);
                ((Map<?, ?>) field.get(null)).clear();
            } catch (ReflectiveOperationException | RuntimeException e) {
                // The new size will show after a restart
            }
        }
    }

    // endregion

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }

    private class ListAdapter extends RecyclerView.Adapter<Holder> {
        void refresh(Entry entry) {
            int index = mEntries.indexOf(entry);
            if (index != -1) {
                notifyItemChanged(index, this); // a payload keeps the view, and its focus
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(new LinearLayout(parent.getContext()));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(mEntries.get(position));
        }

        @Override
        public int getItemCount() {
            return mEntries.size();
        }
    }

    private class Holder extends RecyclerView.ViewHolder {
        private final Grip mGrip;
        private final TextView mLabel;
        private final TextView mValue;
        private Entry mEntry;

        Holder(LinearLayout view) {
            super(view);
            Context context = view.getContext();
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setPadding(dp(14), 0, dp(14), 0);
            view.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, dp(9)),
                    FlexUi.shape(mColors.panel, dp(9)), FlexUi.shape(mColors.panel, dp(9))));
            view.setFocusable(true);
            view.setFocusableInTouchMode(true);
            view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

            mGrip = new Grip(context);
            LinearLayout.LayoutParams gripParams = new LinearLayout.LayoutParams(dp(10), dp(15));
            gripParams.rightMargin = dp(12);
            view.addView(mGrip, gripParams);
            mLabel = FlexUi.text(context, 14, true, mColors.text);
            mLabel.setSingleLine(true);
            mLabel.setEllipsize(TextUtils.TruncateAt.END);
            view.addView(mLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            mValue = FlexUi.text(context, 12, false, mColors.text);
            LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            valueParams.leftMargin = dp(8);
            view.addView(mValue, valueParams);

            view.setOnFocusChangeListener((v, focused) -> {
                paint();
                if (focused && mEntry != null) {
                    updateHint(mEntry);
                    updatePreview(mEntry);
                }
            });
            view.setOnClickListener(v -> {
                mEntry.onClick.run();
                for (Entry entry : mEntries) { // picking a color turns the others off
                    mAdapter.refresh(entry);
                }
                updatePreview(mEntry);
            });
            view.setOnLongClickListener(v -> {
                if (mEntry.movable && mMoving == null) {
                    startMove(mEntry);
                    return true;
                }
                return false;
            });
        }

        void bind(Entry entry) {
            mEntry = entry;
            mLabel.setText(entry.label);
            mValue.setText(entry == mMoving ? getString(R.string.flex_moving) : entry.value.get());
            mGrip.setVisibility(entry.movable ? VISIBLE : GONE);
            paint();
        }

        private void paint() {
            boolean off = mEntry != null && getString(R.string.flex_off).contentEquals(mValue.getText());
            int color = itemView.isFocused() ? mColors.onAccent : off ? mColors.offText : mColors.text;
            mLabel.setTextColor(color);
            mValue.setTextColor(color);
            mGrip.setColor(color);
        }
    }

    /** The six dots that mark something you can move */
    private static class Grip extends View {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Grip(Context context) {
            super(context);
        }

        void setColor(int color) {
            mPaint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float radius = getWidth() * 0.15f;
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 3; y++) {
                    canvas.drawCircle(radius + x * (getWidth() - 2 * radius),
                            radius + y * (getHeight() / 2f - radius), radius, mPaint);
                }
            }
        }
    }
}
