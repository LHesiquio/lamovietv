package com.lamovie.tv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.size.Precision
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File

class App : Application(), ImageLoaderFactory {
    lateinit var http: OkHttpClient
        private set

    override fun onCreate() {
        super.onCreate()
        val httpCache = Cache(File(cacheDir, "http_cache"), 20L * 1024L * 1024L) // 20MB cap
        http = OkHttpClient.Builder().cache(httpCache).build()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(http)
            .precision(Precision.INEXACT) // decode near view size, not full source
            .bitmapFactoryMaxParallelism(2) // leave CPU headroom for UI/scrolling on TV boxes
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.15).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(100L * 1024L * 1024L) // 100MB cap
                    .build()
            }
            .build()
    }
}
