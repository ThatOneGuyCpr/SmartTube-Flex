package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.liskovsoft.googlecommon.common.helpers.ServiceHelper;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Got 30 minutes? The time and where to look on the left, what to watch on the right.
 */
@SuppressLint("ViewConstructor")
class FlexTimeView extends FrameLayout {
    private static final int MIXES_MAX = 20;
    private final FlexColors mColors;
    private final FlexPrefs mPrefs;
    private final FlexTime mLoader;
    private final float mSpeed;
    private final TextView mTitle;
    private final List<TextView> mTimes = new ArrayList<>();
    private final LinearLayout mSources;
    private final TextView mTotal;
    private final TextView mEnd;
    private final TextView mPlay;
    private final TextView mAnother;
    private final LinearLayout mList;
    private final ScrollView mListScroll;
    private final TextView mHint;
    private int mMinutes;
    private final List<Source> mAll = new ArrayList<>();
    private final Map<String, List<Video>> mLoaded = new HashMap<>();
    private final Set<String> mLoading = new HashSet<>();
    /** Swapped for another one */
    private final Set<String> mOut = new HashSet<>();
    private List<Video> mLineup = Collections.emptyList();
    private boolean mClosed;
    private boolean mPlaying;

    private static class Source {
        final String key;
        final String title;
        final Video item; // null for the ones that are always there
        boolean on;
        TextView view;

        Source(String key, String title, Video item, boolean on) {
            this.key = key;
            this.title = title;
            this.item = item;
            this.on = on;
        }
    }

    FlexTimeView(Context context) {
        super(context);
        mColors = FlexColors.from(context);
        mPrefs = new FlexPrefs(context);
        mLoader = new FlexTime(context);
        mSpeed = FlexTime.getSpeed(context);
        mMinutes = mPrefs.getTimeMinutes();
        setBackgroundColor(mColors.background);
        setClickable(true); // touches don't fall through

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        mTitle = FlexUi.text(context, 28, true, mColors.text);
        left.addView(mTitle);

        LinearLayout times = new LinearLayout(context);
        for (int minutes : FlexTime.MINUTES) {
            TextView view = FlexUi.button(context, mColors, 14);
            view.setPadding(0, 0, 0, 0);
            view.setText(minutes == 60 ? context.getString(R.string.flex_time_hours, 1) : String.valueOf(minutes));
            view.setContentDescription(FlexTime.format(context, minutes * 60_000L));
            view.setOnClickListener(v -> setMinutes(minutes));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1);
            params.rightMargin = dp(6);
            times.addView(view, params);
            mTimes.add(view);
        }
        left.addView(times, below(18));

        TextView from = FlexUi.text(context, 13, false, mColors.dimText);
        from.setText(R.string.flex_time_from);
        left.addView(from, below(22));
        mSources = new LinearLayout(context);
        mSources.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sourcesParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        sourcesParams.topMargin = dp(6);
        left.addView(scroll(mSources), sourcesParams);
        LayoutParams leftParams = new LayoutParams(dp(340), LayoutParams.MATCH_PARENT);
        leftParams.setMargins(dp(48), dp(36), 0, dp(20));
        addView(left, leftParams);

