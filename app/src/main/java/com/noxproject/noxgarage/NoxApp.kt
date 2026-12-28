package com.noxproject.noxgarage

import com.noxproject.noxgarage.i18n.Lang
import android.app.Application
import com.noxproject.noxgarage.alarm.Alarms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
        // Read before anything draws or rings, so it starts in the chosen language.
        Lang.hindi = runBlocking { repository.prefs.settings.first().hindi }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            combine(repository.vehicles, repository.compliance, repository.prefs.settings.map { Triple(it.alarms, it.leadDays, it.hindi) }.distinctUntilChanged()) { v, c, a ->
                Triple(v.map { Triple(it.id, it.name, it.archived) }, c, a)
            }.distinctUntilChanged().collect {
                // Also covers a restored backup; rings are rewritten in the new language.
                Lang.hindi = it.third.third
                runCatching { Alarms.sync(this@NoxApp) }
            }
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
            else add(GifDecoder.Factory())
        }
        .build()
}
