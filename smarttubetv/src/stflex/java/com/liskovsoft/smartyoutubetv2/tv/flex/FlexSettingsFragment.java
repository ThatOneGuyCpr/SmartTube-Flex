package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Settings: the categories on the left, and what's in the one in focus on the right.<br/>
 * What a category holds still comes from SmartTube. Lists of choices open in a panel, everything else happens right here.
 */
public class FlexSettingsFragment extends Fragment implements SettingsSection {
    private static final int LOAD_DELAY_MS = 250;
    private static final int LATE_MS = 2_000;
    private static final Object REFRESH = new Object();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mLoadSelected = this::loadSelected;
    private final List<FlexSettingsCategory> mCategories = new ArrayList<>();
    private final List<OptionCategory> mOptions = new ArrayList<>();
    private final List<Runnable> mOnLeave = new ArrayList<>();
    private final CategoryAdapter mCategoryAdapter = new CategoryAdapter();
    private final OptionAdapter mOptionAdapter = new OptionAdapter();
    private FlexColors mColors;
    private VerticalGridView mList;
    private VerticalGridView mPane;
    private TextView mTitle;
    private TextView mNote;
    private FlexSettingsCategory mShown;
    private boolean mUnlocked;
    private boolean mPaused;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context context = requireContext();
        mColors = FlexColors.from(context);
        int margin = getResources().getDimensionPixelSize(R.dimen.flex_margin);
        int left = margin - dp(14); // in line with the menu on top, or next to the strip of the one at the side
        if (new FlexPrefs(context).isSideMenu()) {
            left = getResources().getDimensionPixelSize(R.dimen.flex_side_strip) + dp(6);
        }

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.HORIZONTAL);

        mList = grid(inflater, root);
        mList.setPadding(left, 0, dp(6), dp(20));
        mList.setAdapter(mCategoryAdapter);
        mList.setOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(RecyclerView parent, RecyclerView.ViewHolder child, int position, int subposition) {
                markSelected();
                mHandler.removeCallbacks(mLoadSelected);
                mHandler.postDelayed(mLoadSelected, mShown == null ? 0 : LOAD_DELAY_MS);
            }
        });
        root.addView(mList, new LinearLayout.LayoutParams(left + dp(246), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout right = new LinearLayout(context);
        right.setOrientation(LinearLayout.VERTICAL);
        mTitle = FlexUi.text(context, 20, true, mColors.text);
        mTitle.setSingleLine(true);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        mTitle.setPadding(dp(14), dp(10), dp(14), dp(10));
        right.addView(mTitle);
        mNote = FlexUi.text(context, 13, false, mColors.dimText);
        mNote.setLineSpacing(0, 1.3f);
        mNote.setPadding(dp(14), 0, dp(60), dp(14));
        right.addView(mNote);
        mPane = grid(inflater, right);
        mPane.setPadding(0, 0, 0, dp(20));
        mPane.setAdapter(mOptionAdapter);
        right.addView(mPane, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        rightParams.leftMargin = dp(18);
        rightParams.rightMargin = margin - dp(14);
        root.addView(right, rightParams);
        return root;
    }

    private VerticalGridView grid(LayoutInflater inflater, ViewGroup parent) {
        VerticalGridView grid = (VerticalGridView) inflater.inflate(R.layout.flex_menu_side, parent, false);
        grid.setItemAnimator(null);
        grid.setItemSpacing(dp(2));
        grid.setClipToPadding(false);
        return grid;
    }

    // region Section

    @Override
    public void update(SettingsGroup group) {
        if (group == null || getContext() == null) {
            return;
        }
        String selected = getSelected() != null ? getSelected().item.title : null;
        mCategories.clear();
        for (SettingsItem item : group.getItems()) {
            mCategories.add(new FlexSettingsCategory(item, getContext().getResources()));
        }
        Collections.sort(mCategories, (one, other) -> Integer.compare(one.place, other.place));
        mCategoryAdapter.notifyDataSetChanged();
        if (mList == null) {
            return;
        }
        for (int i = 0; i < mCategories.size(); i++) {
            if (mCategories.get(i).item.title.equals(selected)) {
                mList.setSelectedPosition(i);
                if (mShown != null && mShown.item.title.equals(selected)) {
                    mShown = mCategories.get(i);
                }
            }
        }
        mHandler.removeCallbacks(mLoadSelected);
        mHandler.post(mLoadSelected);
    }

    @Override
    public void clear() {
        // Settings are only ever replaced
    }

    @Override
    public boolean isEmpty() {
        return mCategories.isEmpty();
    }

    // endregion

    // region Focus

    void focus() {
        if (mPane != null && mPane.hasFocus()) {
            return;
        }
        if (mList != null) {
            mList.requestFocus();
        }
    }

    /** Where to land when coming from the menu */
    View getMenuTarget() {
        return mCategories.isEmpty() ? null : mList;
    }

    /**
     * @param side whether the menu is at the side
     * @return null to go on to the menu
     */
    View searchFocus(View focused, int direction, boolean side) {
        boolean inPane = mPane.hasFocus();
        switch (direction) {
            case View.FOCUS_LEFT:
                return inPane ? mList : side ? null : focused;
            case View.FOCUS_RIGHT:
                if (inPane) {
                    return focused;
                }
                loadSelected();
                return mOptions.isEmpty() ? focused : mPane;
            case View.FOCUS_UP:
                return side ? focused : null;
            default:
                return focused;
        }
    }

    boolean onBack() {
        return mPane != null && mPane.hasFocus() && mList.requestFocus();
    }

    // endregion

    // region Categories

    private FlexSettingsCategory getSelected() {
        int position = mList != null ? mList.getSelectedPosition() : -1;
        return position >= 0 && position < mCategories.size() ? mCategories.get(position) : null;
    }

    private void markSelected() {
        for (int i = 0; i < mList.getChildCount(); i++) {
            View child = mList.getChildAt(i);
            row(child).setActivated(mList.getChildAdapterPosition(child) == mList.getSelectedPosition());
        }
    }

    private static View row(View holder) {
        return holder.findViewById(R.id.container);
    }

    private void loadSelected() {
        mHandler.removeCallbacks(mLoadSelected);
        FlexSettingsCategory selected = getSelected();
        if (selected != null && selected != mShown && getContext() != null) {
            leave();
            mShown = selected;
            show(selected.item.title, null, 0, false);
            load(false);
        }
    }

    /**
     * Has SmartTube put its panel together, and shows that here instead.
     */
    private void load(boolean refresh) {
        FlexSettingsCategory category = mShown;
        if (category == null) {
            return;
        }
        if (isLocked()) {
            show(category.item.title, button(getString(R.string.enter_settings_password), () -> unlock(() -> load(false))), 0, false);
            return;
        }
        mUnlocked = true; // a password set from here on is for the next visit
        boolean found = category.isPanel && FlexDialogPresenter.capture(requireContext(), category.item.onClick, category.isAsync,
                (title, options, onFinish) -> {
                    if (mShown != category || mPane == null) { // too late
                        for (Runnable action : onFinish) {
                            action.run();
                        }
                        return;
                    }
                    mOnLeave.addAll(onFinish);
                    show(category.keepName || title == null ? category.item.title
                            : TextUtils.replace(title, new String[]{" MOD "}, new String[]{" "}), options, 0, refresh);
                });
        if (!found && !refresh) {
            Runnable showButton = () -> {
                if (mShown == category && mPane != null && mOptions.isEmpty()) {
                    show(category.item.title, button(getString(R.string.flex_open), category.item.onClick), category.note, false);
                }
            };
            if (category.isAsync) {
                mHandler.postDelayed(showButton, LATE_MS);
            } else {
                mOptions.clear();
                showButton.run();
            }
        }
    }

    private void reload() {
        if (mPane != null) {
            load(mShown != null && mShown.isPanel && !mOptions.isEmpty());
        }
    }

    private void show(CharSequence title, List<OptionCategory> options, int note, boolean refresh) {
        mTitle.setText(TextUtils.isEmpty(title) ? mShown.item.title : title);
        mNote.setVisibility(note != 0 ? View.VISIBLE : View.GONE);
        if (note != 0) {
            mNote.setText(note);
        }

        int before = mOptions.size();
        boolean focused = mPane.hasFocus();
        mOptions.clear();
        if (options != null) {
            for (OptionCategory option : options) {
                if (option.options != null && !option.options.isEmpty()) {
                    mOptions.add(option);
                }
            }
        }
        if (refresh && before == mOptions.size()) {
            mOptionAdapter.notifyItemRangeChanged(0, before, REFRESH); // the lines stay, and so does the focus
            return;
        }
        int position = refresh ? Math.max(0, Math.min(mPane.getSelectedPosition(), mOptions.size() - 1)) : 0;
        mOptionAdapter.notifyDataSetChanged();
        mPane.setSelectedPosition(position);
        if (focused) {
            mPane.post(() -> {
                if (mPane != null && !mOptions.isEmpty() && !mList.hasFocus()) {
                    mPane.requestFocus();
                }
            });
        }
    }

    private static List<OptionCategory> button(String title, Runnable onClick) {
        return Collections.singletonList(OptionCategory.singleButton(UiOptionItem.from(title, item -> onClick.run())));
    }

    /** What SmartTube does when its panel closes, such as asking for a restart */
    private void leave() {
        List<Runnable> actions = new ArrayList<>(mOnLeave);
        mOnLeave.clear();
        for (Runnable action : actions) {
            action.run();
        }
    }

    private boolean isLocked() {
        return !mUnlocked && GeneralData.instance(requireContext()).getSettingsPassword() != null;
    }

    private void unlock(Runnable onDone) {
        String password = GeneralData.instance(requireContext()).getSettingsPassword();
        SimpleEditDialog.showPassword(requireContext(), getString(R.string.enter_settings_password), null, value -> {
            if (Utils.passwordMatch(password, value)) {
                mUnlocked = true;
                onDone.run();
                return true;
            }
            return false;
        });
    }

    private void onClick(FlexSettingsCategory category) {
        loadSelected();
        if (category.isPanel || isLocked()) {
            if (!mOptions.isEmpty()) {
                mPane.requestFocus();
            }
        } else {
            category.item.onClick.run();
        }
    }

    private void onClick(OptionCategory option, View view) {
        switch (option.type) {
            case OptionCategory.TYPE_SINGLE_SWITCH:
                CheckBox check = view.findViewById(android.R.id.checkbox);
                boolean on = !check.isChecked();
                check.setChecked(on);
                option.options.get(0).onSelect(on);
                mHandler.post(this::reload); // some turn off others
                break;
            case OptionCategory.TYPE_SINGLE_BUTTON:
                option.options.get(0).onSelect(true);
                break;
            default:
                AppDialogPresenter presenter = AppDialogPresenter.instance(requireContext());
                presenter.appendCategory(option);
                presenter.showDialog(option.title);
        }
    }

    // endregion

    @Override
    public void onPause() {
        super.onPause();
        mPaused = true;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mPaused) { // something may have been changed in a panel
            mPaused = false;
            reload();
        }
    }

    @Override
    public void onDestroyView() {
        mHandler.removeCallbacksAndMessages(null);
        FlexDialogPresenter.stopCapture();
        leave();
        mShown = null;
        mList = null;
        mPane = null;
        super.onDestroyView();
    }

    private int dp(float value) {
        return FlexUi.dp(requireContext(), value);
    }

    private static class Holder extends RecyclerView.ViewHolder {
        Holder(View view) {
            super(view);
        }
    }

    private class CategoryAdapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            Context context = parent.getContext();
            LinearLayout view = new LinearLayout(context);
            view.setOrientation(LinearLayout.VERTICAL);
            view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView group = FlexUi.text(context, 11.5f, false, mColors.offText);
            group.setId(R.id.flex_settings_group);
            group.setPadding(dp(14), dp(9), dp(14), dp(5));
            view.addView(group);
            View row = LayoutInflater.from(context).inflate(R.layout.leanback_preference, view, false);
            row.setMinimumHeight(dp(36));
            row.setFocusableInTouchMode(true);
            row.setBackground(FlexUi.states(FlexUi.shape(mColors.accent, dp(12)), FlexUi.shape(mColors.chip, dp(12)), FlexUi.shape(0, dp(12))));
            row.findViewById(android.R.id.summary).setVisibility(View.GONE);
            row.findViewById(android.R.id.widget_frame).setVisibility(View.GONE);
            row.findViewById(R.id.icon_frame).setVisibility(View.VISIBLE);
            TextView title = row.findViewById(android.R.id.title);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setTextSize(13.5f);
            view.addView(row);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            FlexSettingsCategory category = mCategories.get(position);
            boolean first = position == 0 || mCategories.get(position - 1).group != category.group;
            TextView group = holder.itemView.findViewById(R.id.flex_settings_group);
            group.setVisibility(first ? View.VISIBLE : View.GONE);
            group.setText(category.group);
            View row = row(holder.itemView);
            row.<TextView>findViewById(android.R.id.title).setText(category.item.title);
            row.<FlexPanelIcon>findViewById(android.R.id.icon).setImageResource(category.icon);
            row.setActivated(mList != null && position == mList.getSelectedPosition());
            row.setOnClickListener(view -> onClick(category));
        }

        @Override
        public int getItemCount() {
            return mCategories.size();
        }
    }

    private class OptionAdapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.leanback_preference, parent, false);
            row.setMinimumHeight(dp(42));
            row.setFocusableInTouchMode(true);
            TextView value = row.findViewById(android.R.id.summary);
            value.setMaxWidth(dp(240));
            LinearLayout end = row.findViewById(android.R.id.widget_frame);
            LayoutInflater.from(parent.getContext()).inflate(
                    type == OptionCategory.TYPE_SINGLE_SWITCH ? R.layout.preference_widget_checkbox : R.layout.flex_panel_arrow, end, true);
            return new Holder(row);
        }

        @Override
        public int getItemViewType(int position) {
            return mOptions.get(position).type == OptionCategory.TYPE_SINGLE_SWITCH
                    ? OptionCategory.TYPE_SINGLE_SWITCH : OptionCategory.TYPE_SINGLE_BUTTON;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            OptionCategory option = mOptions.get(position);
            OptionItem item = option.options.get(0);
            View row = holder.itemView;
            boolean single = option.type == OptionCategory.TYPE_SINGLE_SWITCH || option.type == OptionCategory.TYPE_SINGLE_BUTTON;
            CharSequence value = FlexPanelFragment.value(row.getContext(), option);
            CharSequence title = single ? item.getTitle() : option.title;
            String twice = " (" + value + ")"; // some of SmartTube's names have it too
            if (title != null && title.toString().endsWith(twice)) {
                title = title.subSequence(0, title.length() - twice.length());
            }
            row.<TextView>findViewById(android.R.id.title).setText(title);
            TextView valueView = row.findViewById(android.R.id.summary);
            valueView.setVisibility(value != null ? View.VISIBLE : View.GONE);
            valueView.setText(value);
            CheckBox check = row.findViewById(android.R.id.checkbox);
            if (check != null) {
                check.setChecked(item.isSelected());
            }
            row.setOnClickListener(view -> onClick(option, view));
            row.setOnLongClickListener(view -> {
                if (option.type == OptionCategory.TYPE_SINGLE_BUTTON) {
                    item.onLongPress();
                }
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return mOptions.size();
        }
    }
}