        LinearLayout right = new LinearLayout(context);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout sums = new LinearLayout(context);
        sums.setOrientation(LinearLayout.VERTICAL);
        mTotal = FlexUi.text(context, 24, true, mColors.text);
        mTotal.setSingleLine(true);
        sums.addView(mTotal);
        mEnd = FlexUi.text(context, 13, false, mColors.dimText);
        mEnd.setSingleLine(true);
        mEnd.setEllipsize(TextUtils.TruncateAt.END);
        sums.addView(mEnd, below(5));
        top.addView(sums, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        mPlay = FlexUi.button(context, mColors, 15);
        mPlay.setText(R.string.flex_play);
        mPlay.setOnClickListener(v -> play());
        top.addView(mPlay, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)));
        mAnother = FlexUi.button(context, mColors, 15);
        mAnother.setText(R.string.flex_time_another);
        mAnother.setOnClickListener(v -> another());
        LinearLayout.LayoutParams anotherParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        anotherParams.leftMargin = dp(10);
        top.addView(mAnother, anotherParams);
        right.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        mList = new LinearLayout(context);
        mList.setOrientation(LinearLayout.VERTICAL);
        mListScroll = scroll(mList);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1);
        listParams.topMargin = dp(16);
        right.addView(mListScroll, listParams);
        mHint = FlexUi.text(context, 12, false, mColors.dimText);
        mHint.setText(R.string.flex_time_hint);
        right.addView(mHint, below(10));
        LayoutParams rightParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        rightParams.setMargins(dp(428), dp(30), dp(48), dp(22));
        addView(right, rightParams);

        readSources();
        showMinutes();
        showSources();
        load();
    }

    void focusFirst() {
        mPlay.requestFocus();
    }

    void close() {
        mClosed = true;
        mLoader.dispose();
    }

    boolean isPlaying() {
        return mPlaying;
    }

    List<Video> getLineup() {
        return mLineup;
    }

    // region Time and places

    private void setMinutes(int minutes) {
        if (mMinutes != minutes) {
            mMinutes = minutes;
            mPrefs.setTimeMinutes(minutes);
            mOut.clear();
            showMinutes();
            update();
        }
    }

    private void showMinutes() {
        for (int i = 0; i < mTimes.size(); i++) {
            mTimes.get(i).setActivated(FlexTime.MINUTES[i] == mMinutes);
        }
        mTitle.setText(mMinutes == 60 ? getContext().getString(R.string.flex_time_title_hour)
                : getContext().getString(R.string.flex_time_title, mMinutes));
    }

    private void readSources() {
        List<String> on = mPrefs.getTimeSources();
        for (String key : FlexTime.SOURCES) {
            mAll.add(new Source(key, FlexTime.title(getContext(), key), null, on.contains(key)));
        }
        for (Video item : mPrefs.getTimeItems()) {
            String key = FlexOwnRows.key(item);
            mAll.add(new Source(key, item.getTitle(), item, on.contains(key)));
        }
    }

    private void showSources() {
        mSources.removeAllViews();
        for (Source source : mAll) {
            source.view = addLine(source.title);
            source.view.setOnClickListener(v -> toggle(source));
            showSource(source);
        }
        TextView add = addLine(getContext().getString(R.string.flex_time_add));
        setIcon(add, R.drawable.flex_ic_plus, true);
        add.setOnClickListener(v -> FlexRowPicker.show(getContext(), R.string.flex_time_add, this::add));
    }

    private TextView addLine(String title) {
        TextView view = FlexUi.text(getContext(), 14, true, mColors.text);
        view.setText(title);
        view.setTextColor(FlexUi.colors(mColors.onAccent, mColors.text, mColors.offText));
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(12), 0, dp(12), 0);
        view.setCompoundDrawablePadding(dp(12));
        float radius = dp(12);
        view.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, radius), FlexUi.shape(mColors.panel, radius), FlexUi.shape(0, radius)));
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        params.bottomMargin = dp(4);
        params.rightMargin = dp(6);
        mSources.addView(view, params);
        return view;
    }

    private void showSource(Source source) {
        source.view.setActivated(source.on);
        setIcon(source.view, R.drawable.flex_ic_check, source.on);
    }

    private void setIcon(TextView view, int iconResId, boolean show) {
        ImageView loader = new ImageView(getContext()); // knows how to read these on old versions of Android
        loader.setImageResource(iconResId);
        Drawable icon = loader.getDrawable().mutate();
        icon.setBounds(0, 0, dp(18), dp(18));
        view.setCompoundDrawables(icon, null, null, null);
        Runnable paint = () -> {
            icon.setColorFilter(view.isFocused() ? mColors.onAccent : mColors.text, PorterDuff.Mode.SRC_IN);
            icon.setAlpha(show ? 255 : 0); // keeps its room
        };
        paint.run();
        view.setOnFocusChangeListener((v, focused) -> paint.run());
    }

    private void toggle(Source source) {
        source.on = !source.on;
        showSource(source);
        saveSources();
        mOut.clear();
        load();
    }

    private void add(Video picked) {
        if (mClosed) {
            return;
        }
        Video item = FlexOwnRows.clean(picked);
        String key = FlexOwnRows.key(item);
        Source source = null;
        for (Source other : mAll) {
            if (other.key.equals(key)) {
                source = other;
            }
        }
        if (source == null) {
            source = new Source(key, item.getTitle(), item, false);
            mAll.add(source);
        }
        source.on = true;
        saveSources();
        showSources();
        source.view.requestFocus();
        mOut.clear();
        load();
    }

    /** Playlists that were turned off are gone the next time */
    private void saveSources() {
        List<String> on = new ArrayList<>();
        List<Video> items = new ArrayList<>();
        for (Source source : mAll) {
            if (source.on) {
                on.add(source.key);
                if (source.item != null) {
                    items.add(source.item);
                }
            }
        }
        mPrefs.setTimeSources(on);
        mPrefs.setTimeItems(items);
    }

    // endregion

    // region Lineup

    private void load() {
        for (Source source : mAll) {
            if (source.on && !mLoaded.containsKey(source.key) && mLoading.add(source.key)) {
                mLoader.load(source.key, source.item, videos -> {
                    mLoading.remove(source.key);
                    if (!mClosed) {
                        mLoaded.put(source.key, videos);
                        update();
                    }
                });
            }
        }
        update();
    }

    private boolean isLoading() {
        for (Source source : mAll) {
            if (source.on && mLoading.contains(source.key)) {
                return true;
            }
        }
        return false;
    }

    private List<Video> getCandidates() {
        List<List<Video>> lists = new ArrayList<>();
        for (Source source : mAll) {
            if (source.on && mLoaded.containsKey(source.key)) {
                lists.add(mLoaded.get(source.key));
            }
        }
        return FlexTime.mix(lists);
    }

    private void update() {
        mLineup = isLoading() ? Collections.emptyList() : FlexTime.choose(getCandidates(), mMinutes, mSpeed);
        showLineup(-1);
    }

    private void another() {
        Set<String> before = ids(mLineup);
        mOut.clear();
        List<Video> videos = getCandidates();
        for (int i = 0; i < MIXES_MAX; i++) {
            Collections.shuffle(videos);
            List<Video> next = FlexTime.choose(videos, mMinutes, mSpeed);
            if (!ids(next).equals(before)) {
                mLineup = next;
                showLineup(-1);
                return;
            }
        }
        MessageHelpers.showMessage(getContext(), R.string.flex_time_only_one);
    }

    private void swap(int position) {
        Video video = mLineup.get(position);
        List<Video> others = new ArrayList<>(mLineup);
        others.remove(position);
        Set<String> taken = ids(others);
        mOut.add(video.videoId);
        List<Video> videos = new ArrayList<>();
        for (Video candidate : getCandidates()) {
            if (!taken.contains(candidate.videoId) && !mOut.contains(candidate.videoId)) {
                videos.add(candidate);
            }
        }
        List<Video> found = FlexTime.choose(videos, mMinutes, FlexTime.totalMs(others), FlexTime.VIDEOS_MAX - others.size(), mSpeed);
        if (found == null) {
            mOut.remove(video.videoId);
            MessageHelpers.showMessage(getContext(), R.string.flex_time_no_other);
            return;
        }
        others.addAll(position, found);
        mLineup = others;
        showLineup(position);
    }

    private static Set<String> ids(List<Video> videos) {
        Set<String> result = new HashSet<>();
        for (Video video : videos) {
            result.add(video.videoId);
        }
        return result;
    }

    private void play() {
        if (!mLineup.isEmpty()) {
            mPlaying = true;
            FlexTime.play(getContext(), mLineup);
        }
    }

    /** @param focus the line that should have the focus, or -1 to leave it where it is */
    private void showLineup(int focus) {
        boolean loading = isLoading();
        boolean any = !mLineup.isEmpty();
        long total = (long) (FlexTime.totalMs(mLineup) / mSpeed);
        if (mList.hasFocus() && focus == -1) {
            mPlay.requestFocus();
        }
        mList.removeAllViews();
        for (int i = 0; i < mLineup.size(); i++) {
            addVideo(mLineup.get(i), i);
        }
        if (focus >= 0) {
            View line = mList.getChildAt(Math.min(focus, mList.getChildCount() - 1));
            line.requestFocus();
        } else {
            mListScroll.scrollTo(0, 0);
        }
        mTotal.setText(any ? FlexTime.format(getContext(), total) : getContext().getString(loading ? R.string.flex_time_loading : R.string.flex_time_none));
        String end = DateFormat.getTimeFormat(getContext()).format(new Date(System.currentTimeMillis() + total));
        mEnd.setText(mSpeed != 1 ? getContext().getString(R.string.flex_time_end_speed, end, String.valueOf(mSpeed))
                : getContext().getString(R.string.flex_time_end, end));
        mEnd.setVisibility(any ? VISIBLE : GONE);
        mHint.setVisibility(any ? VISIBLE : INVISIBLE);
        mPlay.setAlpha(any ? 1 : 0.4f);
        mAnother.setAlpha(any ? 1 : 0.4f);
        if (!any && !loading) {
            TextView text = FlexUi.text(getContext(), 15, false, mColors.dimText);
            text.setText(needsSignIn() ? R.string.flex_time_sign_in : R.string.flex_time_none_text);
            text.setLineSpacing(0, 1.3f);
            mList.addView(text, new LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    private boolean needsSignIn() {
        for (Source source : mAll) {
            if (source.on && !FlexTime.WATCH_LATER.equals(source.key) && !FlexPrefs.ROW_SUBSCRIPTIONS.equals(source.key)) {
                return false;
            }
        }
        return FlexTime.sTestVideos == null && !YouTubeServiceManager.instance().getSignInService().isSigned();
    }

    private void addVideo(Video video, int position) {
        Context context = getContext();
        LinearLayout line = new LinearLayout(context);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(6), dp(6), dp(16), dp(6));
        float radius = dp(14);
        line.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, radius), FlexUi.shape(mColors.panel, radius), FlexUi.shape(mColors.panel, radius)));
        line.setFocusable(true);
        line.setFocusableInTouchMode(true);
        line.setOnClickListener(v -> swap(mList.indexOfChild(v)));

        ImageView picture = new ImageView(context);
        picture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(picture, new LinearLayout.LayoutParams(dp(92), dp(52)));
        if (!(context instanceof Activity) || Utils.checkActivity((Activity) context)) {
            Glide.with(context).load(video.getCardImageUrl()).transform(new CenterCrop(), new RoundedCorners(dp(9))).into(picture);
        }

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = lineText(14, true, mColors.text);
        title.setText(video.getTitle());
        texts.addView(title);
        TextView details = lineText(12, false, mColors.dimText);
        details.setText(getDetails(video));
        texts.addView(details, below(5));
        LinearLayout.LayoutParams textsParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        textsParams.leftMargin = dp(14);
        textsParams.rightMargin = dp(12);
        line.addView(texts, textsParams);

        TextView length = lineText(13, true, mColors.text);
        long left = FlexTime.leftMs(video);
        String time = ServiceHelper.millisToTimeText(left);
        length.setText(left < FlexTime.lengthMs(video) ? context.getString(R.string.flex_time_left, time) : time);
        line.addView(length);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = position > 0 ? dp(6) : 0;
        mList.addView(line, params);
    }

    /** The channel, and if there's more than one place it could be from, which one */
    private String getDetails(Video video) {
        String place = null;
        int on = 0;
        for (Source source : mAll) {
            if (source.on) {
                on++;
                List<Video> videos = mLoaded.get(source.key);
                for (int i = 0; videos != null && i < videos.size(); i++) {
                    if (videos.get(i) == video) { // others may have the same one
                        place = source.title;
                    }
                }
            }
        }
        String author = video.getAuthor();
        if (on < 2 || place == null) {
            return author;
        }
        return author != null ? author + " \u2022 " + place : place;
    }

    private TextView lineText(int size, boolean bold, int color) {
        TextView view = FlexUi.text(getContext(), size, bold, color);
        view.setTextColor(FlexUi.colors(mColors.onAccent, color, color));
        view.setDuplicateParentStateEnabled(true);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    // endregion

    View searchFocus(View focused, int direction) {
        View next = FocusFinder.getInstance().findNextFocus((ViewGroup) this, focused, direction);
        return next != null ? next : focused;
    }

    private ScrollView scroll(View content) {
        ScrollView result = new ScrollView(getContext());
        result.setFocusable(false); // only what's in it
        result.setVerticalScrollBarEnabled(false);
        result.setVerticalFadingEdgeEnabled(true);
        result.setFadingEdgeLength(dp(24));
        result.addView(content);
        return result;
    }

    private LinearLayout.LayoutParams below(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        result.topMargin = dp(topDp);
        return result;
    }

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }
}
