package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridView;
import androidx.preference.CheckBoxPreference;
import androidx.preference.DialogPreference;
import androidx.preference.ListPreference;
import androidx.preference.MultiSelectListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.other.StringListPreference;

import java.util.ArrayList;
import java.util.List;

/**
 * The first page of one of SmartTube's panels, with icons and what each line is set to.
 * The menu of a video also gets a picture and its most used lines as buttons.
 */
@SuppressWarnings("deprecation")
public class FlexPanelFragment extends AppDialogFragment.AppPreferenceFragment {
    private static final int ENOUGH_ACTIONS = 2;
    private List<OptionCategory> mAll;
    private Video mVideo;
    private boolean mHasHead;

    @Override
    public void setCategories(List<OptionCategory> categories) {
        super.setCategories(categories);
        mAll = categories;
    }

    /** @param video the one this is a menu for, or null */
    void setVideo(Video video) {
        mVideo = video;
    }

    @Override
    public void onCreatePreferences(Bundle state, String rootKey) {
        super.onCreatePreferences(state, rootKey);
        PreferenceScreen screen = getPreferenceScreen();
        if (mAll == null || screen == null) {
            return;
        }

        // The same order as in super
        List<OptionCategory> shown = new ArrayList<>();
        for (OptionCategory category : mAll) {
            if (category.options != null) {
                shown.add(category);
            }
        }
        if (shown.size() != screen.getPreferenceCount()) { // SmartTube does something new here
            return;
        }

        FlexVideoActions actions = new FlexVideoActions();
        List<Preference> moved = new ArrayList<>();
        List<Preference> rest = new ArrayList<>();
        int icons = 0;
        boolean lists = false;
        for (int i = 0; i < shown.size(); i++) {
            Preference line = screen.getPreference(i);
            OptionCategory category = shown.get(i);
            if (mVideo != null && category.type == OptionCategory.TYPE_SINGLE_BUTTON && category.options.size() == 1
                    && actions.add(getActivity(), category.options.get(0))) {
                moved.add(line);
                continue;
            }
            rest.add(line);
            int icon = category.type == OptionCategory.TYPE_SINGLE_BUTTON ? FlexVideoActions.icon(getActivity(), line.getTitle()) : 0;
            if (icon != 0) {
                line.setIcon(icon);
                icons++;
            } else if (line instanceof DialogPreference) {
                line.setWidgetLayoutResource(R.layout.flex_panel_arrow);
                lists = true;
            }
        }
        if (mVideo != null && actions.size() >= ENOUGH_ACTIONS) {
            mHasHead = true;
            for (Preference line : moved) {
                screen.removePreference(line);
            }
            Preference head = new FlexVideoHead(screen.getContext(), mVideo, actions);
            head.setOrder(-1);
            screen.addPreference(head);
        }
        boolean withIcons = icons * 2 >= rest.size(); // for a few, the names wouldn't line up
        for (int i = 0; i < rest.size(); i++) {
            Preference line = rest.get(i);
            line.setIconSpaceReserved(withIcons && icons > 0);
            if (!withIcons) {
                line.setIcon(null);
            }
            if (lists && line.getClass() != CheckBoxPreference.class) { // among lists, a button opens one too
                line.setWidgetLayoutResource(R.layout.flex_panel_arrow);
            }
        }
        showValues();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        View title = view.findViewById(R.id.decor_title_container);
        if (mHasHead && title != null) { // the head has the title
            title.setVisibility(View.GONE);
        }
        if (getListView() instanceof VerticalGridView) {
            ((VerticalGridView) getListView()).setItemSpacing(FlexUi.dp(getActivity(), 2));
        }
        showValues(); // back from one of the lists
    }

    private void showValues() {
        PreferenceScreen screen = getPreferenceScreen();
        for (int i = 0; screen != null && i < screen.getPreferenceCount(); i++) {
            Preference line = screen.getPreference(i);
            CharSequence value = value(getActivity(), line);
            if (value != null) {
                // This one fills its choice into the summary, so a percent sign would break it
                line.setSummary(line instanceof ListPreference ? value.toString().replace("%", "%%") : value);
            }
        }
    }

    private static CharSequence value(Context context, Preference line) {
        if (line instanceof StringListPreference) {
            return null;
        }
        if (line instanceof ListPreference) {
            return firstLine(((ListPreference) line).getEntry());
        }
        if (line instanceof MultiSelectListPreference) {
            return count(context, ((MultiSelectListPreference) line).getValues().size());
        }
        return null;
    }

    static CharSequence count(Context context, int on) {
        return on == 0 ? context.getString(R.string.flex_off) : context.getString(R.string.flex_count_on, on);
    }

    /** Some choices come with a note below them */
    static CharSequence firstLine(CharSequence text) {
        int end = text != null ? TextUtils.indexOf(text, '\n') : -1;
        return end > 0 ? text.subSequence(0, end) : text;
    }

    /** What a list of choices is set to, or null if there's nothing to tell */
    static CharSequence value(Context context, OptionCategory category) {
        int on = 0;
        OptionItem picked = null;
        for (OptionItem item : category.options) {
            if (item.isSelected()) {
                on++;
                picked = item;
            }
        }
        switch (category.type) {
            case OptionCategory.TYPE_RADIO_LIST:
                return picked != null ? firstLine(picked.getTitle()) : null;
            case OptionCategory.TYPE_CHECKBOX_LIST:
                return count(context, on);
            default:
                return null;
        }
    }
}
