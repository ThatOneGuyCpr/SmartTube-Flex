package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.FocusFinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.BrowseFrameLayout;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseSectionFragmentFactory;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.SectionHeaderItem;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.Section;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.SettingsSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.interfaces.VideoSection;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.ProgressBarManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Flex's main screen: a menu plus the section picked in it. Stands in for SmartTube's BrowseFragment.<br/>
 * SmartTube's BrowsePresenter still decides which sections exist and loads them,
 * and every section but home is SmartTube's own screen.
 */
public class FlexBrowseFragment extends Fragment implements BrowseView {
    /** Time for the menu to settle on a section before it opens */
    private static final long MENU_DELAY_MS = 300;
    private static final int GRID_TOP_DP = 24;
    private static final int SIDE_MENU_MS = 150;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mOpenSelected = this::openSelected;
    private final Runnable mSelectCurrent = this::selectCurrent;
    private final Runnable mLoadSection = this::loadSection;
    private final ProgressBarManager mProgressBar = new ProgressBarManager();
    private BrowsePresenter mPresenter;
    private CrashRestorer mCrashRestorer;
    private FlexMenuAdapter mMenu;
    private BaseGridView mMenuGrid;
    private FlexBarView mBar;
    private BrowseFrameLayout mRoot;
    private FlexCustomizeView mCustomize;
    private FlexUpdateView mUpdate;
    private FlexTimeView mTime;
    private BrowseSection mUpdateSection;
    private Fragment mContent;
    private Fragment mError;
    private BrowseSection mCurrent;
    private int mCurrentType;
    private int mItemIndex = -1;
    private Video mItem;
    private boolean mFocusOnContent;
    private boolean mFirstResume = true;
    private boolean mSideExpanded;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(null); // sections are always built anew
        getChildFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewCreated(@NonNull FragmentManager manager, @NonNull Fragment fragment,
                                              @NonNull View view, @Nullable Bundle state) {
                if (!(fragment instanceof FlexHomeFragment) && !(fragment instanceof FlexRowsFragment)) {
                    fixGridPadding(view);
                }
            }
        }, false);
        mCrashRestorer = new CrashRestorer(requireContext(), savedInstanceState);
        mPresenter = BrowsePresenter.instance(getContext());
        mPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        mRoot = (BrowseFrameLayout) inflater.inflate(R.layout.flex_browse, container, false);
        mProgressBar.setRootView(mRoot);
        setupMenu(new FlexPrefs(requireContext()).isSideMenu());
        mRoot.getViewTreeObserver().addOnGlobalFocusChangeListener((before, after) -> FlexDay.onTouched());
        mRoot.setOnFocusSearchListener(this::searchFocus);
        mRoot.setOnChildFocusListener(new BrowseFrameLayout.OnChildFocusListener() {
            @Override
            public boolean onRequestFocusInDescendants(int direction, Rect previouslyFocusedRect) {
                return false;
            }

            @Override
            public void onRequestChildFocus(View child, View focused) {
                if (mMenu == null) {
                    return;
                }
                mMenu.setInUse(mMenuGrid, child.getId() == R.id.flex_bar);
                if (child.getId() == R.id.flex_bar) {
                    expandSideMenu(true);
                    if (focused == mMenuGrid || isInside(focused, mMenuGrid)) { // back from a button, maybe on another section
                        mHandler.removeCallbacks(mOpenSelected);
                        mHandler.postDelayed(mOpenSelected, MENU_DELAY_MS);
                    }
                } else if (child.getId() == R.id.flex_content) {
                    expandSideMenu(false);
                    mHandler.post(mSelectCurrent);
                }
            }
        });
        return mRoot;
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);

        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!onBack()) {
                    setEnabled(false); // let the activity handle it
                    requireActivity().onBackPressed();
                    setEnabled(true);
                }
            }
        });

        mPresenter.onViewInitialized();

        mCrashRestorer.restoreHeader((index, video) -> {
            selectSection(index, true);
            selectSectionItem(video);
        });
        mCrashRestorer.restorePlayback();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mCrashRestorer.persistHeaderIndex(outState, mCurrent != null && mMenu != null ? mMenu.indexOf(mCurrent.getId()) : -1);
        mCrashRestorer.persistVideo(outState, mPresenter.getCurrentVideo());
    }

    // region Menu

    private void setupMenu(boolean side) {
        FlexColors colors = FlexColors.from(requireContext());
        LinearLayout panel = mRoot.findViewById(R.id.flex_bar);
        View content = mRoot.findViewById(R.id.flex_content);
        FrameLayout.LayoutParams panelParams = (FrameLayout.LayoutParams) panel.getLayoutParams();
        FrameLayout.LayoutParams contentParams = (FrameLayout.LayoutParams) content.getLayoutParams();

        panel.removeAllViews();
        mBar = new FlexBarView(requireContext(), colors, side);
        mMenu = new FlexMenuAdapter(colors, side, new FlexMenuAdapter.Listener() {
            @Override
            public void onClick(BrowseSection section) {
                mHandler.removeCallbacks(mOpenSelected);
                mFocusOnContent = true;
                open(section, isCurrent(section)); // a second press refreshes
            }

            @Override
            public void onLongClick(BrowseSection section) {
                mPresenter.onSectionLongPressed(section.getId());
            }
        });

        int margin = dp(4);
        if (side) {
            VerticalGridView grid = (VerticalGridView) getLayoutInflater().inflate(R.layout.flex_menu_side, panel, false);
            mMenuGrid = grid;
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setGravity(Gravity.TOP);
            panel.setBackgroundColor(colors.side);
            panel.setPadding(margin, dp(20), margin, 0);
            panelParams.width = getResources().getDimensionPixelSize(R.dimen.flex_side_bar);
            panelParams.height = FrameLayout.LayoutParams.MATCH_PARENT;
            LinearLayout.LayoutParams button = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(34));
            button.topMargin = dp(10);
            panel.addView(mBar, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(36)));
            panel.addView(mBar.getTimeButton(), new LinearLayout.LayoutParams(button));
            panel.addView(mBar.getBackgroundButton(), button);
            grid.setPadding(0, dp(12), 0, dp(24));
            mSideExpanded = true;
            panel.addView(grid, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        } else {
            HorizontalGridView grid = (HorizontalGridView) getLayoutInflater().inflate(R.layout.flex_menu_top, panel, false);
            mMenuGrid = grid;
            panel.setPadding(getResources().getDimensionPixelSize(R.dimen.flex_margin) - dp(14), 0, dp(40), 0);
            grid.setGravity(Gravity.CENTER_VERTICAL);
            grid.setFadingRightEdge(true);
            grid.setFadingRightEdgeLength(dp(32));
            grid.setFadingLeftEdge(true);
            grid.setFadingLeftEdgeLength(dp(32));
            panel.addView(grid, new LinearLayout.LayoutParams(0, dp(40), 1));
            panel.addView(mBar, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));
        }

        mMenuGrid.setClipToPadding(side); // names shouldn't slide under the buttons above
        mMenuGrid.setItemSpacing(dp(4));
        mMenuGrid.setItemAnimator(null);
        mMenuGrid.setAdapter(mMenu);
        mMenuGrid.setOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(RecyclerView parent, RecyclerView.ViewHolder child, int position, int subposition) {
                if (parent.hasFocus()) {
                    mHandler.removeCallbacks(mOpenSelected);
                    mHandler.postDelayed(mOpenSelected, MENU_DELAY_MS);
                }
            }
        });

        panel.setLayoutParams(panelParams);
        content.setLayoutParams(contentParams);
    }

    /**
     * SmartTube's grids are made for the whole width of the screen. So the side menu is a strip of icons
     * in their left margin, and pushes them aside only while it's in use.
     */
    private void expandSideMenu(boolean expand) {
        if (mRoot == null || !(mMenuGrid instanceof VerticalGridView) || mSideExpanded == expand) {
            return;
        }
        mSideExpanded = expand;
        int full = getResources().getDimensionPixelSize(R.dimen.flex_side_bar);
        int strip = getResources().getDimensionPixelSize(R.dimen.flex_side_strip);
        mRoot.findViewById(R.id.flex_content).animate()
                .translationX(expand ? full - strip : 0).setDuration(SIDE_MENU_MS).start();
        View panel = mRoot.findViewById(R.id.flex_bar);
        // Not in the middle of a focus change or a layout pass
        mHandler.post(() -> {
            ViewGroup.LayoutParams params = panel.getLayoutParams();
            params.width = mSideExpanded ? full : strip;
            panel.setLayoutParams(params);
            if (mBar != null) {
                mBar.setVisibility(mSideExpanded ? View.VISIBLE : View.INVISIBLE);
                mBar.getBackgroundButton().setAlpha(mSideExpanded ? 1 : 0);
                mBar.getTimeButton().setAlpha(mSideExpanded ? 1 : 0);
            }
        });
    }

    private void openSelected() {
        int position = mMenuGrid.getSelectedPosition();
        if (mMenuGrid.hasFocus() && position >= 0 && position < mMenu.getItemCount()) {
            BrowseSection section = mMenu.getSections().get(position);
            if (!isCurrent(section)) {
                open(section, false);
            }
        }
    }

    /** After going past sections too fast for them to open, the menu is still at the last one */
    private void selectCurrent() {
        int position = mMenu != null && mCurrent != null ? mMenu.indexOf(mCurrent.getId()) : -1;
        if (position != -1 && !mRoot.findViewById(R.id.flex_bar).hasFocus() && mMenuGrid.getSelectedPosition() != position) {
            mMenuGrid.setSelectedPosition(position);
        }
    }

    private boolean isCurrent(BrowseSection section) {
        return mCurrent != null && section != null && mCurrent.getId() == section.getId();
    }

    private boolean isHome() {
        return mContent instanceof FlexHomeFragment;
    }

    private View searchFocus(View focused, int direction) {
        if (mCustomize != null) {
            View next = mCustomize.searchFocus(focused, direction);
            return next != null ? next : focused; // nothing behind it can be reached
        }
        if (mUpdate != null) {
            return mUpdate.searchFocus(focused, direction);
        }
        if (mTime != null) {
            return mTime.searchFocus(focused, direction);
        }

        boolean side = mMenuGrid instanceof VerticalGridView;
        View panel = mRoot.findViewById(R.id.flex_bar);
        int toMenu = side ? View.FOCUS_LEFT : View.FOCUS_UP;
        int toContent = side ? View.FOCUS_RIGHT : View.FOCUS_DOWN;

        if (panel.hasFocus()) {
            if (!side && direction == View.FOCUS_UP) { // a shortcut past the rest of a long menu
                View first = mMenuGrid.hasFocus() ? mBar.getFirstButton() : null;
                return first != null ? first : focused;
            }
            View next = FocusFinder.getInstance().findNextFocus((ViewGroup) panel, focused, direction);
            if (direction == toContent && (!side || mMenuGrid.hasFocus() || next == null)) {
                return leaveMenu(focused, side);
            }
            if (next == null || next == focused) {
                View around = side ? null : wrapAround(direction);
                return around != null ? around : focused;
            }
            // Come back to the open section, not to whichever name is closest
            return isInside(next, mMenuGrid) && !mMenuGrid.hasFocus() ? mMenuGrid : next;
        }

        if (isErrorShown()) {
            View next = FocusFinder.getInstance().findNextFocus(mRoot.findViewById(R.id.flex_content), focused, direction);
            return next != null ? next : direction == toMenu ? mMenuGrid : focused;
        }
        if (isHome()) {
            View next = ((FlexHomeFragment) mContent).searchFocus(focused, direction);
            if (next != null) {
                return next;
            }
        }
        if (mContent instanceof FlexSettingsFragment && isInside(focused, mRoot.findViewById(R.id.flex_content))) {
            View next = ((FlexSettingsFragment) mContent).searchFocus(focused, direction, side);
            if (next != null) {
                return next;
            }
        }
        if (direction == toMenu) {
            return mMenuGrid;
        }
        return null;
    }

    /**
     * The top line goes in circles: left of Home is the account, right of the account is Home.
     */
    private View wrapAround(int direction) {
        if (direction == View.FOCUS_LEFT && mMenuGrid.hasFocus() && mMenuGrid.getSelectedPosition() == 0) {
            return mBar.getLastButton();
        }
        boolean bar = mBar.hasFocus();
        if (direction == View.FOCUS_RIGHT && mMenu.getItemCount() > 0
                && (bar || (mBar.getLastButton() == null && mMenuGrid.getSelectedPosition() == mMenu.getItemCount() - 1))) {
            mMenuGrid.setSelectedPosition(0);
            return bar ? mMenuGrid : null;
        }
        return null;
    }

    private View leaveMenu(View focused, boolean side) {
        int position = mMenuGrid.getSelectedPosition();
        if (mMenuGrid.hasFocus() && position >= 0 && position < mMenu.getItemCount()) {
            BrowseSection selected = mMenu.getSections().get(position);
            if (!isCurrent(selected)) { // left before the menu settled. Focus follows once it's open.
                mHandler.removeCallbacks(mOpenSelected);
                mFocusOnContent = true;
                open(selected, false);
                return focused;
            }
        }
        if (isHome() && !isErrorShown()) {
            View target = ((FlexHomeFragment) mContent).getMenuTarget(side);
            return target != null ? target : focused;
        }
        if (mContent instanceof FlexSettingsFragment && mContent.isAdded()) {
            View target = ((FlexSettingsFragment) mContent).getMenuTarget();
            return target != null ? target : focused;
        }
        return getContentTarget(focused);
    }

    private static boolean isInside(View view, ViewGroup parent) {
        ViewParent current = view.getParent();
        while (current != null && current != parent) {
            current = current.getParent();
        }
        return current == parent;
    }

    private View getContentTarget(View fallback) {
        View view = isErrorShown() ? mError.getView() : mContent != null ? mContent.getView() : null;
        return view != null && view.hasFocusable() ? view : fallback;
    }

    /** An error takes the place of the section, which comes back once there's something to show */
    private boolean isErrorShown() {
        return mError != null && mError.isAdded() && mContent != null && !mContent.isAdded();
    }

    private boolean onBack() {
        if (mCustomize != null) {
            if (!mCustomize.onBack()) {
                closeCustomize();
            }
            return true;
        }
        if (mUpdate != null) {
            closeUpdate();
            return true;
        }
        if (mTime != null) {
            closeTime();
            return true;
        }
        if (mContent instanceof FlexSettingsFragment && ((FlexSettingsFragment) mContent).onBack()) {
            return true;
        }
        if (mMenuGrid != null && !mRoot.findViewById(R.id.flex_bar).hasFocus()) {
            mFocusOnContent = false;
            return mMenuGrid.requestFocus();
        }
        return false;
    }

    // endregion

    // region Sections

    /**
     * SmartTube often selects the same section twice in a row. Waiting a moment loads it once.
     */
    private void open(BrowseSection section, boolean reload) {
        boolean same = isCurrent(section) && mContent != null && mCurrentType == section.getType();
        mCurrent = section;
        mCurrentType = section.getType();
        mMenu.setCurrent(section.getId());
        if (!same) {
            showSection(section);
        }
        if (!same || reload) {
            mHandler.removeCallbacks(mLoadSection);
            mHandler.postDelayed(mLoadSection, 50);
        }
        if (same) {
            focusOnContentIfNeeded();
        }
    }

    private void loadSection() {
        if (mCurrent == null || getContext() == null) {
            return;
        }
        focusOnContentIfNeeded();
        mPresenter.onSectionFocused(mCurrent.getId());
        applyPendingItem();
    }

    private void showSection(BrowseSection section) {
        Fragment content;

        if (section == mUpdateSection && FlexUpdate.getFound(requireContext()) != null) {
            content = FlexUpdateFragment.create(FlexUpdate.getFound(requireContext()), mNoticeListener);
        } else if (section.getId() == MediaGroup.TYPE_HOME) {
            content = new FlexHomeFragment();
        } else if (section.getType() == BrowseSection.TYPE_ROW) {
            content = new FlexRowsFragment();
        } else if (section.getType() == BrowseSection.TYPE_SETTINGS_GRID) {
            content = new FlexSettingsFragment();
        } else if (section.getType() == BrowseSection.TYPE_ERROR && section.getData() instanceof ErrorFragmentData) {
            content = FlexErrorFragment.create((ErrorFragmentData) section.getData(), section);
        } else {
            // Grids and whatever SmartTube adds later
            content = new BrowseSectionFragmentFactory().createFragment(new PageRow(new SectionHeaderItem(section)));
        }

        mContent = content;
        attach(content);
    }

    private void attach(Fragment fragment) {
        if (mRoot == null || !Utils.checkActivity(getActivity()) || fragment.isAdded()) {
            return;
        }

        boolean home = fragment instanceof FlexHomeFragment;
        View content = mRoot.findViewById(R.id.flex_content);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) content.getLayoutParams();
        boolean top = mMenuGrid instanceof HorizontalGridView;
        // Home reaches up behind the menu. The others start below it.
        params.topMargin = top && !home ? getResources().getDimensionPixelSize(R.dimen.flex_top_bar) : 0;
        content.setLayoutParams(params);
        if (content.hasFocus()) {
            mFocusOnContent = true;
        }

        FragmentTransaction transaction = getChildFragmentManager().beginTransaction().replace(R.id.flex_content, fragment);
        try {
            transaction.commitNowAllowingStateLoss();
        } catch (IllegalStateException e) { // in the middle of another change
            getChildFragmentManager().beginTransaction().replace(R.id.flex_content, fragment).commitAllowingStateLoss();
        }
    }

    /**
     * SmartTube's grids leave room on top for a title bar that Flex doesn't have.
     */
    private void fixGridPadding(View view) {
        if (view instanceof VerticalGridView) {
            view.setPadding(view.getPaddingLeft(), Math.min(view.getPaddingTop(), dp(GRID_TOP_DP)),
                    view.getPaddingRight(), view.getPaddingBottom());
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                fixGridPadding(group.getChildAt(i));
            }
        }
    }

    /**
     * Brings the section back after an error was shown in its place.
     */
    private void restoreContent() {
        if (mContent != null && !mContent.isAdded()) {
            attach(mContent);
        }
    }

    void replaceWithError(ErrorFragmentData data) {
        mHandler.post(() -> {
            if (getContext() != null && mCurrent != null) {
                mError = FlexErrorFragment.create(data, mCurrent);
                attach(mError);
                focusOnContentIfNeeded();
            }
        });
    }

    private void applyPendingItem() {
        if (!(mContent instanceof VideoSection)) {
            return;
        }
        if (mItemIndex >= 0) {
            ((VideoSection) mContent).setPosition(mItemIndex);
        } else if (mItem != null) {
            ((VideoSection) mContent).selectItem(mItem);
        }
        mItemIndex = -1;
        mItem = null;
    }

    private void focusOnContentIfNeeded() {
        if (mFocusOnContent) {
            mFocusOnContent = false;
            focusOnContent();
        }
    }

    // endregion

    // region BrowseView

    @Override
    public void addSection(int index, BrowseSection section) {
        if (section == null || mMenu == null || (isUpdate(section) && !onUpdateFound(section))) {
            return;
        }
        int existing = mMenu.indexOf(section.getId());
        if (existing != -1) {
            if (index == -1 || existing == index) {
                return;
            }
            mMenu.remove(existing);
        }
        mMenu.add(index, section);
    }

    @Override
    public void removeSection(BrowseSection section) {
        int index = section != null && mMenu != null ? mMenu.indexOf(section.getId()) : -1;
        if (index == -1) {
            return;
        }
        mMenu.remove(index);
        if (isCurrent(section) && mMenu.getItemCount() > 0) { // unpinned while open
            selectSection(Math.min(index, mMenu.getItemCount() - 1), false);
        }
    }

    @Override
    public void removeAllSections() {
        if (mMenu != null) {
            mMenu.clear();
        }
    }

    @Override
    public void selectSection(int index, boolean focusOnContent) {
        if (mMenu == null || index < 0 || mMenu.getItemCount() == 0) {
            return;
        }
        int position = Math.min(index, mMenu.getItemCount() - 1);
        mHandler.removeCallbacks(mOpenSelected);
        mMenuGrid.setSelectedPosition(position);
        mFocusOnContent |= focusOnContent;
        open(mMenu.getSections().get(position), true);
    }

    @Override
    public void updateSection(VideoGroup group) {
        if (group == null) {
            return;
        }
        boolean isChange = group.getAction() != VideoGroup.ACTION_APPEND && group.getAction() != VideoGroup.ACTION_REPLACE;
        if (isChange && mContent != null && !mContent.isAdded()) { // an error is shown, so there's nothing to change
            return;
        }
        restoreContent();
        if (mContent instanceof VideoSection) {
            ((VideoSection) mContent).update(group);
        }
    }

    @Override
    public void updateSection(SettingsGroup group) {
        restoreContent();
        if (group != null && mContent instanceof SettingsSection) {
            List<SettingsItem> items = new ArrayList<>(group.getItems());
            items.add(0, new SettingsItem(getString(R.string.flex_customize), this::openCustomize));
            items.add(new SettingsItem(getString(R.string.flex_import_tile), () -> FlexImport.show(requireContext())));
            ((SettingsSection) mContent).update(SettingsGroup.from(items, group.getCategory()));
        }
    }

    @Override
    public void clearSection(BrowseSection section) {
        if (mContent instanceof Section) {
            ((Section) mContent).clear();
        }
    }

    @Override
    public void selectSectionItem(int index) {
        if (index >= 0) {
            mItemIndex = index;
            mItem = null;
            applyPendingItem();
        }
    }

    @Override
    public void selectSectionItem(Video item) {
        if (item != null) {
            mItem = item;
            mItemIndex = -1;
            applyPendingItem();
        }
    }

    @Override
    public void showError(ErrorFragmentData data) {
        if (isHome()) { // other rows may still be fine
            ((FlexHomeFragment) mContent).setError(data);
            ((FlexHomeFragment) mContent).onFeedDone();
        } else {
            replaceWithError(data);
        }
    }

    @Override
    public void showProgressBar(boolean show) {
        mHandler.post(() -> {
            if (show && !isCovered()) {
                mProgressBar.show();
            } else {
                mProgressBar.hide();
            }
        });
    }

    @Override
    public boolean isProgressBarShowing() {
        return mProgressBar.isShowing();
    }

    @Override
    public void focusOnContent() {
        if (isCovered() || mContent == null) {
            return;
        }
        if (isErrorShown()) {
            mError.requireView().requestFocus();
        } else if (isHome()) {
            ((FlexHomeFragment) mContent).focusRows();
        } else if (mContent instanceof FlexSettingsFragment && mContent.isAdded()) {
            ((FlexSettingsFragment) mContent).focus();
        } else if (mContent.getView() != null) {
            mContent.getView().requestFocus();
        }
    }

    /**
     * SmartTube asks this when a section has finished loading.
     */
    @Override
    public boolean isEmpty() {
        if (isHome()) {
            ((FlexHomeFragment) mContent).onFeedDone();
        }
        return mContent instanceof Section && ((Section) mContent).isEmpty();
    }

    @Override
    public void updateBadge() {
        // Flex has no corner logo
    }

    // endregion

    // region Updates

    private final FlexNoticeView.Listener mNoticeListener = new FlexNoticeView.Listener() {
        @Override
        public void onInstall() {
            FlexUpdate update = FlexUpdate.getFound(requireContext());
            if (update != null) {
                showUpdate(update);
                mUpdate.install();
            }
        }

        @Override
        public void onNews() {
            FlexUpdate update = FlexUpdate.getFound(requireContext());
            if (update != null) {
                showUpdate(update);
            }
        }

        @Override
        public void onLater() {
            FlexUpdate update = FlexUpdate.getFound(requireContext());
            if (update != null) {
                new FlexPrefs(requireContext()).setLater(update.version);
            }
            updateNotice();
            focusOnContent();
        }
    };

    FlexNoticeView.Listener getNoticeListener() {
        return mNoticeListener;
    }

    /** SmartTube adds a section to the menu when it has found one */
    private boolean isUpdate(BrowseSection section) {
        return section.getType() == BrowseSection.TYPE_ERROR && section.getData() instanceof ErrorFragmentData
                && TextUtils.equals(section.getTitle(), getString(R.string.update_found));
    }

    /**
     * @return whether it goes in the menu after all, because there's no home to tell about it
     */
    private boolean onUpdateFound(BrowseSection section) {
        FlexUpdate.setFound(FlexUpdate.from(requireContext(), (ErrorFragmentData) section.getData()));
        mUpdateSection = section;
        updateNotice();
        return mMenu.getItemCount() > 0 && mMenu.indexOf(MediaGroup.TYPE_HOME) == -1 && FlexUpdate.getFound(requireContext()) != null;
    }

    private void updateNotice() {
        if (isHome()) {
            ((FlexHomeFragment) mContent).updateNotice();
        }
        if (mUpdateSection != null && FlexUpdate.getFound(requireContext()) == null) {
            removeSection(mUpdateSection);
        }
    }

    void showUpdate(FlexUpdate update) {
        if (isCovered() || mRoot == null) {
            return;
        }
        mProgressBar.hide();
        mUpdate = new FlexUpdateView(requireContext(), update, this::closeUpdate);
        mRoot.addView(mUpdate, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mUpdate.focusFirst();
    }

    private void closeUpdate() {
        View view = mUpdate;
        mUpdate = null;
        mRoot.removeView(view);
        updateNotice();
        focusOnContent();
    }

    // endregion

    // region Got 30 minutes?

    void openTime() {
        if (isCovered() || mRoot == null) {
            return;
        }
        mProgressBar.hide();
        mTime = new FlexTimeView(requireContext());
        mRoot.addView(mTime, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mTime.focusFirst();
    }

    private void closeTime() {
        FlexTimeView view = mTime;
        mTime = null;
        view.close();
        mRoot.removeView(view);
        focusOnContent();
    }

    // endregion

    // region Customize home

    static FlexBrowseFragment find(Activity activity) {
        Fragment fragment = activity instanceof FragmentActivity ?
                ((FragmentActivity) activity).getSupportFragmentManager().findFragmentById(R.id.main_frame) : null;
        return fragment instanceof FlexBrowseFragment ? (FlexBrowseFragment) fragment : null;
    }

    /** Something fills the screen. Not a good time to change what's behind it. */
    boolean isCovered() {
        return mCustomize != null || mUpdate != null || mTime != null;
    }

    private void openCustomize() {
        if (isCovered() || mRoot == null) {
            return;
        }
        mProgressBar.hide();
        mCustomize = new FlexCustomizeView(requireContext());
        mRoot.addView(mCustomize, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        mCustomize.focusFirst();
    }

    private void closeCustomize() {
        FlexCustomizeView view = mCustomize;
        mCustomize = null;
        boolean recreate = view.needsRecreate();
        boolean menu = view.isMenuChanged();
        boolean menuPlace = view.isMenuPlaceChanged();
        view.save();

        if (recreate || menuPlace) {
            FlexColors.remember(requireContext());
            requireActivity().recreate();
            return;
        }

        mRoot.removeView(view);
        mBar.updateTime();
        if (menu) {
            mPresenter.updateSections();
        }
        focusOnContent();
    }

    // endregion

    @Override
    public void onResume() {
        super.onResume();
        FlexColors.remember(requireContext());
        if (mBar != null) {
            mBar.updateBackground();
        }
        if (!mFirstResume) {
            mPresenter.onViewResumed();
        }
        mFirstResume = false;
    }

    @Override
    public void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mOpenSelected);
        if (mTime != null && mTime.isPlaying()) { // the player is in front of it by now
            closeTime();
        }
        if (!mFirstResume) {
            mPresenter.onViewPaused();
        }
    }

    @Override
    public void onDestroyView() {
        mHandler.removeCallbacksAndMessages(null);
        mCustomize = null;
        mUpdate = null;
        if (mTime != null) {
            mTime.close();
            mTime = null;
        }
        mUpdateSection = null;
        mContent = null;
        mError = null;
        mMenu = null;
        mMenuGrid = null;
        mBar = null;
        mRoot = null;
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mPresenter.onViewDestroyed();
    }

    private int dp(float value) {
        return FlexUi.dp(requireContext(), value);
    }
}
