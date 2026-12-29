package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.widget.ImageView;

import androidx.annotation.Nullable;

/** In a {@link FlexPanelRow} or a button, whose focus it shares */
@SuppressLint("AppCompatCustomView")
public class FlexPanelIcon extends ImageView {
    private final FlexColors mColors;

    public FlexPanelIcon(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mColors = FlexColors.fromPanel(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        drawableStateChanged();
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mColors == null) { // called before the constructor is done
            return;
        }
        boolean focused = false;
        for (int state : getDrawableState()) {
            focused |= state == android.R.attr.state_focused;
        }
        setColorFilter(focused ? mColors.onAccent : mColors.dimText);
    }
}
