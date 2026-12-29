package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.ContextThemeWrapper;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.ColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * The colors Flex draws with, taken from whichever color scheme is active.
 */
public class FlexColors {
    static final int LIGHT = 0xFFF7F4EF;
    private static final int DARK = 0xFF14110D;
    private static ColorScheme sScheme;
    public final int background;
    public final int accent;
    public final int onAccent;
    public final int text;
    public final int dimText;
    /** The smaller text on cards */
    public final int details;
    /** Something turned off */
    public final int offText;
    public final int chip;
    /** Lines in Customize home */
    public final int panel;
    /** A touch different from the background, whatever that is */
    public final int tile;
    public final int side;
    /** Panels on top of a screen */
    public final int floating;
    public final boolean light;

    private FlexColors(int background, int accent) {
        this.background = background;
        this.light = brightness(background) > 0.5f;
        this.text = light ? 0xFF0F0F0F : LIGHT;
        this.dimText = light ? 0xFF606060 : 0xFFC3BDB5;
        this.details = light ? 0xFF606060 : 0xFFB3ADA5;
        this.offText = light ? 0xFF767676 : 0xFFA09A92;
        this.chip = light ? 0xFFEBEBEB : 0xFF25222A;
        this.panel = light ? 0xFFF2F2F2 : 0xFF1C1A20;
        this.tile = light ? 0x0D000000 : 0x0FFFFFFF;
        this.side = light ? 0x0D000000 : 0x14FFFFFF;
        this.floating = light ? 0xFFFFFFFF : 0xFF17151B;
        // The OLED schemes use a see-through accent that can't be read as text
        this.accent = Color.alpha(accent) == 255 && brightness(accent) > 0.2f ? accent : text;
        this.onAccent = brightness(this.accent) > 0.45f ? DARK : Color.WHITE;
    }

    public static FlexColors from(Context context) {
        return new FlexColors(themeColor(context, R.attr.shelfBackground), themeColor(context, R.attr.brandAccentColor));
    }

    /** SmartTube's panels have a theme that knows none of these. They go with the main screen. */
    static FlexColors fromPanel(Context context) {
        int theme = MainUIData.instance(context).getColorScheme().browseThemeResId;
        return from(new ContextThemeWrapper(context, theme > 0 ? theme : R.style.App_Theme_Leanback_Browse));
    }

    /** The player's themes name their accent color differently. */
    static FlexColors fromPlayer(Context context) {
        return new FlexColors(Color.BLACK, themeColor(context, R.attr.playbackProgressPrimaryColor));
    }

    /**
     * Adds Flex to SmartTube's color schemes. SmartTube saves the choice as a position in a list
     * that doesn't include Flex yet when it's read, so Flex remembers its own choice.
     */
    public static void install(Context context) {
        MainUIData data = MainUIData.instance(context);
        if (sScheme == null) {
            sScheme = new ColorScheme(R.string.flex_scheme,
                    "App.Theme.Flex.Player", "App.Theme.Flex.Browse", "App.Theme.Flex.Preferences", context);
            data.getColorSchemes().add(sScheme);
        }
        if (new FlexPrefs(context).isFlexColors() && data.getColorScheme() != sScheme) {
            data.setColorScheme(sScheme);
        }
    }

    /**
     * Notes a scheme picked in SmartTube's own settings.
     */
    public static void remember(Context context) {
        if (sScheme != null) {
            new FlexPrefs(context).setFlexColors(MainUIData.instance(context).getColorScheme() == sScheme);
        }
    }

    public static Typeface font(Context context, boolean bold) {
        return font(context, new FlexPrefs(context).getFont(), bold);
    }

    static Typeface font(Context context, String name, boolean bold) {
        try {
            int resId;
            switch (name) {
                case FlexPrefs.FONT_FIGTREE:
                    resId = bold ? R.font.figtree_bold : R.font.figtree_regular;
                    break;
                case FlexPrefs.FONT_NUNITO:
                    resId = bold ? R.font.nunito_bold : R.font.nunito_regular;
                    break;
                case FlexPrefs.FONT_SYSTEM:
                    return Typeface.create("sans-serif-condensed", bold ? Typeface.BOLD : Typeface.NORMAL);
                default:
                    resId = bold ? R.font.sora_bold : R.font.sora_regular;
                    break;
            }
            Typeface font = ResourcesCompat.getFont(context, resId);
            if (font != null) {
                return font;
            }
        } catch (RuntimeException e) {
            // Broken font support on some firmwares. Use the system font.
        }
        return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    /**
     * The same font for SmartTube's own screens and dialogs.
     */
    static int fontTheme(Context context) {
        switch (new FlexPrefs(context).getFont()) {
            case FlexPrefs.FONT_FIGTREE:
                return R.style.FlexFont_Figtree;
            case FlexPrefs.FONT_NUNITO:
                return R.style.FlexFont_Nunito;
            case FlexPrefs.FONT_SYSTEM:
                return 0;
            default:
                return R.style.FlexFont_Sora;
        }
    }

    private static int themeColor(Context context, int attr) {
        int resId = Helpers.getThemeAttr(context, attr);
        return resId != 0 ? ContextCompat.getColor(context, resId) : Color.BLACK;
    }

    private static float brightness(int color) {
        return (0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)) / 255f;
    }
}
