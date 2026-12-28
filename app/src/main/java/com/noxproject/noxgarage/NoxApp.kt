package com.noxproject.noxgarage

import android.app.Application
import com.noxproject.noxgarage.alarm.Alarms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import com.noxproject.noxgarage.data.repository.GarageRepository

class NoxApp : Application(), ImageLoaderFactory {
    val repository by lazy { GarageRepository(this) }

    // Keeps the scheduled alarms in step with whatever changes.
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            combine(repository.vehicles, repository.compliance, repository.prefs.settings.map { it.alarms to it.leadDays }.distinctUntilChanged()) { v, c, a ->
                Triple(v.map { Triple(it.id, it.name, it.archived) }, c, a)
            }.distinctUntilChanged().collect { runCatching { Alarms.sync(this@NoxApp) } }
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
            else add(GifDecoder.Factory())
        }
        .build()
}
