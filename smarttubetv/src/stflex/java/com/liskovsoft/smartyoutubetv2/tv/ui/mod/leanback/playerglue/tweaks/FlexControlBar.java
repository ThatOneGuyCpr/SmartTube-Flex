package com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.playerglue.tweaks;

import android.content.Context;
import android.util.AttributeSet;

/**
 * A row of player buttons that may differ in width. SmartTube spaces them as if they were all the same.<br/>
 * It lives in this package because the original can't be extended from elsewhere.
 */
public class FlexControlBar extends ControlBar {
    public FlexControlBar(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void setChildMarginFromCenter(int marginFromCenter) {
        // The buttons bring their own margins
    }
}
