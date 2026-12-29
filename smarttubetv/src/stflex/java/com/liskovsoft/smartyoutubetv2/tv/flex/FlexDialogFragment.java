package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.app.Fragment;
import android.content.Context;
import android.graphics.Outline;
import android.os.Build;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.dialogs.AppDialogFragment;

import java.util.List;

/**
 * SmartTube's panels, floating at the side of the screen. What's in them and what it does is still up to SmartTube.
 */
@SuppressWarnings("deprecation")
public class FlexDialogFragment extends AppDialogFragment {
    private static final int BEHIND = 0x8C000000;
    private List<OptionCategory> mCategories;
    private CharSequence mTitle;

    @Override
    public void show(List<OptionCategory> categories, CharSequence title, boolean isExpandable, boolean isTransparent, boolean isOverlay, int id) {
        mCategories = categories;
        mTitle = title;
        if (getView() != null && !isTransparent && !isTransparent()) { // the see-through ones are notices over a video
            floatPanel(getView().findViewById(R.id.settings_preference_fragment_container));
        }
        super.show(categories, title, isExpandable, isTransparent, isOverlay, id);
    }

    /** SmartTube's list of options makes way for Flex's */
    @Override
    public void startPreferenceFragment(@NonNull Fragment fragment) {
        if (fragment instanceof AppPreferenceFragment && !isTransparent()) {
            FlexPanelFragment panel = new FlexPanelFragment();
            panel.setCategories(mCategories);
            panel.setTitle(mTitle);
            panel.setVideo(getVideo());
            fragment = panel;
        }
        super.startPreferenceFragment(fragment);
    }

    private void floatPanel(View box) {
        if (box == null || box.getTag() == this) { // done before
            return;
        }
        box.setTag(this);
        Activity activity = getActivity();
        int radius = dp(21);
        int margin = dp(18);
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) box.getLayoutParams();
        params.width = dp(400);
        params.setMargins(margin, margin, margin, margin);
        box.setLayoutParams(params);
        box.setBackground(FlexUi.shape(FlexColors.fromPanel(activity).floating, radius));
        if (Build.VERSION.SDK_INT >= 21) {
            box.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            box.setClipToOutline(true);
        }
        if (!FlexDay.isPlayerInFront()) { // a video stays as it is
            activity.findViewById(android.R.id.content).setBackgroundColor(BEHIND);
        }

        ViewGroup pages = (ViewGroup) box;
        for (int i = 0; i < pages.getChildCount(); i++) {
            stylePage(pages.getChildAt(i));
        }
        pages.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                stylePage(child);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
            }
        });
    }

    /** Every page has a title and a list, or something else below it. The panel itself is the background. */
    private void stylePage(View page) {
        Context context = page.getContext();
        FlexColors colors = FlexColors.fromPanel(context);
        clearBackground(page);
        clearBackground(page.findViewById(R.id.main_frame));
        clearBackground(page.findViewById(R.id.decor_title_container));
        TextView title = page.findViewById(R.id.decor_title);
        if (title != null) {
            title.setTypeface(FlexColors.font(context, true));
            title.setTextColor(colors.text);
            title.setTextSize(20);
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) title.getLayoutParams();
            params.setMargins(dp(24), dp(16), dp(24), dp(6));
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            title.setLayoutParams(params);
        }
        TextView message = page.findViewById(android.R.id.message);
        if (message != null) {
            message.setTypeface(FlexColors.font(context, false));
            message.setTextColor(colors.dimText);
            message.setPadding(dp(24), dp(6), dp(24), dp(18));
        }
        styleList(page);
    }

    private void styleList(View view) {
        if (view instanceof VerticalGridView) {
            view.setPadding(dp(10), dp(10), dp(10), dp(12));
            ((VerticalGridView) view).setClipToPadding(false);
            ((VerticalGridView) view).setItemSpacing(dp(2));
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                styleList(group.getChildAt(i));
            }
        }
    }

    private static void clearBackground(View view) {
        if (view != null) {
            view.setBackground(null);
            if (Build.VERSION.SDK_INT >= 21) {
                view.setElevation(0);
            }
        }
    }

    private int dp(float value) {
        return FlexUi.dp(getActivity(), value);
    }

    /** @return the video whose menu this is, or null */
    private Video getVideo() {
        Video video = VideoMenuPresenter.sVideoHolder.get();
        return video != null && !TextUtils.isEmpty(video.getTitle()) && TextUtils.equals(video.getTitle(), mTitle) ? video : null;
    }
}
