package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.annotation.SuppressLint;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.GlideBuilder;
import com.bumptech.glide.Registry;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.RequestManager;
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory;
import com.bumptech.glide.load.engine.cache.MemorySizeCalculator;
import com.bumptech.glide.manager.Lifecycle;
import com.bumptech.glide.manager.RequestManagerRetriever.RequestManagerFactory;
import com.bumptech.glide.manager.RequestManagerTreeNode;
import com.bumptech.glide.module.GlideModule;
import com.bumptech.glide.request.BaseRequestOptions;
import com.liskovsoft.sharedutils.mylogger.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Keeps card pictures in memory. SmartTube reads them from the disk each time a card comes into view,
 * which shows as empty cards while scrolling. Named in the manifest.
 */
@SuppressWarnings("deprecation")
public class FlexGlideModule implements GlideModule {
    private static final String TAG = FlexGlideModule.class.getSimpleName();
    private static final float MEMORY_SCREENS = 4;
    private static final int DISK_BYTES = 60 * 1024 * 1024;

    @Override
    public void applyOptions(@NonNull Context context, @NonNull GlideBuilder builder) {
        builder.setMemorySizeCalculator(new MemorySizeCalculator.Builder(context).setMemoryCacheScreens(MEMORY_SCREENS));
        try { // not open to modules
            Method method = GlideBuilder.class.getDeclaredMethod("setRequestManagerFactory", RequestManagerFactory.class);
            method.setAccessible(true);
            method.invoke(builder, (RequestManagerFactory) Manager::new);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.e(TAG, "Pictures won't be kept in memory: %s", e.getMessage());
        }
    }

    /**
     * SmartTube's own module sets a disk cache of 10 MB after this one had its turn. Home alone can fill that.
     */
    @Override
    public void registerComponents(@NonNull Context context, @NonNull Glide glide, @NonNull Registry registry) {
        try {
            Object engine = read(glide, "engine");
            Object provider = read(engine, "diskCacheProvider");
            Field factory = provider.getClass().getDeclaredField("factory");
            factory.setAccessible(true);
            factory.set(provider, new InternalCacheDiskCacheFactory(context, DISK_BYTES));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.e(TAG, "The disk cache stays small: %s", e.getMessage());
        }
    }

    private static Object read(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static class Manager extends RequestManager {
        Manager(@NonNull Glide glide, @NonNull Lifecycle lifecycle, @NonNull RequestManagerTreeNode treeNode, @NonNull Context context) {
            super(glide, lifecycle, treeNode, context);
        }

        @NonNull
        @Override
        public <T> RequestBuilder<T> as(@NonNull Class<T> resourceClass) {
            return new Request<>(glide, this, resourceClass, context);
        }
    }

    @SuppressLint("CheckResult")
    private static class Request<T> extends RequestBuilder<T> {
        private boolean mAnimated;

        Request(@NonNull Glide glide, RequestManager manager, Class<T> type, Context context) {
            super(glide, manager, type, context);
        }

        @NonNull
        @Override
        public RequestBuilder<T> load(@Nullable String url) {
            mAnimated = url != null && url.contains("/an_webp/"); // these have to start from the beginning
            return super.load(url);
        }

        @NonNull
        @Override
        public RequestBuilder<T> apply(@NonNull BaseRequestOptions<?> options) {
            RequestBuilder<T> result = super.apply(options);
            return mAnimated ? result : result.skipMemoryCache(false);
        }
    }
}
