package com.lumi.app

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toOkioPath

/**
 * LUMI application entry point.
 */
@HiltAndroidApp
class LumiApp : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
    }

    /**
     * Global Coil image loader configuration.
     */
    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .crossfade(true)
            .crossfade(300)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(128 * 1024 * 1024) // 128 MB
                    .build()
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(512 * 1024 * 1024) // 512 MB
                    .build()
            }
            .build()
    }
}
