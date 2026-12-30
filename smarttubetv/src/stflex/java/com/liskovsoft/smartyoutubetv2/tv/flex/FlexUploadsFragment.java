package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelUploadsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.channeluploads.ChannelUploadsFragment;

import java.util.List;

/**
 * A playlist's or channel's videos in a grid, with a name on top.
 */
public class FlexUploadsFragment extends ChannelUploadsFragment {
    private static final int HEADER_DP = 124;
    private static final int MENU_CLOSE_MS = 400;
    private FlexHeaderView mHeader;
    private FlexPage mPage;
    private TextView mHome;
    private TextView mRearrange;
    private FlexMover mMover;
    /** The playlist that's being shown, if it's the person's own */
    private String mOwnId;
    private String mAskedId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View grid = super.onCreateView(inflater, container, savedInstanceState);
        mHeader = new FlexHeaderView(requireContext(), false);
        mHome = mHeader.addButton(R.string.flex_add_home, this::toggleHome);
        mRearrange = mHeader.addButton(R.string.flex_rearrange, () -> mMover.setOn(!mMover.isOn()));
        mPage = new FlexPage(requireContext(), mHeader, FlexUi.dp(requireContext(), HEADER_DP), grid, this::isOnTop);
        mMover = new FlexMover(mPage, new MoverHost());
        mPage.setKeys(mMover::onKey);
        mAskedId = null;
        mOwnId = null;
        showRearrange();
        return mPage;
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        showHeader(null);
    }

    private boolean isOnTop() {
        int position = mMover != null && mMover.isHolding() ? mMover.getHeldPosition() : getPosition();
        return getBrowseGrid() == null || position < Math.max(1, getGridPresenter().getNumberOfColumns());
    }

    @Override
    public void clear() {
        if (mMover != null) {
            mMover.reset();
        }
        super.clear();
        if (mPage != null) {
            mPage.slide(false);
            mHeader.setArt(null, null);
            showHeader(null);
        }
    }

    @Override
    public void update(VideoGroup group) {
        if (mMover != null && group != null && group.getAction() == VideoGroup.ACTION_REPLACE) {
            mMover.reset();
        }
        super.update(group);
        if (mMover != null && group != null && group.getAction() != VideoGroup.ACTION_SYNC) {
            findOwner();
        }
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

    // region Rearranging

    /** Only the person's own playlists can be changed */
    private void findOwner() {
        String playlistId = null;
        String videoId = null;
        List<Video> videos = ((VideoGroupObjectAdapter) getAdapter()).getAll();
        for (Video video : videos) {
            if (video.videoId != null && video.getPlaylistId() != null) {
                playlistId = video.getPlaylistId();
                videoId = video.videoId;
                break;
            }
        }
        if (playlistId == null || videos.size() < 2) {
            mAskedId = null;
            mOwnId = null;
            showRearrange();
        } else if (!playlistId.equals(mAskedId)) {
            mAskedId = playlistId;
            mOwnId = null;
            showRearrange();
            String asked = playlistId;
            FlexPlaylistOrder.canChange(playlistId, videoId, can -> {
                if (can && asked.equals(mAskedId) && mPage != null) {
                    mOwnId = asked;
                    showRearrange();
                }
            });
        }
    }

    private void showRearrange() {
        mRearrange.setVisibility(mOwnId != null ? View.VISIBLE : View.GONE);
        mRearrange.setText(mMover.isOn() ? R.string.flex_move_done : R.string.flex_rearrange);
    }

    /** SmartTube's menu for a video, and in the person's own playlists also what it takes to move it */
    @Override
    protected VideoGroupPresenter getMainPresenter() {
        VideoGroupPresenter presenter = super.getMainPresenter();
        return new VideoGroupPresenter() {
            @Override
            public void onVideoItemSelected(Video item) {
                presenter.onVideoItemSelected(item);
            }

            @Override
            public void onVideoItemClicked(Video item) {
                presenter.onVideoItemClicked(item);
            }

            @Override
            public void onVideoItemLongClicked(Video item) {
                if (mOwnId != null && mMover != null) {
                    addToMenu(R.string.flex_move, () -> mMover.moveOne(item));
                    if (((VideoGroupObjectAdapter) getAdapter()).indexOf(item) > 0) {
                        addToMenu(R.string.flex_move_top, () -> mMover.moveToTop(item));
                    }
                }
                presenter.onVideoItemLongClicked(item);
            }

            @Override
            public void onScrollEnd(Video item) {
                presenter.onScrollEnd(item);
            }

            @Override
            public boolean hasPendingActions() {
                return presenter.hasPendingActions();
            }
        };
    }

    private void addToMenu(int nameResId, Runnable action) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
        dialog.appendSingleButton(UiOptionItem.from(getString(nameResId), option -> {
            dialog.closeDialog();
            mPage.postDelayed(() -> { // once this page is back in front
                if (mPage != null && mOwnId != null) {
                    action.run();
                }
            }, MENU_CLOSE_MS);
        }));
    }

    private class MoverHost implements FlexMover.Host {
        @Override
        public VerticalGridView getGrid() {
            return getBrowseGrid();
        }

        @Override
        public VideoGroupObjectAdapter getVideos() {
            return (VideoGroupObjectAdapter) getAdapter();
        }

        @Override
        public int getColumns() {
            return Math.max(1, getGridPresenter().getNumberOfColumns());
        }

        @Override
        public String getPlaylistId() {
            return mOwnId;
        }

        @Override
        public void loadMore() {
            ChannelUploadsPresenter presenter = ChannelUploadsPresenter.instance(getContext());
            if (!presenter.hasPendingActions() && getVideos().size() > 0) {
                presenter.onScrollEnd((Video) getVideos().get(getVideos().size() - 1));
            }
        }

        @Override
        public void reload() {
            int position = getPosition();
            ChannelUploadsPresenter.instance(getContext()).refresh();
            setPosition(position);
        }

        @Override
        public void onChanged() {
            if (mPage != null) {
                showRearrange();
                if (getBrowseGrid() != null && getBrowseGrid().hasFocus()) {
                    mPage.slide(!isOnTop());
                }
            }
        }
    }

    // endregion

    @Override
    public void onDestroyView() {
        mMover.reset();
        mMover = null;
        mHeader = null;
        mPage = null;
        super.onDestroyView();
    }
}
