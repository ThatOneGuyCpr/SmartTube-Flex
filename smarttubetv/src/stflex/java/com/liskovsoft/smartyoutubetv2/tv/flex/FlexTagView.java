package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * A search suggestion. SmartTube paints the card around it, so this keeps that see-through and draws a rounded chip.
 */
public class FlexTagView extends RelativeLayout {
    private final FlexColors mColors;

    public FlexTagView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mColors = FlexColors.from(context);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        paint();
    }

    @Override
    public void setSelected(boolean selected) {
        super.setSelected(selected);
        paint(); // after SmartTube's own colors
    }

    private void paint() {
        if (getParent() instanceof View) {
            ((View) getParent()).setBackgroundColor(Color.TRANSPARENT);
        }
        boolean on = isSelected();
        GradientDrawable chip = FlexUi.shape(on ? mColors.accent : mColors.chip, FlexUi.dp(getContext(), 20));
        setBackground(chip);
        TextView text = findViewById(R.id.text_tag_name);
        if (text != null) {
            text.setTextColor(on ? mColors.onAccent : mColors.text);
        }
    }
}
