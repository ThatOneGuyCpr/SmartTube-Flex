package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerManager;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.TrackSelectorUtil;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.text.DecimalFormat;

/**
 * A player button. Which one it is comes from the label SmartTube gives it. Play stands out,
 * and speed, quality and captions also say what they're set to.
 */
public class FlexPlayerButton extends LinearLayout {
    private static final int PLAIN = 0;
    private static final int PLAY = 1;
    private static final int SPEED = 2;
    private static final int QUALITY = 3;
    private static final int CAPTIONS = 4;
    private static final int SLEEP = 5;
    private static final int REFRESH_MS = 500;
    private final FlexColors mColors;
    private final boolean mLabels;
    private final Runnable mRefresh = this::refresh;
    private int mType = -1;
    private ImageView mIcon;
    private TextView mText;

    public FlexPlayerButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        mColors = FlexColors.fromPlayer(context);
        mLabels = new FlexPrefs(context).isPlayerLabels();
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mIcon = findViewById(R.id.icon);
        mText = findViewById(R.id.flex_button_text);
        mText.setTypeface(FlexColors.font(getContext(), true));
        mText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        mText.setTextColor(mColors.text);

        if (getId() == R.id.flex_player_sleep) {
            setContentDescription(getContext().getString(R.string.player_sleep_timer));
            setOnClickListener(v -> pickSleepTimer());
        } else {
            setType(PLAIN);
        }
    }

    @Override
    public void setContentDescription(CharSequence label) {
        super.setContentDescription(label);
        if (mIcon != null && !TextUtils.isEmpty(label)) {
            setType(typeOf(label));
        }
    }

    private int typeOf(CharSequence label) {
        if (getId() == R.id.flex_player_sleep) {
            return SLEEP;
        }
        if (is(label, R.string.lb_playback_controls_play) || is(label, R.string.lb_playback_controls_pause)) {
            return PLAY;
        }
        if (is(label, R.string.action_video_speed)) {
            return SPEED;
        }
        if (is(label, R.string.playback_settings)) {
            return QUALITY;
        }
        if (is(label, R.string.lb_playback_controls_closed_captioning_enable)
                || is(label, R.string.lb_playback_controls_closed_captioning_disable)) {
            return CAPTIONS;
        }
        return PLAIN;
    }

    private boolean is(CharSequence label, int resId) {
        return TextUtils.equals(label, getContext().getString(resId));
    }

    private void setType(int type) {
        if (mType == type) {
            return;
        }
        mType = type;
        boolean pill = type >= SPEED;
        int fill = type == PLAY ? mColors.accent : pill ? 0x2EFFFFFF : 0;
        int side = pill ? dp(12) : 0;
        setPadding(side, 0, side, 0);
        setMinimumWidth(dp(44));

        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused},
                shape(type == PLAY ? mColors.accent : 0x40FFFFFF, type == PLAY ? mColors.text : mColors.accent));
        background.addState(new int[]{}, shape(fill, 0));
        setBackground(background);

        if (type == PLAY) {
            mIcon.setColorFilter(mColors.onAccent);
        } else {
            mIcon.clearColorFilter();
        }
        removeCallbacks(mRefresh);
        refresh();
    }

    private GradientDrawable shape(int fill, int ring) {
        GradientDrawable result = FlexUi.shape(fill, dp(22));
        if (ring != 0) {
            result.setStroke(dp(3), ring);
        }
        return result;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        removeCallbacks(mRefresh);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mRefresh);
    }

    private void refresh() {
        if (mType >= SPEED && isAttachedToWindow() && !isShown()) { // the controls are hidden most of the time
            postDelayed(mRefresh, REFRESH_MS);
            return;
        }
        String text = mType >= SPEED && mLabels ? readText() : null;
        if (!TextUtils.equals(mText.getText(), text != null ? text : "")) {
            mText.setText(text);
        }
        mText.setVisibility(text != null ? VISIBLE : GONE);

        if (mType == SLEEP) {
            boolean on = PlayerData.instance(getContext()).getSleepTimerHours() > 0;
            mIcon.setColorFilter(on ? mColors.accent : mColors.text);
        }
        if (mType >= SPEED && isAttachedToWindow()) {
            postDelayed(mRefresh, REFRESH_MS);
        }
    }

    private String readText() {
        if (mType == SLEEP) {
            float hours = PlayerData.instance(getContext()).getSleepTimerHours();
            return hours > 0 ? new DecimalFormat("0.#").format(hours) + "h" : getContext().getString(R.string.flex_off);
        }

        PlayerManager player = PlaybackPresenter.instance(getContext()).getView();
        if (player == null || !player.isEngineInitialized()) {
            return null;
        }

        switch (mType) {
            case SPEED:
                float speed = player.getSpeed();
                return speed > 0 ? new DecimalFormat("0.##").format(speed) + "x" : null;
            case QUALITY:
                return quality(player.getVideoFormat());
            case CAPTIONS:
                FormatItem subtitle = player.getSubtitleFormat();
                return getContext().getString(subtitle != null && !subtitle.isDefault() ? R.string.flex_on : R.string.flex_off);
            default:
                return null;
        }
    }

    private static String quality(FormatItem format) {
        if (format == null || format.getTrack() == null || format.getTrack().format == null || format.getHeight() <= 0) {
            return null;
        }
        String label = TrackSelectorUtil.getResolutionLabel(format.getTrack().format);
        if (label == null) {
            return null;
        }
        label = label.substring(label.lastIndexOf(' ') + 1); // without the (4K) in front
        int fps = Math.round(format.getFrameRate());
        return fps > 40 ? label + fps : label;
    }

    private void pickSleepTimer() {
        AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
        dialog.appendCategory(AppDialogUtil.createSleepTimerCategory(getContext()));
        dialog.showDialog(getContext().getString(R.string.player_sleep_timer));
    }

    private int dp(float value) {
        return FlexUi.dp(getContext(), value);
    }
}
