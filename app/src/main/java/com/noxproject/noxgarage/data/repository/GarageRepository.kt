package com.noxproject.noxgarage.data.repository

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.NoxDatabase
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.network.FuelRate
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

    suspend fun saveVehicle(vehicle: VehicleEntity) { dao.save(vehicle) }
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
