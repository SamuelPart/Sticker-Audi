package com.samuelpart.stickeraudi

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.video.VideoFrameDecoder
import com.samuelpart.stickeraudi.data.repository.LocalPacks
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.*

@HiltAndroidApp
class StickerApplication : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(AnimatedImageDecoder.Factory())
            add(VideoFrameDecoder.Factory())
        }.build()

    @Inject lateinit var packs: LocalPacks
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch { packs.clean() }
    }
}
