package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.VerticalGridView;

import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.channel.ChannelFragment;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ChannelHeaderPresenter.ChannelHeaderCallback;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import io.reactivex.disposables.Disposable;

/**
 * A channel's page with a proper header. SmartTube's own search row is replaced by the header's buttons.
 */
public class FlexChannelFragment extends ChannelFragment {
    private static final String TAG = FlexChannelFragment.class.getSimpleName();
    private static final int HEADER_DP = 208;
    private static final int TITLE_SPACE_DP = 40;
    private static final int METADATA_TRIES = 3;
    private static final int FOCUS_FRAMES = 60;
    /** What ChannelPresenter gives its search results */
    private static final int SEARCH_ID = 112;
    private ChannelHeaderCallback mSearch;
    private FlexHeaderView mHeader;
    private FlexPage mPage;
    private TextView mSubscribe;
    private TextView mHome;
    private Disposable mMetadataAction;
    private int mTries;
    private boolean mSubscribed;
    private boolean mHasArt;
    private String mQuery;
    private String mName;
    private String mPicture;

    /** Null if it's turned off in SmartTube's settings. */
    @Override
    protected void addHeader(ChannelHeaderCallback callback) {
        mSearch = callback;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rows = super.onCreateView(inflater, container, savedInstanceState);
        mHeader = new FlexHeaderView(requireContext(), true);
        mSubscribe = mHeader.addButton(R.string.flex_subscribe, this::toggleSubscribed);
        mSubscribe.setVisibility(View.GONE);
        if (mSearch != null) {
            mHeader.addButton(R.string.flex_search, () -> mHeader.askForText(text -> {
                mQuery = text;
                mSearch.onSearchSubmit(text);
            }));
            mHeader.addButton(R.string.flex_sort, () -> mSearch.onSearchSettingsClicked());
        }
        mHome = mHeader.addButton(R.string.flex_add_home, this::toggleHome);
        mPage = new FlexPage(requireContext(), mHeader, FlexUi.dp(requireContext(), HEADER_DP), rows, () -> getSelectedPosition() <= 0);
        reset();
        return mPage;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setAlignment(FlexUi.dp(requireContext(), TITLE_SPACE_DP));
        setExpand(true);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!mHeader.closeField()) {
                    setEnabled(false); // let the activity handle it
                    requireActivity().onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

    private ChannelPresenter getPresenter() {
        return ChannelPresenter.instance(getContext());
    }

    @Override
    public void clear() {
        super.clear();
        reset();
    }

    private void reset() {
        RxHelper.disposeActions(mMetadataAction);
        mTries = 0;
        mHasArt = false;
        mQuery = null;
        mPicture = null;
        if (mHeader == null) {
            return;
        }
        mPage.slide(false);
        mHeader.setArt(null, null);
        mHeader.setPicture(null);
        mHeader.setDetails(null);
        mSubscribe.setVisibility(View.GONE);

        Video channel = getPresenter().getChannel();
        String id = getPresenter().getChannelId();
        mName = channel == null ? (Helpers.startsWith(id, "@") ? id : null) : channel.isChannel() ? channel.getTitle() : channel.getAuthor();
        mHeader.setTitle(mName);
        if (channel != null && channel.isChannel() && channel.getCardImageUrl() != null) {
            mPicture = channel.getCardImageUrl();
            mHeader.setPicture(mPicture);
        }
        if (channel != null) {
            mHeader.setDetails(channel.subscriberCount);
        }
        updateHome();
    }

    @Override
    public void update(VideoGroup group) {
        if (mQuery != null && group != null && group.getId() == SEARCH_ID && group.getAction() == VideoGroup.ACTION_REPLACE) { // the results have no title
            group.setTitle(getString(R.string.flex_results, mQuery));
        }
        super.update(group);
        if (mHeader == null || group == null || group.getVideos() == null || group.getAction() == VideoGroup.ACTION_SYNC) {
            return;
        }
        for (Video video : group.getVideos()) {
            if (video.hasVideo()) {
                if (!mHasArt) {
                    mHasArt = true;
                    mHeader.setArt("https://i.ytimg.com/vi/" + video.videoId + "/hq720.jpg", video.getCardImageUrl());
                }
                loadDetails(video);
                break;
            }
        }
    }

    /**
     * YouTube's channel rows have no details of the channel itself. Any of its videos does.
     */
    private void loadDetails(Video video) {
        if (mTries >= METADATA_TRIES || RxHelper.isAnyActionRunning(mMetadataAction)) {
            return;
        }
        mTries++;
        mMetadataAction = getService().getMetadataObserve(video.videoId).subscribe(
                this::showDetails,
                error -> Log.e(TAG, "Channel details error: %s", error.getMessage()));
    }

    private void showDetails(MediaItemMetadata metadata) {
        String id = getPresenter().getChannelId();
        if (mHeader == null || metadata == null
                || (id != null && !id.startsWith("@") && !Helpers.equals(id, metadata.getChannelId()))) {
            return; // a video from someone else's playlist
        }
        mTries = METADATA_TRIES;
        if (metadata.getAuthor() != null) {
            mName = metadata.getAuthor();
            mHeader.setTitle(mName);
        }
        if (metadata.getAuthorImageUrl() != null) {
            mPicture = metadata.getAuthorImageUrl();
            mHeader.setPicture(mPicture);
        }
        if (metadata.getSubscriberCount() != null) {
            mHeader.setDetails(metadata.getSubscriberCount());
        }
        mSubscribed = metadata.isSubscribed();
        mSubscribe.setText(mSubscribed ? R.string.flex_subscribed : R.string.flex_subscribe);
        mSubscribe.setVisibility(YouTubeServiceManager.instance().getSignInService().isSigned() ? View.VISIBLE : View.GONE);
        updateHome();
    }

    private void toggleSubscribed() {
        String id = getPresenter().getChannelId();
        if (id == null) {
            return;
        }
        mSubscribed = !mSubscribed;
        RxHelper.execute(mSubscribed ? getService().subscribeObserve(id) : getService().unsubscribeObserve(id));
        mSubscribe.setText(mSubscribed ? R.string.flex_subscribed : R.string.flex_subscribe);
        MessageHelpers.showMessage(getContext(), mSubscribed ? R.string.subscribed_to_channel : R.string.unsubscribed_from_channel);
    }

    private Video asRow() {
        String id = getPresenter().getChannelId();
        if (id == null || id.startsWith("@") || mName == null) {
            return null;
        }
        Video result = new Video();
        result.channelId = id;
        result.title = mName;
        result.cardImageUrl = mPicture;
        return result;
    }

    private void updateHome() {
        Video row = asRow();
        mHome.setVisibility(row != null ? View.VISIBLE : View.GONE);
        if (row != null) {
            mHome.setText(FlexOwnRows.isOnHome(requireContext(), row) ? R.string.flex_remove_home : R.string.flex_add_home);
        }
    }

    private void toggleHome() {
        Video row = asRow();
        if (row != null) {
            FlexOwnRows.toggle(requireContext(), row);
            updateHome();
        }
    }

    /**
     * The rows below move down first, and the grid's selection with them. Changing it any sooner counts that twice.
     */
    private void focusOnResults(int frames) {
        VerticalGridView grid = getVerticalGridView();
        if (grid == null || frames == 0) {
            return;
        }
        grid.postOnAnimation(() -> {
            if (grid.hasPendingAdapterUpdates() || grid.isLayoutRequested()) {
                focusOnResults(frames - 1);
            } else if (grid.getSelectedPosition() != 0) {
                grid.setSelectedPosition(0);
                focusOnResults(frames - 1);
            } else if (!grid.hasFocus()) {
                grid.requestFocus();
                focusOnResults(frames - 1);
            } else if (mPage != null) {
                mPage.slide(false);
            }
        });
    }

    /**
     * SmartTube counts its search row when it goes to the results.
     */
    @Override
    public void setPosition(int index) {
        if (mQuery != null && index == 1) {
            focusOnResults(FOCUS_FRAMES);
            return;
        }
        super.setPosition(index);
    }

    private static MediaItemService getService() {
        return YouTubeServiceManager.instance().getMediaItemService();
    }

    @Override
    public void onDestroyView() {
        RxHelper.disposeActions(mMetadataAction);
        mHeader = null;
        mPage = null;
        super.onDestroyView();
    }
}
