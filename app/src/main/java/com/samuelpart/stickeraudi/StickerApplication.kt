package com.samuelpart.stickeraudi

import android.app.Application
import com.samuelpart.stickeraudi.data.repository.LocalPacks
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.*

@HiltAndroidApp
class StickerApplication : Application() {
    @Inject lateinit var packs: LocalPacks
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch { packs.clean() }
    }
}
