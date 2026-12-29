package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.MultipleRowsFragment;

/**
 * SmartTube's video rows, placed by Flex. Used by home and by every other section made of rows.
 */
public class FlexRowsFragment extends MultipleRowsFragment {
    private static final int TITLE_SPACE_DP = 40;
    private FlexPreload mPreload;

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

        // The row below is built ahead of time, and the pictures for a few more
        VerticalGridView grid = getVerticalGridView();
        if (grid != null) {
            grid.setExtraLayoutSpace(getResources().getDisplayMetrics().heightPixels / 2);
            mPreload = new FlexPreload(requireActivity());
            grid.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
                @Override
                public void onChildViewHolderSelected(@NonNull RecyclerView parent, RecyclerView.ViewHolder child, int position, int subposition) {
                    if (getAdapter() != null && position >= 0 && mPreload != null) {
                        mPreload.onRow(getAdapter(), position);
                    }
                }
            });
        }
    }

    @Override
    public void onDestroyView() {
        if (mPreload != null) {
            mPreload.cancel();
            mPreload = null;
        }
        super.onDestroyView();
    }

    /** Rows arrive one by one while the first is already in focus. */
    @Override
    public void update(VideoGroup group) {
        super.update(group);
        FlexSavers.note(group.getVideos());
        if (mPreload != null && getAdapter() != null && group.getAction() == VideoGroup.ACTION_APPEND) {
            mPreload.onRow(getAdapter(), Math.max(0, getSelectedPosition()));
        }
    }

    public int getRowCount() {
        return getAdapter() != null ? getAdapter().size() : 0;
    }

    public boolean isReady() {
        return getAdapter() != null;
    }
}
