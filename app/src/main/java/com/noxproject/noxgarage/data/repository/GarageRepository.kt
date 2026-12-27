package com.noxproject.noxgarage.data.repository

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.NoxDatabase
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.network.FuelRate
import com.noxproject.noxgarage.data.network.OpenMeteo
import com.noxproject.noxgarage.data.network.Place
import com.noxproject.noxgarage.data.network.Wikipedia
import com.noxproject.noxgarage.data.network.httpGet
import com.noxproject.noxgarage.data.network.httpText
import com.noxproject.noxgarage.data.prefs.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class GarageRepository(private val context: Context) {
    private val dao = NoxDatabase.create(context).dao()
    val prefs = Prefs(context)

    val vehicles = dao.vehicles()
    val fuelLogs = dao.fuelLogs()

    /** Returns the row id, for new and existing vehicles alike. */
    suspend fun saveVehicle(vehicle: VehicleEntity): Long {
        val id = dao.save(vehicle)
        return if (vehicle.id != 0L) vehicle.id else id
    }

    private suspend fun offline() = prefs.settings.first().offlineOnly

    /** Best effort: any failure, or Offline Only Mode, leaves the drawn silhouette in place. */
    suspend fun fetchPhoto(vehicleId: Long, wikiTitle: String): Unit = withContext(Dispatchers.IO) {
        if (offline()) return@withContext
        try {
            val summary = Wikipedia.parseSummary(httpText(Wikipedia.summaryUrl(wikiTitle)))
            val url = summary.imageUrl ?: return@withContext
            if (!Wikipedia.looksLikeVehicle(summary.description) || !Wikipedia.isFreeImage(url)) return@withContext
            if (offline()) return@withContext
            val credit = Wikipedia.parseCredit(httpText(Wikipedia.creditUrl(Wikipedia.fileName(url))))
            if (offline()) return@withContext
            val file = File(context.filesDir, "media_${UUID.randomUUID()}.jpg")
            var saved = false
            try {
                fun download(from: String) = httpGet(from) { input -> file.outputStream().use { input.copyTo(it) } }
                try {
                    download(Wikipedia.larger(url))
                } catch (e: Exception) {
                    if (offline()) return@withContext
                    download(url) // The original is smaller than the size asked for.
                }
                saved = dao.attachPhoto(vehicleId, file.absolutePath, credit) > 0
            } finally {
                if (!saved) file.delete()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The photo is optional.
        }
    }

    /** Null when offline, or when the search fails. */
    suspend fun searchPlaces(query: String): List<Place>? = withContext(Dispatchers.IO) {
        if (offline()) return@withContext null
        try {
            OpenMeteo.parsePlaces(httpText(OpenMeteo.searchUrl(query)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** At most one call per 45 minutes unless forced. Only the city's coordinates are sent. */
    suspend fun refreshWeather(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val settings = prefs.settings.first()
        val latitude = settings.latitude ?: return@withContext false
        val longitude = settings.longitude ?: return@withContext false
        val now = System.currentTimeMillis()
        val fresh = now - settings.forecastAt in 0 until 45 * 60_000L
        if (settings.offlineOnly || (!force && fresh)) return@withContext false
        try {
            val json = httpText(OpenMeteo.forecastUrl(latitude, longitude))
            OpenMeteo.parseForecast(json, now / 1000)
            prefs.cacheForecast(json, now)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }
    suspend fun setOdometer(id: Long, odometer: Int) = dao.setOdometer(id, odometer)

    suspend fun deleteVehicle(vehicle: VehicleEntity) {
        dao.deleteVehicle(vehicle.id)
        vehicle.mediaPath?.let { File(it).delete() }
    }

    suspend fun saveLog(log: FuelLogEntity) {
        dao.save(log)
        dao.raiseOdometer(log.vehicleId, log.odometer)
    }

    suspend fun deleteLog(id: Long) = dao.deleteLog(id)

    /** Copies a picked image into app storage so it survives without the original. */
    suspend fun importMedia(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val ext = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(context.contentResolver.getType(uri)) ?: "jpg"
            val file = File(context.filesDir, "media_${UUID.randomUUID()}.$ext")
            context.contentResolver.openInputStream(uri)!!.use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            file.absolutePath
        }.getOrNull()
    }

    /** At most one download a day, none in Offline Only mode. A failure keeps the old cache. */
    suspend fun refreshPrices(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val settings = prefs.settings.first()
        val now = System.currentTimeMillis()
        val due = FuelRate.shouldFetch(settings.offlineOnly, settings.priceFetchedAt, now)
        if (settings.offlineOnly || (!force && !due)) return@withContext false
        try {
            val json = FuelRate.download()
            require(FuelRate.parse(json).isNotEmpty())
            prefs.cacheFeed(json, now)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }
}
