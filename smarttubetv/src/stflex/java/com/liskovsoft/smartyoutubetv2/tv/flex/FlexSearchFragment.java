package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;
import android.text.TextUtils;

import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ObjectAdapter;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.search.tags.SearchTagsFragment;

/**
 * SmartTube's search, with something to pick from before anything is typed.
 */
public class FlexSearchFragment extends SearchTagsFragment {
    private VideoCardPresenter mCards;
    private FlexRowsLoader mLoader;
    private VideoGroupObjectAdapter mVideos;
    private boolean mLoading;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        mCards = new VideoCardPresenter();
        mCards.setOnItemViewLongPressedListener((holder, item) -> {
            if (item instanceof Video) {
                SearchPresenter.instance(getContext()).onVideoItemLongClicked((Video) item);
            }
        });
        mLoader = new FlexRowsLoader(requireContext(),
                new BrowseSection(MediaGroup.TYPE_SEARCH, getString(R.string.flex_search), BrowseSection.TYPE_ROW, 0));
    }

    @Override
    public void onDestroy() {
        mLoader.dispose();
        super.onDestroy();
    }

    @Override
    protected void loadSearchTags(String query) {
        super.loadSearchTags(query); // starts with an empty page
        if (TextUtils.isEmpty(query)) {
            showVideos();
        }
    }

    /** The suggestions come without a title. For an empty field they're the searches before this one. */
    @Override
    protected void attachAdapter(int index, ObjectAdapter adapter) {
        if (!isBlank()) {
            super.attachAdapter(index, adapter);
        } else if (adapter.size() > 0) {
            attachAdapter(index, new HeaderItem(getString(R.string.flex_search_last)), adapter);
        }
    }

    private void showVideos() {
        if (mVideos != null) {
            attachVideos();
        } else if (!mLoading) {
            mLoading = true;
            mLoader.load(FlexPrefs.ROW_CATCH_UP, group -> {
                if (group != null) {
                    onVideos(group);
                } else {
                    mLoader.load(FlexPrefs.ROW_CONTINUE, this::onVideos);
                }
            });
        }
    }

    private void onVideos(VideoGroup group) {
        mLoading = false;
        if (group != null && getContext() != null) {
            mVideos = new VideoGroupObjectAdapter(group, mCards);
            attachVideos();
        }
    }

    private void attachVideos() {
        if (isBlank() && mVideos.size() > 0) {
            attachAdapter(getResultsAdapter().size(), new HeaderItem(getString(R.string.flex_search_watched)), mVideos);
        }
    }

    private boolean isBlank() {
        return getView() == null || TextUtils.isEmpty(getSearchText());
    }

    /** Clearing the results clears every list of videos, this one too */
    @Override
    public void clearSearch() {
        super.clearSearch();
        if (mVideos != null && isBlank()) {
            attachVideos();
        }
    }
}
