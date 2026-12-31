package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.locale.LocaleUtility;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.LanguageSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.common.DataChangeBase.OnDataChange;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.time.DateTimeView;

/**
 * Search, account, language, background video and clock. Follows SmartTube's own switches for each.
 */
@SuppressLint("ViewConstructor")
class FlexBarView extends LinearLayout implements OnDataChange, AccountChangeListener {
    private static final int ICON_DP = 36;
    private final FlexColors mColors;
    private final ImageView mSearch;
    private final View mTime;
    private final ImageView mAccount;
    private final ImageView mLanguage;
    private final TextView mBackground;
    private final DateTimeView mClock;
    private final Runnable mUpdateAccount = this::updateAccount;

    /** Asking the whole bar to take the focus on the way up would pick the last one. */
    View getFirstButton() {
        for (int i = 0; i < getChildCount(); i++) {
            if (getChildAt(i).getVisibility() == VISIBLE && getChildAt(i).isFocusable()) {
                return getChildAt(i);
            }
        }
        return null;
    }

    View getLastButton() {
        for (int i = getChildCount() - 1; i >= 0; i--) {
            if (getChildAt(i).getVisibility() == VISIBLE && getChildAt(i).isFocusable()) {
                return getChildAt(i);
            }
        }
        return null;
    }

    FlexBarView(Context context, FlexColors colors, boolean side) {
        super(context);
        mColors = colors;
        setGravity(Gravity.CENTER_VERTICAL);

        mSearch = addIcon(R.drawable.lb_ic_in_app_search, R.string.settings_search);
        mSearch.setOnClickListener(v -> SearchPresenter.instance(getContext()).startSearch(null));

        if (side) { // there's no room for another icon, but there is for a line with its name
            TextView time = FlexUi.button(context, colors, 13);
            time.setText(R.string.flex_time);
            mTime = time;
        } else {
            mTime = addIcon(R.drawable.flex_ic_time, R.string.flex_time);
        }
        mTime.setOnClickListener(v -> {
            FlexBrowseFragment browse = FlexBrowseFragment.find((Activity) getContext());
            if (browse != null) {
                browse.openTime();
            }
        });

        mAccount = addIcon(R.drawable.browse_title_account, R.string.settings_accounts);
        mAccount.setOnClickListener(v -> AccountSelectionPresenter.instance(getContext()).nextAccountOrDialog());
        mAccount.setOnLongClickListener(v -> {
            AccountSettingsPresenter.instance(getContext()).show();
            return true;
        });

        mLanguage = addIcon(R.drawable.search_bar_language_orb, R.string.settings_language_country);
        mLanguage.setOnClickListener(v -> LanguageSettingsPresenter.instance(getContext()).show());

        mBackground = FlexUi.button(context, colors, 13);
        mBackground.setMaxWidth(FlexUi.dp(context, 180));
        mBackground.setContentDescription(context.getString(R.string.return_to_background_video));
        mBackground.setOnClickListener(v -> ViewManager.instance(getContext()).startView(PlaybackView.class));
        if (!side) {
            addView(mBackground, params(LayoutParams.WRAP_CONTENT));
        }

        mClock = new DateTimeView(context);
        mClock.showDate(false);
        mClock.showTime(true);
        mClock.onTickle(); // drop the date it starts with
        mClock.setTypeface(FlexColors.font(context, true));
        mClock.setTextSize(18);
        mClock.setSingleLine(true);
        mClock.setTextColor(colors.text);
        LayoutParams clock = params(LayoutParams.WRAP_CONTENT);
        clock.height = LayoutParams.WRAP_CONTENT;
        clock.leftMargin = FlexUi.dp(context, 16);
        addView(mClock, clock);

        update();
    }

    private ImageView addIcon(int iconResId, int labelResId) {
        ImageView view = FlexUi.iconButton(getContext(), mColors, iconResId, getContext().getString(labelResId));
        addView(view, params(FlexUi.dp(getContext(), ICON_DP)));
        return view;
    }

