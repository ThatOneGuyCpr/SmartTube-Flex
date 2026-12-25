package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.View;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.SeekBar;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks.PlaybackTransportRowView;

/**
 * The seek bar with the buttons under it.
 */
public class FlexPlayerRow extends PlaybackTransportRowView {
    private View mSeekBar;
    private View mInfo;
    private boolean mSeekOnly;

    public FlexPlayerRow(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        FlexPrefs prefs = new FlexPrefs(getContext());
        SeekBar seekBar = findViewById(R.id.playback_progress);
        boolean thin = prefs.isPlayerBarThin();
        seekBar.setBarHeight(FlexUi.dp(getContext(), thin ? 4 : 7));
        seekBar.setActiveBarHeight(FlexUi.dp(getContext(), thin ? 6 : 11));
        seekBar.setActiveRadius(FlexUi.dp(getContext(), thin ? 6 : 9));
        Object paint = Helpers.getField(seekBar, "mBackgroundPaint");
        if (paint instanceof Paint) { // plain gray otherwise
            ((Paint) paint).setColor(0x4DFFFFFF);
        }
        mSeekBar = seekBar;
        mInfo = findViewById(R.id.additional_info);
        findViewById(R.id.flex_player_sleep).setVisibility(prefs.isPlayerSleepButton() ? VISIBLE : GONE);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            mSeekOnly = mInfo.getVisibility() != VISIBLE; // the rest is hidden while seeking
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public View focusSearch(View focused, int direction) {
        // Up hides the player's controls. Right after seeking, let it bring back the rest of them instead.
        if (direction == FOCUS_UP && focused == mSeekBar && mSeekOnly) {
            return focused;
        }
        return super.focusSearch(focused, direction);
    }
}
