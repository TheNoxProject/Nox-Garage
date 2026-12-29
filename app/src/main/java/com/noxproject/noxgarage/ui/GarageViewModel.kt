package com.noxproject.noxgarage.ui

import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.domain.units.Units
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noxproject.noxgarage.NoxApp
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.CareKind
import com.noxproject.noxgarage.data.db.ComplianceEntity
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.ModEntity
import com.noxproject.noxgarage.data.db.NoteEntity
import com.noxproject.noxgarage.data.db.PartEntity
import com.noxproject.noxgarage.data.db.ServiceLogEntity
import com.noxproject.noxgarage.data.network.OpenFuel
import com.noxproject.noxgarage.domain.care.CareEngine
import com.noxproject.noxgarage.domain.care.Due
import com.noxproject.noxgarage.data.network.FuelCity
import com.noxproject.noxgarage.data.network.FuelRate
import com.noxproject.noxgarage.data.network.OpenMeteo
import com.noxproject.noxgarage.data.network.Place
import com.noxproject.noxgarage.data.prefs.Settings
import com.noxproject.noxgarage.domain.fuel.Fill
import com.noxproject.noxgarage.domain.weather.Reading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CareData(
    val compliance: List<ComplianceEntity> = emptyList(),
    val services: List<ServiceLogEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val mods: List<ModEntity> = emptyList(),
    val parts: List<PartEntity> = emptyList(),
    val gloveboxes: List<GloveboxEntity> = emptyList(),
)

data class GarageState(
    val loaded: Boolean = false,
    val vehicles: List<VehicleEntity> = emptyList(),
    val logs: List<FuelLogEntity> = emptyList(),
    val settings: Settings = Settings(),
    val cities: List<FuelCity> = emptyList(),
    val reading: Reading? = null,
    val care: CareData = CareData(),
) {
    val active get() = vehicles.filterNot { it.archived }
    /** Until one is picked, the weather city is used if the price feed lists it. */
    val city get() = cities.find { it.slug == settings.fuelCity }
        ?: cities.find { settings.fuelCity == null && it.name.equals(settings.weatherCity, ignoreCase = true) }
    fun dues(vehicle: VehicleEntity, today: Long): List<Pair<CareKind, Due>> =
        care.compliance.filter { it.vehicleId == vehicle.id }.mapNotNull { item ->
            CareEngine.due(item.dueDay, item.dueKm, today, vehicle.odometer, settings.soonDays)?.let { item.kind to it }
        }.sortedBy { it.first }
    fun vehicle(id: Long) = vehicles.find { it.id == id }
    fun logsFor(id: Long) = logs.filter { it.vehicleId == id }
}

fun FuelLogEntity.toFill() = Fill(odometer, quantity, amount, isFull, missedPrevious, midAvg)

class GarageViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as NoxApp).repository
    private var parsed: Pair<Pair<String?, String?>, List<FuelCity>>? = null

    private val care = combine(
        combine(repo.compliance, repo.services, repo.notes) { a, b, c -> CareData(compliance = a, services = b, notes = c) },
        repo.mods, repo.parts, repo.gloveboxes,
    ) { base, mods, parts, gloveboxes -> base.copy(mods = mods, parts = parts, gloveboxes = gloveboxes) }

    val state = combine(repo.vehicles, repo.fuelLogs, repo.prefs.settings, care) { vehicles, logs, settings, careData ->
        val feeds = settings.priceFeed to settings.districtFeed
        val cities = parsed?.takeIf { it.first == feeds }?.second ?: OpenFuel.merge(
            feeds.first?.let { runCatching { FuelRate.parse(it) }.getOrNull() }.orEmpty(),
            feeds.second?.let { runCatching { OpenFuel.parse(it) }.getOrNull() }.orEmpty(),
        ).also { parsed = feeds to it }
        val now = System.currentTimeMillis()
        // A reading older than six hours would mislead, so it is not shown.
        val reading = settings.forecast?.takeIf { now - settings.forecastAt < 6 * 3_600_000L }
            ?.let { runCatching { OpenMeteo.parseForecast(it, now / 1000) }.getOrNull() }
        GarageState(true, vehicles, logs, settings, cities, reading, careData)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GarageState())

    init { refreshOnOpen() }

    fun refreshOnOpen() {
        viewModelScope.launch { repo.refreshPrices() }
        viewModelScope.launch { repo.refreshWeather() }
    }

    fun addVehicle(vehicle: VehicleEntity, onSaved: (Long) -> Unit) =
        viewModelScope.launch { onSaved(repo.saveVehicle(vehicle)) }

    fun searchPlaces(query: String, onDone: (List<Place>?) -> Unit) =
        viewModelScope.launch { onDone(repo.searchPlaces(query)) }

    fun setPlace(name: String, latitude: Double, longitude: Double) = viewModelScope.launch {
        repo.prefs.setPlace(name, latitude, longitude)
        repo.refreshWeather(force = true)
    }

    fun refreshWeather(onDone: (Boolean) -> Unit) =
        viewModelScope.launch { onDone(repo.refreshWeather(force = true)) }

    fun saveVehicle(vehicle: VehicleEntity) = viewModelScope.launch { repo.saveVehicle(vehicle) }
    fun deleteVehicle(vehicle: VehicleEntity) = viewModelScope.launch { repo.deleteVehicle(vehicle) }
    fun setOdometer(id: Long, value: Int) = viewModelScope.launch { repo.setOdometer(id, value) }
    fun saveLog(log: FuelLogEntity) = viewModelScope.launch { repo.saveLog(log) }
    fun deleteLog(id: Long) = viewModelScope.launch { repo.deleteLog(id) }

    fun save(item: ComplianceEntity) = viewModelScope.launch { repo.save(item) }
    fun save(item: NoteEntity) = viewModelScope.launch { repo.save(item) }
    fun save(item: ModEntity) = viewModelScope.launch { repo.save(item) }
    fun save(item: PartEntity) = viewModelScope.launch { repo.save(item) }
    fun save(item: GloveboxEntity) = viewModelScope.launch { repo.save(item) }
    fun deleteService(id: Long) = viewModelScope.launch { repo.deleteService(id) }
    fun deleteNote(id: Long) = viewModelScope.launch { repo.deleteNote(id) }
    fun deleteMod(id: Long) = viewModelScope.launch { repo.deleteMod(id) }
    fun renew(entry: ServiceLogEntity, next: ComplianceEntity, noteIds: List<Long>) =
        viewModelScope.launch { repo.renew(entry, next, noteIds) }

    fun setHindi(value: Boolean) {
        Lang.hindi = value
        viewModelScope.launch { repo.prefs.setHindi(value) }
    }

    fun setUnits(units: Units) = viewModelScope.launch { repo.prefs.setUnits(units) }
    fun setLeadDays(days: Set<Int>) = viewModelScope.launch { repo.prefs.setLeadDays(days) }
    fun setAlarm(key: String, on: Boolean) = viewModelScope.launch { repo.prefs.setAlarm(key, on) }
    fun setLock(salt: String?, hash: String?) = viewModelScope.launch { repo.prefs.setLock(salt, hash) }
    fun setBiometric(value: Boolean) = viewModelScope.launch { repo.prefs.setBiometric(value) }
    fun exportBackup(uri: Uri, onDone: (String?) -> Unit) = viewModelScope.launch { onDone(repo.exportBackup(uri)) }
    fun restoreBackup(uri: Uri, onDone: (String?) -> Unit) = viewModelScope.launch { onDone(repo.restoreBackup(uri)) }
    fun wipe(onDone: () -> Unit) = viewModelScope.launch { repo.wipe(); onDone() }

    fun move(vehicle: VehicleEntity, delta: Int) = viewModelScope.launch {
        val list = state.value.vehicles.toMutableList()
        val from = list.indexOfFirst { it.id == vehicle.id }
        val to = from + delta
        if (from < 0 || to !in list.indices) return@launch
        list.add(to, list.removeAt(from))
        list.forEachIndexed { i, v -> repo.saveVehicle(v.copy(sortOrder = i)) }
    }

    fun setOfflineOnly(value: Boolean) = viewModelScope.launch {
        repo.prefs.setOfflineOnly(value)
        if (!value) {
            repo.refreshPrices()
            repo.refreshWeather()
        }
    }

    fun setFuelCity(slug: String) = viewModelScope.launch { repo.prefs.setFuelCity(slug) }

    fun refreshPrices(onDone: (String?) -> Unit) =
        viewModelScope.launch { onDone(repo.refreshPrices(force = true)) }

    fun importModel(uri: Uri, onDone: (Result<String>) -> Unit) =
        viewModelScope.launch { onDone(repo.importModel(uri)) }

    fun removeBackground(path: String, onDone: (Result<String>) -> Unit) =
        viewModelScope.launch { onDone(repo.removeBackground(path)) }

    fun importMedia(uri: Uri, onDone: (String?) -> Unit) =
        viewModelScope.launch { onDone(repo.importMedia(uri)) }
}
