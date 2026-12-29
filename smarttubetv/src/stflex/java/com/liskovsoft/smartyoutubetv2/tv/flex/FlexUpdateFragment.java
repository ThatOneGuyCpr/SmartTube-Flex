package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

/**
 * The update in a section of the menu, for those who turned Home off and have nowhere else to see it.
 */
public class FlexUpdateFragment extends Fragment {
    private FlexUpdate mUpdate;
    private FlexNoticeView.Listener mListener;

    static FlexUpdateFragment create(FlexUpdate update, FlexNoticeView.Listener listener) {
        FlexUpdateFragment result = new FlexUpdateFragment();
        result.mUpdate = update;
        result.mListener = listener;
        return result;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        FrameLayout result = new FrameLayout(requireContext());
        if (mUpdate != null) {
            FlexNoticeView notice = new FlexNoticeView(requireContext(), mListener);
            notice.show(mUpdate);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                    FlexUi.dp(requireContext(), FlexNoticeView.HEIGHT_DP));
            int side = FlexUi.dp(requireContext(), 44);
            params.setMargins(side, FlexUi.dp(requireContext(), 20), side, 0);
            result.addView(notice, params);
        }
        return result;
    }
}
