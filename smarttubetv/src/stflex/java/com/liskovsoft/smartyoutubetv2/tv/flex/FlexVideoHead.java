package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.Paint;
import android.os.Build;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * The top of a video's menu: what it's about, and a row of buttons.
 */
class FlexVideoHead extends Preference {
    private final Video mVideo;
    private final FlexVideoActions mActions;

    FlexVideoHead(Context context, Video video, FlexVideoActions actions) {
        super(context);
        mVideo = video;
        mActions = actions;
        setLayoutResource(R.layout.flex_video_head);
        setSelectable(false); // the buttons take the focus
        setPersistent(false);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        ((HeadView) holder.itemView).show(mVideo, mActions);
    }

    public static class HeadView extends LinearLayout {
        private static final float NAME_SP = 10.5f;
        private static final float MIN_NAME_SP = 7.5f;
        private final List<TextView> mNames = new ArrayList<>();
        private final FlexColors mColors;
        private LinearLayout mButtons;
        private int mFitTo;

        public HeadView(Context context, @Nullable AttributeSet attrs) {
            super(context, attrs);
            mColors = FlexColors.fromPanel(context);
            setOrientation(VERTICAL);
        }

        void show(Video video, FlexVideoActions actions) {
            if (mButtons != null) { // it never changes
                return;
            }
            Context context = getContext();
            LinearLayout top = new LinearLayout(context);
            top.setGravity(Gravity.CENTER_VERTICAL);

            ImageView picture = new ImageView(context);
            picture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setBackgroundColor(mColors.chip);
            if (Build.VERSION.SDK_INT >= 21) {
                picture.setClipToOutline(true);
                picture.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(10));
                    }
                });
            }
            if (video.getCardImageUrl() != null) {
                Glide.with(context.getApplicationContext()).load(ClickbaitRemover.updateThumbnail(video, MainUIData.instance(context).getThumbQuality()))
                        .centerCrop().into(picture);
                LayoutParams params = new LayoutParams(dp(128), dp(72));
                params.rightMargin = dp(14);
                top.addView(picture, params);
            }

            LinearLayout text = new LinearLayout(context);
            text.setOrientation(VERTICAL);
            TextView title = FlexUi.text(context, 15, true, mColors.text);
            title.setText(video.getTitle());
            title.setMaxLines(3);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setLineSpacing(0, 1.08f);
            text.addView(title);
            if (!TextUtils.isEmpty(video.getAuthor())) {
                TextView author = FlexUi.text(context, 12, false, mColors.dimText);
                author.setText(video.getAuthor());
                author.setSingleLine(true);
                author.setEllipsize(TextUtils.TruncateAt.END);
                LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                params.topMargin = dp(6);
                text.addView(author, params);
            }
            top.addView(text, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            LayoutParams topParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            topParams.setMargins(dp(6), dp(6), dp(6), dp(14));
            addView(top, topParams);

            mButtons = new LinearLayout(context);
            for (FlexVideoActions.Action action : actions.get()) {
                LayoutParams params = new LayoutParams(0, dp(74), 1);
                params.setMargins(dp(2.5f), 0, dp(2.5f), 0);
                mButtons.addView(button(action), params);
            }
            LayoutParams buttonsParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            buttonsParams.bottomMargin = dp(8);
            addView(mButtons, buttonsParams);
        }

        /** With many buttons, or in a language with long words, the names get smaller. All of them, so they match. */
        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            if (!mNames.isEmpty() && width > 0 && width != mFitTo) { // once, as changing the size asks for another pass
                mFitTo = width;
                float space = (float) width / mNames.size() - dp(2.5f) * 2 - dp(4);
                Paint paint = new Paint(mNames.get(0).getPaint());
                paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, NAME_SP, getResources().getDisplayMetrics()));
                float longest = 0;
                for (TextView name : mNames) {
                    longest = Math.max(longest, paint.measureText(name.getText().toString()));
                }
                float size = longest > space ? Math.max(MIN_NAME_SP, NAME_SP * space / longest) : NAME_SP;
                for (TextView name : mNames) {
                    name.setTextSize(size);
                }
            }
            super.onMeasure(widthSpec, heightSpec);
        }

        private void run(FlexVideoActions.Action action) {
            action.item.onSelect(true);
            if (action.nameResId == R.string.flex_watch_later) { // SmartTube adds it without a word
                MessageHelpers.showMessage(getContext(),
                        getContext().getString(R.string.added_to, getContext().getString(R.string.flex_watch_later)));
            }
        }

        private View button(FlexVideoActions.Action action) {
            Context context = getContext();
            LinearLayout button = new LinearLayout(context);
            button.setOrientation(VERTICAL);
            button.setGravity(Gravity.CENTER);
            button.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, dp(14)),
                    FlexUi.shape(mColors.chip, dp(14)), FlexUi.shape(mColors.chip, dp(14))));
            button.setFocusable(true);
            button.setFocusableInTouchMode(true);
            button.setClickable(true);
            button.setContentDescription(action.item.getTitle());
            button.setOnClickListener(v -> run(action));
            button.setOnLongClickListener(v -> {
                action.item.onLongPress();
                return true;
            });

            FlexPanelIcon icon = new FlexPanelIcon(context, null);
            icon.setDuplicateParentStateEnabled(true);
            icon.setImageResource(action.iconResId);
            button.addView(icon, new LayoutParams(dp(22), dp(22)));
            TextView name = FlexUi.text(context, NAME_SP, true, mColors.text);
            mNames.add(name);
            name.setDuplicateParentStateEnabled(true);
            name.setTextColor(FlexUi.colors(mColors.onAccent, mColors.text, mColors.text));
            name.setText(action.nameResId);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            params.topMargin = dp(8);
            button.addView(name, params);
            return button;
        }

        /**
         * SmartTube's panels close with left and right before any view hears of it. In this row they move along it,
         * and only left of the first button closes the panel.
         */
        @Override
        public boolean dispatchKeyEventPreIme(@NonNull KeyEvent event) {
            int direction = event.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT ? FOCUS_LEFT
                    : event.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT ? FOCUS_RIGHT : 0;
            View focused = mButtons != null ? mButtons.getFocusedChild() : null;
            if (direction == 0 || focused == null) {
                return super.dispatchKeyEventPreIme(event);
            }
            View next = FocusFinder.getInstance().findNextFocus(mButtons, focused, direction);
            if (next == null && direction == FOCUS_LEFT && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                return super.dispatchKeyEventPreIme(event);
            }
            if (next != null && event.getAction() == KeyEvent.ACTION_DOWN) {
                next.requestFocus();
            }
            return true;
        }

        private int dp(float value) {
            return FlexUi.dp(getContext(), value);
        }
    }
}
