package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Pair;

import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ObjectAdapter;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.ShortsCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Gets the pictures of the next rows before they scroll into view.
 */
class FlexPreload {
    private static final int ROWS = 3;
    private static final int MARGIN = 1; // cards past the edge
    private static final int DELAY_MS = 150;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Activity mActivity;

    FlexPreload(Activity activity) {
        mActivity = activity;
    }

    void cancel() {
        mHandler.removeCallbacksAndMessages(null);
    }

    /**
     * @param position the row in focus
     */
    void onRow(ObjectAdapter rows, int position) {
        cancel();
        mHandler.postDelayed(() -> {
            if (!Utils.checkActivity(mActivity)) {
                return;
            }
            for (int i = position + 1; i <= position + ROWS && i < rows.size(); i++) {
                Object row = rows.get(i);
                if (row instanceof ListRow) {
                    load(((ListRow) row).getAdapter());
                }
            }
        }, DELAY_MS);
    }

    /** The same request a card makes, or the picture would be loaded twice. */
    @SuppressLint("CheckResult")
    private void load(ObjectAdapter cards) {
        if (cards == null || cards.size() == 0) {
            return;
        }
        MainUIData data = MainUIData.instance(mActivity);
        boolean shorts = cards.getPresenter(cards.get(0)) instanceof ShortsCardPresenter;
        Pair<Integer, Integer> size = GridFragmentHelper.getCardDimensPx(mActivity,
                shorts ? R.dimen.shorts_card_width : R.dimen.card_width,
                shorts ? R.dimen.shorts_card_height : R.dimen.card_height, data.getVideoGridScale());
        int count = mActivity.getResources().getDisplayMetrics().widthPixels / Math.max(1, size.first) + 1 + MARGIN;
        for (int i = 0; i < count && i < cards.size(); i++) {
            if (cards.get(i) instanceof Video) {
                Glide.with(mActivity)
                        .load(ClickbaitRemover.updateThumbnail((Video) cards.get(i), data.getThumbQuality()))
                        .apply(ViewUtil.glideOptions())
                        .override(size.first, size.second)
                        .diskCacheStrategy(Build.VERSION.SDK_INT > 21 ? DiskCacheStrategy.ALL : DiskCacheStrategy.NONE)
                        .optionalCenterCrop()
                        .preload(size.first, size.second);
            }
        }
    }
}
