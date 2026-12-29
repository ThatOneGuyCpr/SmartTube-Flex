package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.request.transition.Transition;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs one of the {@link FlexSavers}, on the whole screen or in a preview.
 */
class FlexSaverView extends View {
    private static final float LONGEST_STEP = 0.1f; // seconds. After a hiccup it carries on from where it was.
    private final List<Target<Bitmap>> mTargets = new ArrayList<>();
    private FlexSavers.Saver mSaver;
    private long mDrawnMs;

    FlexSaverView(Context context) {
        super(context);
        setBackgroundColor(0xFF000000);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * @param video what's in front, or null
     */
    void start(String kind, @Nullable Video video) {
        stop();
        List<Video> seen = FlexSavers.seen();
        if (video == null || video.getCardImageUrl() == null) {
            video = seen.isEmpty() ? null : seen.get(seen.size() - 1);
        }
        FlexSavers.Saver saver = FlexSavers.create(getContext(), kind);
        if (saver.wantsWall() && seen.size() < FlexSavers.WALL_MIN_PICTURES) { // too few to fill a wall
            saver = FlexSavers.create(getContext(), FlexSavers.THUMB);
        }
        mSaver = saver;
        mSaver.video = video;
        mDrawnMs = 0;
        measureSaver();
        if (getWidth() > 0) {
            load();
        }
        invalidate();
    }

    void stop() {
        mSaver = null;
        Context context = getContext();
        if (Utils.checkActivity(activity(context))) {
            for (Target<Bitmap> target : mTargets) {
                Glide.with(context).clear(target);
            }
        }
        mTargets.clear();
        invalidate();
    }

    boolean isRunning() {
        return mSaver != null;
    }

    private void measureSaver() {
        if (mSaver != null && getHeight() > 0) {
            mSaver.density = getHeight() / FlexSavers.HEIGHT;
            mSaver.width = getWidth() / mSaver.density;
            mSaver.onSize();
        }
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        boolean waiting = mSaver != null && oldWidth == 0;
        measureSaver();
        if (waiting) {
            load();
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (mSaver == null || getHeight() == 0) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        float seconds = mDrawnMs == 0 ? 0 : Math.min(LONGEST_STEP, (now - mDrawnMs) / 1_000f);
        mDrawnMs = now;
        canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        canvas.scale(mSaver.density, mSaver.density);
        mSaver.draw(canvas, seconds);
        canvas.restore();
        postInvalidateOnAnimation();
    }

    // region Pictures

    private void load() {
        FlexSavers.Saver saver = mSaver;
        if (saver.wantsPicture() && saver.video != null) {
            load(saver.video, FlexSavers.THUMB_WIDTH, FlexSavers.THUMB_HEIGHT, 14, picture -> saver.picture = picture);
        }
        if (saver.wantsWall()) {
            for (Video video : FlexSavers.seen()) {
                load(video, FlexSavers.WALL_WIDTH, FlexSavers.WALL_HEIGHT, 9, saver.pictures::add);
            }
        }
    }

    private interface OnPicture {
        void onPicture(Bitmap picture);
    }

    private void load(Video video, float width, float height, float corners, OnPicture callback) {
        if (video.getCardImageUrl() == null || !Utils.checkActivity(activity(getContext()))) {
            return;
        }
        int w = Math.max(1, Math.round(width * mSaver.density));
        int h = Math.max(1, Math.round(height * mSaver.density));
        float radius = corners * mSaver.density;
        mTargets.add(Glide.with(getContext()).asBitmap().load(video.getCardImageUrl())
                .disallowHardwareConfig() // it's drawn into another one below
                .into(new CustomTarget<Bitmap>(w, h) {
                    @Override
                    public void onResourceReady(@NonNull Bitmap picture, @Nullable Transition<? super Bitmap> transition) {
                        callback.onPicture(fit(picture, w, h, radius));
                    }

                    @Override
                    public void onLoadCleared(@Nullable Drawable placeholder) {
                        // The copy is the saver's own
                    }
                }));
    }

    /** Fills the size, with round corners, so that nothing has to be cut while it moves */
    static Bitmap fit(Bitmap picture, int width, int height, float radius) {
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float scale = Math.max(width / (float) picture.getWidth(), height / (float) picture.getHeight());
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate((width - picture.getWidth() * scale) / 2, (height - picture.getHeight() * scale) / 2);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        new Canvas(result).drawRoundRect(new RectF(0, 0, width, height), radius, radius, paint);
        return result;
    }

    // endregion

    private static Activity activity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mSaver = null;
    }
}
