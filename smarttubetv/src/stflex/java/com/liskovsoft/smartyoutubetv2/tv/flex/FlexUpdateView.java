package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.List;

/**
 * A page about an update: what's new, and then what happens while it's installed.
 */
@SuppressLint("ViewConstructor")
class FlexUpdateView extends FrameLayout {
    private static final int RED = 0xFFA30F1F;
    private static final int RED_MARK = 0xFFC9172A;
    private static final int RED_DARK = 0xFF7D0A17;
    private final FlexColors mColors;
    private final FlexUpdate mUpdate;
    private final Runnable mOnClose;
    private View mFirst;
    private ScrollView mNews;

    FlexUpdateView(Context context, FlexUpdate update, Runnable onClose) {
        super(context);
        mColors = FlexColors.from(context);
        mUpdate = update;
        mOnClose = onClose;
        setBackgroundColor(mColors.background);
        setClickable(true); // touches don't fall through
        showNews();
    }

    void focusFirst() {
        mFirst.requestFocus();
    }

    // region What's new

    private void showNews() {
        removeAllViews();
        Context context = getContext();
        LinearLayout page = new LinearLayout(context);
        addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        FrameLayout left = new Cover(context);
        TextView label = FlexUi.text(context, 17, true, 0xFFFFFFFF);
        label.setText(R.string.flex_update_ready);
        LayoutParams labelParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        labelParams.setMargins(dp(48), dp(44), 0, 0);
        left.addView(label, labelParams);

        LinearLayout info = new LinearLayout(context);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView version = FlexUi.text(context, 48, true, 0xFFFFFFFF);
        version.setText(mUpdate.version.replace("-", "\n"));
        version.setLineSpacing(0, 0.95f);
        info.addView(version);
        TextView have = FlexUi.text(context, 14, false, 0xFFFFFFFF);
        have.setText(context.getString(R.string.flex_update_have, AppInfoHelpers.getAppVersionName(context)));
        have.setLineSpacing(0, 1.3f);
        info.addView(have, below(10));
        LinearLayout buttons = new LinearLayout(context);
        mFirst = coverButton(R.string.flex_update_install, this::install);
        buttons.addView(mFirst, beside(0));
        buttons.addView(coverButton(R.string.flex_update_later, this::later), beside(10));
        info.addView(buttons, below(22));
        LayoutParams infoParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        infoParams.setMargins(dp(48), 0, dp(40), dp(42));
        left.addView(info, infoParams);
        page.addView(left, new LinearLayout.LayoutParams(dp(420), LinearLayout.LayoutParams.MATCH_PARENT));

        LinearLayout news = new LinearLayout(context);
        news.setOrientation(LinearLayout.VERTICAL);
        news.setPadding(dp(44), dp(42), dp(48), dp(32));
        List<String> own = mUpdate.getOwn(context);
        if (!own.isEmpty()) {
            addList(news, context.getString(R.string.flex_update_own), own, 15, mColors.text);
        }
        if (!mUpdate.theirs.isEmpty()) {
            addList(news, context.getString(R.string.flex_update_theirs, mUpdate.base), mUpdate.theirs, 13, mColors.dimText);
        }
        mNews = new ScrollView(context);
        mNews.setVerticalFadingEdgeEnabled(true);
        mNews.setFadingEdgeLength(dp(40));
        mNews.setScrollbarFadingEnabled(false);
        mNews.addView(news);
        // Only a long list needs to be reached
        mNews.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                mNews.setFocusable(news.getHeight() > mNews.getHeight()));
        page.addView(mNews, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }

    private void addList(LinearLayout parent, String title, List<String> lines, int size, int color) {
        Context context = getContext();
        if (parent.getChildCount() > 0) {
            View line = new View(context);
            line.setBackgroundColor(mColors.chip);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
            params.setMargins(0, dp(24), 0, dp(24));
            parent.addView(line, params);
        }
        TextView heading = FlexUi.text(context, 20, true, mColors.text);
        heading.setText(title);
        parent.addView(heading);
        for (String text : lines) {
            TextView view = FlexUi.text(context, size, false, color);
            view.setText(text);
            view.setLineSpacing(0, 1.3f);
            parent.addView(view, below(12));
        }
    }

    private void later() {
        new FlexPrefs(getContext()).setLater(mUpdate.version);
        mOnClose.run();
    }

