package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.TextUtils;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything in SmartTube that wants a panel asks here. Some of it has a page of its own in Flex.
 */
class FlexDialogPresenter extends AppDialogPresenter {
    private static final String TAG = FlexDialogPresenter.class.getSimpleName();

    /** Settings, which shows some panels as a part of its own page */
    interface Page {
        void show(CharSequence title, List<OptionCategory> options, List<Runnable> onFinish);
    }

    private Page mPage;
    private boolean mIsPageLate;

    private FlexDialogPresenter(Context context) {
        super(context);
    }

    /** Before SmartTube makes its own */
    @SuppressLint("StaticFieldLeak")
    static void install(Context context) {
        try {
            Field instance = AppDialogPresenter.class.getDeclaredField("sInstance");
            instance.setAccessible(true);
            instance.set(null, new FlexDialogPresenter(context));
        } catch (ReflectiveOperationException e) {
            Log.e(TAG, "Panels stay SmartTube's: %s", e.getMessage());
        }
    }

    /**
     * @param isLate whether the panel may come a moment after it's asked for. Only the accounts do that.
     * @return whether there's one already
     */
    static boolean capture(Context context, Runnable showPanel, boolean isLate, Page page) {
        AppDialogPresenter instance = AppDialogPresenter.instance(context);
        if (!(instance instanceof FlexDialogPresenter)) {
            return false;
        }
        FlexDialogPresenter presenter = (FlexDialogPresenter) instance;
        presenter.forget(); // nothing left over from something else
        presenter.mPage = page;
        presenter.mIsPageLate = isLate;
        showPanel.run();
        boolean found = presenter.mPage != page;
        if (!isLate) {
            presenter.mPage = null;
        }
        return found;
    }

    static void stopCapture() {
        AppDialogPresenter instance = AppDialogPresenter.instance(null);
        if (instance instanceof FlexDialogPresenter) {
            ((FlexDialogPresenter) instance).mPage = null;
        }
    }

    @Override
    public void showDialog(CharSequence title, Runnable onFinish) {
        List<OptionCategory> categories = getCategories();
        if (mPage != null && (!mIsPageLate || isAccounts(categories))) {
            Page page = mPage;
            mPage = null;
            List<Runnable> actions = new ArrayList<>();
            if (onFinish != null) {
                actions.add(onFinish);
            }
            forget();
            page.show(title, categories, actions);
            return;
        }
        FlexUpdate update = getUpdate(categories, title);
        BrowseView browse = BrowsePresenter.instance(getContext()).getView();
        if (update != null && browse instanceof FlexBrowseFragment) {
            forget();
            closeDialog(); // it was asked for from one
            if (onFinish != null) {
                onFinish.run();
            }
            ((FlexBrowseFragment) browse).showUpdate(update);
            return;
        }
        super.showDialog(title, onFinish);
    }

    private boolean isAccounts(List<OptionCategory> categories) {
        String signIn = getContext().getString(R.string.dialog_add_account);
        for (OptionCategory category : categories) {
            if (category.type == OptionCategory.TYPE_SINGLE_BUTTON && signIn.contentEquals(category.options.get(0).getTitle())) {
                return true;
            }
        }
        return false;
    }

    /** A button to install it, and then what's new */
    private FlexUpdate getUpdate(List<OptionCategory> categories, CharSequence title) {
        if (categories == null || categories.size() != 2 || title == null || categories.get(1).type != OptionCategory.TYPE_STRING_LIST) {
            return null;
        }
        OptionCategory button = categories.get(0);
        if (button.type != OptionCategory.TYPE_SINGLE_BUTTON
                || !TextUtils.equals(button.options.get(0).getTitle(), getContext().getString(R.string.install_update))) {
            return null;
        }
        List<String> changes = new ArrayList<>();
        for (OptionItem change : categories.get(1).options) {
            changes.add(change.getTitle().toString());
        }
        return new FlexUpdate(FlexUpdate.version(getContext(), title), changes, () -> button.options.get(0).onSelect(true));
    }

    @SuppressWarnings("unchecked")
    private List<OptionCategory> getCategories() {
        return (List<OptionCategory>) Helpers.getField(this, "mCategories");
    }

    private void forget() {
        Helpers.setField(this, "mCategories", new ArrayList<OptionCategory>());
    }
}