    private LayoutParams params(int width) {
        LayoutParams result = new LayoutParams(width, FlexUi.dp(getContext(), ICON_DP));
        result.leftMargin = FlexUi.dp(getContext(), 8);
        return result;
    }

    /**
     * With the menu on the side, this button gets a line of its own.
     */
    TextView getBackgroundButton() {
        return mBackground;
    }

    /** So does this one */
    View getTimeButton() {
        return mTime;
    }

    void updateTime() {
        show(mTime, new FlexPrefs(getContext()).isTimeButton());
    }

    private void update() {
        MainUIData data = MainUIData.instance(getContext());
        show(mSearch, data.isTopButtonEnabled(MainUIData.TOP_BUTTON_SEARCH));
        show(mAccount, data.isTopButtonEnabled(MainUIData.TOP_BUTTON_BROWSE_ACCOUNTS));
        show(mLanguage, data.isTopButtonEnabled(MainUIData.TOP_BUTTON_CHANGE_LANGUAGE));
        show(mClock, GeneralData.instance(getContext()).isGlobalClockEnabled());
        updateTime();
        updateBackground();
        updateLanguage();
        // SmartTube needs a moment after the start to know the avatar
        removeCallbacks(mUpdateAccount);
        postDelayed(mUpdateAccount, 1_000);
    }

    private static void show(View view, boolean visible) {
        view.setVisibility(visible ? VISIBLE : GONE);
    }

    void updateBackground() {
        PlaybackPresenter presenter = PlaybackPresenter.instance(getContext());
        boolean running = presenter.isRunningInBackground();
        show(mBackground, running);
        if (running) {
            Video video = presenter.getVideo();
            mBackground.setText(video != null && !TextUtils.isEmpty(video.getTitle()) ?
                    video.getTitle() : getContext().getString(R.string.return_to_background_video));
        }
    }

    private void updateAccount() {
        Account account = MediaServiceManager.instance().getSelectedAccount();
        String url = account != null ? account.getAvatarImageUrl() : null;
        if (url != null) {
            loadPicture(mAccount, url);
            String name = account.getName() != null ? account.getName() : account.getEmail();
            mAccount.setContentDescription(name);
        } else {
            if (!(getContext() instanceof Activity) || Utils.checkActivity((Activity) getContext())) {
                Glide.with(getContext()).clear(mAccount); // the last account's picture may still be on its way
            }
            mAccount.setImageResource(R.drawable.browse_title_account);
            mAccount.setColorFilter(mAccount.isFocused() ? mColors.onAccent : mColors.text);
            mAccount.setPadding(padding(8), padding(8), padding(8), padding(8));
        }
    }

    private void updateLanguage() {
        if (mLanguage.getVisibility() == VISIBLE) {
            loadPicture(mLanguage, Utils.getCountryFlagUrl(LocaleUtility.getCurrentLocale(getContext()).getCountry()));
        }
    }

    private void loadPicture(ImageView view, String url) {
        Context context = getContext();
        if (context instanceof Activity && Utils.checkActivity((Activity) context)) {
            view.clearColorFilter();
            view.setPadding(padding(3), padding(3), padding(3), padding(3)); // the focus color shows as a ring
            Glide.with(context).load(url).circleCrop().into(view);
        }
    }

    private int padding(int dp) {
        return FlexUi.dp(getContext(), dp);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        MainUIData.instance(getContext()).setOnChange(this);
        MediaServiceManager.instance().addAccountListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mUpdateAccount);
        MainUIData.instance(getContext()).removeOnChange(this);
        MediaServiceManager.instance().removeAccountListener(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus) { // a dialog or the small player was closed
            update();
        }
    }

    @Override
    public void onDataChange() {
        update();
    }

    @Override
    public void onAccountChanged(Account account) {
        updateAccount();
    }
}