    /** The red side of the page, with the play symbol from the icon folded into it */
    private static class Cover extends FrameLayout {
        Cover(Context context) {
            super(context);
            setBackgroundColor(RED);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float unit = getHeight() / 540f;
            canvas.save();
            canvas.clipRect(0, 0, getWidth(), getHeight());
            canvas.translate(142 * unit, -52 * unit);
            canvas.scale(2.69f * unit, 2.69f * unit);
            canvas.translate(-84, -72);
            FlexSavers.drawMark(canvas, RED_MARK);
            canvas.restore();
        }
    }

    private TextView coverButton(int nameResId, Runnable onClick) {
        TextView button = FlexUi.button(getContext(), mColors, 15);
        float radius = dp(40);
        button.setBackground(FlexUi.states(FlexUi.shape(0xFFFFFFFF, radius), FlexUi.shape(RED_DARK, radius), FlexUi.shape(RED_DARK, radius)));
        button.setTextColor(FlexUi.colors(RED_DARK, 0xFFFFFFFF, 0xFFFFFFFF));
        button.setText(nameResId);
        button.setOnClickListener(v -> onClick.run());
        return button;
    }

    // endregion

    // region Installing

    void install() {
        showSteps();
        focusFirst();
        // Its page is up by the time Android's question covers it
        postDelayed(mUpdate.install, 150);
    }

    private void showSteps() {
        removeAllViews();
        mNews = null;
        Context context = getContext();
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(48), dp(48), dp(48), 0);
        addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(context);
        icon.setImageResource(R.mipmap.app_icon);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(68), dp(68));
        iconParams.rightMargin = dp(18);
        top.addView(icon, iconParams);
        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView title = FlexUi.text(context, 30, true, mColors.text);
        title.setText(context.getString(R.string.flex_update_installing, mUpdate.version));
        text.addView(title);
        TextView kept = FlexUi.text(context, 14, false, mColors.dimText);
        kept.setText(R.string.flex_update_kept);
        text.addView(kept, below(8));
        top.addView(text);
        page.addView(top);

        LinearLayout steps = new LinearLayout(context);
        addStep(steps, 1, R.string.flex_update_step1, R.string.flex_update_step1_text);
        addStep(steps, 2, R.string.flex_update_step2, R.string.flex_update_step2_text);
        addStep(steps, 3, R.string.flex_update_step3, R.string.flex_update_step3_text);
        page.addView(steps, below(32));

        LinearLayout again = new LinearLayout(context);
        again.setGravity(Gravity.CENTER_VERTICAL);
        TextView button = FlexUi.button(context, mColors, 14);
        button.setText(R.string.flex_update_again);
        button.setOnClickListener(v -> mUpdate.install.run());
        mFirst = button;
        again.addView(button, beside(0));
        TextView hint = FlexUi.text(context, 13, false, mColors.dimText);
        hint.setText(R.string.flex_update_again_text);
        LinearLayout.LayoutParams hintParams = beside(16);
        hintParams.height = LinearLayout.LayoutParams.WRAP_CONTENT;
        again.addView(hint, hintParams);
        page.addView(again, below(30));
    }

    private void addStep(LinearLayout parent, int number, int titleResId, int textResId) {
        Context context = getContext();
        LinearLayout step = new LinearLayout(context);
        step.setOrientation(LinearLayout.VERTICAL);
        step.setPadding(dp(20), dp(22), dp(20), dp(22));
        step.setBackground(FlexUi.shape(mColors.panel, dp(18)));
        TextView count = FlexUi.text(context, 32, true, number == 1 ? mColors.accent : mColors.offText);
        count.setText(String.valueOf(number));
        step.addView(count);
        TextView title = FlexUi.text(context, 17, true, mColors.text);
        title.setText(titleResId);
        step.addView(title, below(10));
        TextView text = FlexUi.text(context, 13, false, mColors.dimText);
        text.setText(textResId);
        text.setLineSpacing(0, 1.3f);
        step.addView(text, below(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
        params.leftMargin = number > 1 ? dp(14) : 0;
        parent.addView(step, params);
    }

    // endregion

    View searchFocus(View focused, int direction) {
        if (focused == mNews) {
            return direction == FOCUS_LEFT ? mFirst : focused;
        }
        View next = FocusFinder.getInstance().findNextFocus((ViewGroup) this, focused, direction);
        return next != null ? next : focused;
    }

    private LinearLayout.LayoutParams below(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        result.topMargin = dp(topDp);
        return result;
    }

    private LinearLayout.LayoutParams beside(int leftDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42));
        result.leftMargin = dp(leftDp);
        return result;
    }

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }
}
