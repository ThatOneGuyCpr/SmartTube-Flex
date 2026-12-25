package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.channeluploads.ChannelUploadsFragment;

/**
 * A playlist's or channel's videos in a grid, with a name on top.
 */
public class FlexUploadsFragment extends ChannelUploadsFragment {
    private static final int HEADER_DP = 124;
    private FlexHeaderView mHeader;
    private FlexPage mPage;
    private TextView mHome;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View grid = super.onCreateView(inflater, container, savedInstanceState);
        mHeader = new FlexHeaderView(requireContext(), false);
        mHome = mHeader.addButton(R.string.flex_add_home, this::toggleHome);
        mPage = new FlexPage(requireContext(), mHeader, FlexUi.dp(requireContext(), HEADER_DP), grid, this::isOnTop);
        return mPage;
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        showHeader(null);
    }

    private boolean isOnTop() {
        return getBrowseGrid() == null || getPosition() < Math.max(1, getGridPresenter().getNumberOfColumns());
    }

    @Override
    public void clear() {
        super.clear();
        if (mPage != null) {
            mPage.slide(false);
            mHeader.setArt(null, null);
            showHeader(null);
        }
    }

    @Override
    public void update(VideoGroup group) {
        super.update(group);
        if (mHeader != null && group != null && group.getAction() != VideoGroup.ACTION_SYNC) {
            showHeader(group);
        }
    }

    private void showHeader(VideoGroup group) {
        Video channel = ChannelUploadsPresenter.instance(getContext()).getChannel();
        String title = channel != null && FlexOwnRows.title(channel) != null ? FlexOwnRows.title(channel) : group != null ? group.getTitle() : null;
        mHeader.setTitle(title);
        if (group != null && group.getVideos() != null && !group.getVideos().isEmpty()) {
            Video first = group.getVideos().get(0);
            mHeader.setArt(first.hasVideo() ? "https://i.ytimg.com/vi/" + first.videoId + "/hq720.jpg" : first.getCardImageUrl(),
                    first.getCardImageUrl());
        }
        boolean canAdd = channel != null && (channel.hasPlaylist() || channel.hasChannel() || channel.hasReloadPageKey());
        mHome.setVisibility(canAdd ? View.VISIBLE : View.GONE);
        if (canAdd) {
            mHome.setText(FlexOwnRows.isOnHome(requireContext(), channel) ? R.string.flex_remove_home : R.string.flex_add_home);
        }
    }

    private void toggleHome() {
        Video channel = ChannelUploadsPresenter.instance(getContext()).getChannel();
        if (channel != null) {
            boolean on = FlexOwnRows.toggle(requireContext(), channel);
            mHome.setText(on ? R.string.flex_remove_home : R.string.flex_add_home);
        }
    }

    @Override
    public void onDestroyView() {
        mHeader = null;
        mPage = null;
        super.onDestroyView();
    }
}
