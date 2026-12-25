package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultipleRowsFragment;

/**
 * SmartTube's video rows, placed by Flex. Used by home and by every other section made of rows.
 */
public class FlexRowsFragment extends MultipleRowsFragment {
    private static final int TITLE_SPACE_DP = 40;

    @Override
    protected VideoGroupPresenter getMainPresenter() {
        Fragment parent = getParentFragment();
        return parent instanceof FlexHomeFragment ?
                ((FlexHomeFragment) parent).getRowsPresenter() : BrowsePresenter.instance(getContext());
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Leave room for the title above the row in focus
        setAlignment((int) (TITLE_SPACE_DP * getResources().getDisplayMetrics().density));
        setExpand(true);
    }

    public int getRowCount() {
        return getAdapter() != null ? getAdapter().size() : 0;
    }

    public boolean isReady() {
        return getAdapter() != null;
    }
}
