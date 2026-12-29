package com.noxproject.noxgarage.data.repository

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.data.media.Cutout
import android.content.Context
import com.noxproject.noxgarage.alarm.AlarmPlan
import com.noxproject.noxgarage.alarm.Ring
import com.noxproject.noxgarage.data.backup.Backup
import org.json.JSONObject
import java.time.ZoneId
import android.net.Uri
import android.webkit.MimeTypeMap
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.NoxDatabase
import com.noxproject.noxgarage.data.db.ComplianceEntity
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.ModEntity
import com.noxproject.noxgarage.data.db.NoteEntity
import com.noxproject.noxgarage.data.db.PartEntity
import com.noxproject.noxgarage.data.db.ServiceLogEntity
import com.noxproject.noxgarage.data.network.FuelCity
import com.noxproject.noxgarage.data.network.OpenFuel
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.network.FuelRate
import com.noxproject.noxgarage.data.network.OpenMeteo
import com.noxproject.noxgarage.data.network.Place
import com.noxproject.noxgarage.data.network.httpText
import com.noxproject.noxgarage.data.prefs.Prefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class GarageRepository(private val context: Context) {
    private val database = NoxDatabase.create(context)
    private val dao = database.dao()
    val prefs = Prefs(context)

    val vehicles = dao.vehicles()
    val fuelLogs = dao.fuelLogs()

    /** Returns the row id, for new and existing vehicles alike. */
    suspend fun saveVehicle(vehicle: VehicleEntity): Long {
        val oldModel = vehicles.first().find { it.id == vehicle.id }?.modelPath
        if (oldModel != null && oldModel != vehicle.modelPath) File(oldModel).delete()
        val id = dao.save(vehicle)
        return if (vehicle.id != 0L) vehicle.id else id
    }

    private suspend fun offline() = prefs.settings.first().offlineOnly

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
        val receipts = fuelLogs.first().filter { it.vehicleId == vehicle.id }.mapNotNull { it.receiptPath }
        dao.deleteVehicle(vehicle.id)
        receipts.forEach { File(it).delete() }
        vehicle.mediaPath?.let { File(it).delete() }
        vehicle.modelPath?.let { File(it).delete() }
    }

    suspend fun saveLog(log: FuelLogEntity) {
        val replaced = fuelLogs.first().find { it.id == log.id }?.receiptPath
        dao.save(log)
        if (replaced != null && replaced != log.receiptPath) File(replaced).delete()
        dao.raiseOdometer(log.vehicleId, log.odometer)
    }

    suspend fun deleteLog(id: Long) {
        val receipt = fuelLogs.first().find { it.id == id }?.receiptPath
        dao.deleteLog(id)
        receipt?.let { File(it).delete() }
    }

    suspend fun removeBackground(path: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            Result.success(Cutout.remove(context, path, prefs.settings.first().offlineOnly))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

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

    /** Copies a .glb into app storage, after checking that it is one and not too big to show. */
    suspend fun importModel(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, "media_${UUID.randomUUID()}.glb")
        runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= 60L * 1024 * 1024) { tr("The file is over 60 MB.", "फ़ाइल 60 MB से बड़ी है।") }
                        output.write(buffer, 0, read)
                    }
                }
            }
            val magic = ByteArray(4)
            file.inputStream().use { it.read(magic) }
            require(magic.decodeToString() == "glTF") { tr("That is not a .glb (3D model) file.", "यह .glb (3D मॉडल) फ़ाइल नहीं है।") }
            file.absolutePath
        }.onFailure { file.delete() }
    }

    /** At most one download a day, none in Offline Only mode. A failure keeps the old cache.
     *  Returns null on success or when nothing was due, else why it failed. */
    suspend fun refreshPrices(force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val settings = prefs.settings.first()
        val now = System.currentTimeMillis()
        if (settings.offlineOnly) return@withContext tr("Offline Only Mode (no internet) is on.", "“सिर्फ़ ऑफ़लाइन” (बिना इंटरनेट) चालू है।")
        val due = force || settings.districtFeed == null || FuelRate.shouldFetch(false, settings.priceFetchedAt, now)
        if (!due) return@withContext null
        var error: String? = null
        fun fetch(url: String, parse: (String) -> List<FuelCity>): String? = try {
            httpText(url).also { require(parse(it).isNotEmpty()) { tr("No cities in the list", "सूची में कोई शहर नहीं") } }
        } catch (e: Exception) {
            error = "${e.javaClass.simpleName}: ${e.message.orEmpty().take(100)}"
            null
        }
        val main = fetch(FuelRate.ENDPOINT, FuelRate::parse)
        val district = fetch(OpenFuel.ENDPOINT) { OpenFuel.parse(it) }
        if (main != null || district != null) prefs.cacheFeeds(main, district, now)
        error
    }

    // Service, renewals and the rest of the vehicle's care.
    private val care = database.care()
    val compliance = care.compliance()
    val services = care.services()
    val notes = care.notes()
    val mods = care.mods()
    val parts = care.parts()
    val gloveboxes = care.gloveboxes()

    suspend fun save(item: ComplianceEntity) = care.save(item)
    suspend fun save(item: NoteEntity) = care.save(item)
    suspend fun save(item: ModEntity) = care.save(item)
    suspend fun save(item: PartEntity) = care.save(item)
    suspend fun save(item: GloveboxEntity) = care.save(item)
    suspend fun deleteService(id: Long) = care.deleteService(id)
    suspend fun deleteNote(id: Long) = care.deleteNote(id)
    suspend fun deleteMod(id: Long) = care.deleteMod(id)

    private val backup = Backup(context, database)

    suspend fun exportBackup(uri: Uri): String? = guarded { backup.export(uri, prefs.exported()) }
    suspend fun restoreBackup(uri: Uri): String? = guarded { prefs.imported(backup.restore(uri)) }
    suspend fun wipe(): String? = guarded { backup.wipe(); prefs.imported(JSONObject()) }

    private suspend fun guarded(block: suspend () -> Unit): String? = withContext(Dispatchers.IO) {
        try {
            block()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: e.javaClass.simpleName
        }
    }

    /** Every future ring for due dates whose alarm is on. Archived vehicles stay quiet. */
    suspend fun rings(now: Long, zone: ZoneId): List<Ring> {
        val settings = prefs.settings.first()
        val on = settings.alarms
        val active = vehicles.first().filterNot { it.archived }.associateBy { it.id }
        return compliance.first().flatMap { item ->
            val vehicle = active[item.vehicleId]
            val day = item.dueDay
            if (vehicle == null || day == null || "${item.vehicleId}:${item.kind.name}" !in on) emptyList()
            else AlarmPlan.rings(vehicle.id, item.kind.ordinal, item.kind.label, vehicle.name, day, now, zone, settings.leadDays)
        }
    }

    /** Writes the history entry, moves the next due point and clears the notes it covered. */
    suspend fun renew(entry: ServiceLogEntity, next: ComplianceEntity, noteIds: List<Long>) {
        care.save(entry)
        care.save(next)
        noteIds.forEach { care.deleteNote(it) }
        if (entry.odometer > 0) dao.raiseOdometer(entry.vehicleId, entry.odometer)
    }
}
