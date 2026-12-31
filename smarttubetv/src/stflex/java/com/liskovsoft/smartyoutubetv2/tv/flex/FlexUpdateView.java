package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.List;

/**
 * A page about an update and what's new in it.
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
        mFirst = coverButton(R.string.flex_update_install, mUpdate.install);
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
