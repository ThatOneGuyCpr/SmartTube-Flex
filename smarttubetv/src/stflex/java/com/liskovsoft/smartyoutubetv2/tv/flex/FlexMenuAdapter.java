package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.KeyHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.List;

/**
 * SmartTube's sections, pinned channels included, as a row of names on top or as a list with icons on the side.
 */
class FlexMenuAdapter extends RecyclerView.Adapter<FlexMenuAdapter.Holder> {
    private final List<BrowseSection> mSections = new ArrayList<>();
    private final FlexColors mColors;
    private final boolean mSide;
    private final Listener mListener;
    private int mCurrentId = Integer.MIN_VALUE;
    private boolean mInUse;

    interface Listener {
        void onClick(BrowseSection section);
        void onLongClick(BrowseSection section);
    }

    FlexMenuAdapter(FlexColors colors, boolean side, Listener listener) {
        mColors = colors;
        mSide = side;
        mListener = listener;
    }

    List<BrowseSection> getSections() {
        return mSections;
    }

    int indexOf(int sectionId) {
        for (int i = 0; i < mSections.size(); i++) {
            if (mSections.get(i).getId() == sectionId) {
                return i;
            }
        }
        return -1;
    }

    void add(int index, BrowseSection section) {
        int position = index < 0 || index > mSections.size() ? mSections.size() : index;
        mSections.add(position, section);
        notifyItemInserted(position);
    }

    void remove(int position) {
        mSections.remove(position);
        notifyItemRemoved(position);
    }

    void clear() {
        mSections.clear();
        notifyDataSetChanged();
    }

    /**
     * While focus is in the menu, or on the buttons next to it, only what's in focus stands out.
     * The open section is marked once focus is somewhere else.
     */
    void setInUse(ViewGroup menu, boolean inUse) {
        if (mInUse != inUse) {
            mInUse = inUse;
            for (int i = 0; i < menu.getChildCount(); i++) {
                View child = menu.getChildAt(i);
                if (child instanceof ItemView) {
                    child.setActivated(isMarked((ItemView) child));
                }
            }
        }
    }

    private boolean isMarked(ItemView view) {
        return !mInUse && view.sectionId == mCurrentId;
    }

    void setCurrent(int sectionId) {
        if (mCurrentId != sectionId) {
            int previous = indexOf(mCurrentId);
            mCurrentId = sectionId;
            int current = indexOf(sectionId);
            // A payload keeps the same view, so focus stays put
            if (previous != -1) {
                notifyItemChanged(previous, this);
            }
            if (current != -1) {
                notifyItemChanged(current, this);
            }
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(new ItemView(parent.getContext(), mColors, mSide));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        BrowseSection section = mSections.get(position);
        ItemView view = holder.view;

        view.sectionId = section.getId();
        view.setActivated(isMarked(view));
        view.label.setText(section.getTitle());
        if (mSide) {
            bindIcon(view, section);
        }

        view.setOnClickListener(v -> mListener.onClick(section));
        view.setOnLongClickListener(v -> {
            mListener.onLongClick(section);
            return true;
        });
        view.setOnKeyListener((v, keyCode, event) -> {
            if (KeyHelpers.isMenuKey(keyCode) && event.getAction() == KeyEvent.ACTION_DOWN) {
                mListener.onLongClick(section);
            }
            return false;
        });
    }

    private void bindIcon(ItemView view, BrowseSection section) {
        Context context = view.getContext();
        boolean picture = !TextUtils.isEmpty(section.getIconUrl());
        view.tinted = !picture;
        view.tint();

        if (context instanceof Activity && !Utils.checkActivity((Activity) context)) {
            return;
        }

        if (picture) {
            Glide.with(context).load(section.getIconUrl()).circleCrop().into(view.icon);
        } else {
            Glide.with(context).clear(view.icon);
            if (section.getResId() > 0) {
                view.icon.setImageResource(section.getResId());
            } else {
                view.icon.setImageDrawable(null);
            }
        }
    }

    @Override
    public int getItemCount() {
        return mSections.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemView view;

        Holder(ItemView view) {
            super(view);
            this.view = view;
        }
    }

    static class ItemView extends LinearLayout {
        final TextView label;
        final ImageView icon;
        boolean tinted = true;
        int sectionId;
        private final FlexColors mColors;

        ItemView(Context context, FlexColors colors, boolean side) {
            super(context);
            mColors = colors;
            float radius = FlexUi.dp(context, 20);
            setBackground(FlexUi.states(
                    FlexUi.shape(colors.accent, radius), FlexUi.shape(colors.text, radius), FlexUi.shape(0, radius)));
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(FlexUi.dp(context, side ? 10 : 14), 0, FlexUi.dp(context, side ? 10 : 14), 0);
            setFocusable(true);
            setFocusableInTouchMode(true);
            setLayoutParams(new ViewGroup.LayoutParams(
                    side ? LayoutParams.MATCH_PARENT : LayoutParams.WRAP_CONTENT, FlexUi.dp(context, side ? 40 : 36)));

            icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (side) {
                LayoutParams params = new LayoutParams(FlexUi.dp(context, 20), FlexUi.dp(context, 20));
                params.rightMargin = FlexUi.dp(context, 12);
                addView(icon, params);
            }

            label = FlexUi.text(context, 14, true, colors.dimText);
            label.setTextColor(FlexUi.colors(colors.onAccent, colors.background, colors.dimText));
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setMaxWidth(FlexUi.dp(context, side ? 140 : 180));
            label.setDuplicateParentStateEnabled(true);
            icon.setMinimumWidth(FlexUi.dp(context, 20));
            addView(label);
        }

        void tint() {
            if (icon == null) { // called by the parent's constructor
                return;
            }
            if (!tinted) {
                icon.clearColorFilter();
            } else if (isFocused()) {
                icon.setColorFilter(mColors.onAccent);
            } else {
                icon.setColorFilter(isActivated() ? mColors.background : mColors.dimText);
            }
        }

        @Override
        protected void drawableStateChanged() {
            super.drawableStateChanged();
            tint();
        }
    }
}
