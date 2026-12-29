package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.content.Context;
import android.graphics.Outline;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.PasswordError;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * A section with nothing to show: what would be here, and what to do about it.
 */
public class FlexErrorFragment extends Fragment {
    private static final int PICTURES = 3;
    private ErrorFragmentData mData;
    private BrowseSection mSection;
    private FlexColors mColors;
    private LinearLayout mButtons;

    static FlexErrorFragment create(ErrorFragmentData data, BrowseSection section) {
        FlexErrorFragment result = new FlexErrorFragment();
        result.mData = data;
        result.mSection = section;
        return result;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        Context context = requireContext();
        mColors = FlexColors.from(context);
        LinearLayout page = new LinearLayout(context);
        page.setGravity(Gravity.CENTER_VERTICAL);
        int margin = getResources().getDimensionPixelSize(R.dimen.flex_margin);
        // As far from the bottom as from the menu on top
        page.setPadding(margin, 0, margin, new FlexPrefs(context).isSideMenu() ? 0 : dp(34));
        if (mData == null || mSection == null) {
            return page;
        }

        LinearLayout left = new LinearLayout(context);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView title = FlexUi.text(context, 31, true, mColors.text);
        title.setLineSpacing(0, 1.1f);
        left.addView(title);
        TextView text = FlexUi.text(context, 15.5f, false, mColors.dimText);
        text.setLineSpacing(0, 1.4f);
        left.addView(text, below(14));
        mButtons = new LinearLayout(context);
        left.addView(mButtons, below(26));
        page.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(getPicture(context));

        fill(title, text);
        if (canHide()) {
            addButton(getString(R.string.flex_hide_section), this::hide);
        }
        return page;
    }

    private void fill(TextView title, TextView text) {
        String action = mData.getActionText();
        if (mData instanceof SignInError) {
            int[] texts = texts(mSection.getId());
            title.setText(texts[0]);
            text.setText(texts[1]);
        } else if (mData instanceof PasswordError) {
            title.setText(R.string.flex_empty_password);
            text.setText(R.string.flex_empty_password_text);
        } else {
            String message = mData.getMessage();
            boolean usual = message == null || message.equals(getString(R.string.msg_cant_load_content));
            title.setText(usual ? R.string.flex_empty : R.string.flex_empty_failed);
            if (usual) {
                text.setText(R.string.flex_empty_text);
            } else {
                text.setText(FlexPanelFragment.firstLine(message)); // the rest is for programmers
                text.setTextSize(14);
                text.setMaxLines(5);
                text.setEllipsize(TextUtils.TruncateAt.END);
            }
        }
        if (action != null) {
            // SmartTube writes this one in capitals
            addButton(action.equals(getString(R.string.action_signin)) ? getString(R.string.flex_sign_in) : action, () -> mData.onAction());
        }
        if (mData instanceof CategoryEmptyError) {
            addButton(getString(R.string.flex_try_again), () -> BrowsePresenter.instance(getContext()).refresh());
        }
    }

    private static int[] texts(int sectionId) {
        switch (sectionId) {
            case MediaGroup.TYPE_SUBSCRIPTIONS:
                return new int[]{R.string.flex_empty_subscriptions, R.string.flex_empty_subscriptions_text};
            case MediaGroup.TYPE_HISTORY:
                return new int[]{R.string.flex_empty_history, R.string.flex_empty_history_text};
            case MediaGroup.TYPE_USER_PLAYLISTS:
                return new int[]{R.string.flex_empty_playlists, R.string.flex_empty_playlists_text};
            case MediaGroup.TYPE_CHANNEL_UPLOADS:
                return new int[]{R.string.flex_empty_channels, R.string.flex_empty_channels_text};
            case MediaGroup.TYPE_MY_VIDEOS:
                return new int[]{R.string.flex_empty_videos, R.string.flex_empty_videos_text};
            case MediaGroup.TYPE_NOTIFICATIONS:
                return new int[]{R.string.flex_empty_notifications, R.string.flex_empty_notifications_text};
            default:
                return new int[]{R.string.flex_empty_signed_out, R.string.flex_empty_signed_out_text};
        }
    }

    /** Not a pinned channel, which would be gone for good, and not the way back in */
    private boolean canHide() {
        return !(mData instanceof PasswordError) && mSection.getId() != MediaGroup.TYPE_SETTINGS && mSection.getId() != MediaGroup.TYPE_HOME
                && SidebarService.instance(getContext()).getDefaultSections().containsValue(mSection.getId());
    }

    private void hide() {
        MessageHelpers.showLongMessage(getContext(), getString(R.string.flex_hidden, mSection.getTitle()));
        BrowsePresenter.instance(getContext()).enableSection(mSection.getId(), false);
    }

    private void addButton(String name, Runnable onClick) {
        TextView button = FlexUi.button(requireContext(), mColors, 14.5f);
        button.setText(name);
        button.setOnClickListener(v -> onClick.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
        params.leftMargin = mButtons.getChildCount() > 0 ? dp(10) : 0;
        mButtons.addView(button, params);
    }

    /** The last videos played here, or the section's icon */
    private View getPicture(Context context) {
        FrameLayout result = new FrameLayout(context);
        List<String> pictures = new ArrayList<>();
        VideoStateService service = VideoStateService.instance(context);
        List<State> states = service != null && !(mData instanceof PasswordError) ? new ArrayList<>(service.getStates()) : new ArrayList<>();
        for (int i = states.size() - 1; i >= 0 && pictures.size() < PICTURES; i--) {
            Video video = states.get(i).video;
            if (video != null && video.getCardImageUrl() != null) {
                pictures.add(video.getCardImageUrl());
            }
        }

        if (pictures.isEmpty()) {
            ImageView icon = new ImageView(context);
            if (mSection.getResId() > 0) {
                icon.setImageResource(mSection.getResId());
            }
            icon.setColorFilter(mColors.dimText);
            icon.setBackground(FlexUi.shape(mColors.panel, dp(100)));
            int padding = dp(60);
            icon.setPadding(padding, padding, padding, padding);
            result.addView(icon, new FrameLayout.LayoutParams(dp(200), dp(200), Gravity.CENTER));
        }
        for (int i = pictures.size() - 1; i >= 0; i--) { // the first one in front
            ImageView picture = new ImageView(context);
            picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
            picture.setBackgroundColor(mColors.background);
            picture.setAlpha(i == 0 ? 1 : i == 1 ? 0.6f : 0.3f);
            if (Build.VERSION.SDK_INT >= 21) {
                picture.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
                    }
                });
                picture.setClipToOutline(true);
            }
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(286 - i * 14), dp(161 - i * 8));
            params.leftMargin = dp(i * 46);
            params.topMargin = dp((pictures.size() - 1 - i) * 68);
            result.addView(picture, params);
            Glide.with(this).load(pictures.get(i)).apply(ViewUtil.glideOptions()).into(picture);
        }
        result.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(352), dp(pictures.isEmpty() ? 200 : 161 + (pictures.size() - 1) * 68));
        params.leftMargin = dp(40);
        result.setLayoutParams(params);
        return result;
    }

    private LinearLayout.LayoutParams below(int topDp) {
        LinearLayout.LayoutParams result = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        result.topMargin = dp(topDp);
        return result;
    }

    private int dp(float value) {
        return FlexUi.dp(requireContext(), value);
    }
}
