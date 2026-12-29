package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.util.AttributeSet;
import android.widget.RadioButton;

import androidx.annotation.Nullable;

/** In a {@link FlexPanelRow}, whose focus it shares */
@SuppressLint("AppCompatCustomView")
public class FlexPanelRadio extends RadioButton {
    public FlexPanelRadio(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        if (Build.VERSION.SDK_INT >= 21) {
            setButtonTintList(FlexPanelRow.checkColors(context));
        }
    }
}
