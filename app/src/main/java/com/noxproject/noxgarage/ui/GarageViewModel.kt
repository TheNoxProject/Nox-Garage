package com.noxproject.noxgarage.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noxproject.noxgarage.NoxApp
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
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

data class GarageState(
    val loaded: Boolean = false,
    val vehicles: List<VehicleEntity> = emptyList(),
    val logs: List<FuelLogEntity> = emptyList(),
    val settings: Settings = Settings(),
    val cities: List<FuelCity> = emptyList(),
    val reading: Reading? = null,
) {
    val active get() = vehicles.filterNot { it.archived }
    val city get() = cities.find { it.slug == settings.fuelCity }
    fun vehicle(id: Long) = vehicles.find { it.id == id }
    fun logsFor(id: Long) = logs.filter { it.vehicleId == id }
}

fun FuelLogEntity.toFill() = Fill(odometer, quantity, amount, isFull, missedPrevious, midAvg)

class GarageViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as NoxApp).repository
    private var parsed: Pair<String, List<FuelCity>>? = null

    val state = combine(repo.vehicles, repo.fuelLogs, repo.prefs.settings) { vehicles, logs, settings ->
        val feed = settings.priceFeed
        val cities = when {
            feed == null -> emptyList()
            parsed?.first == feed -> parsed!!.second
            else -> runCatching { FuelRate.parse(feed) }.getOrDefault(emptyList())
                .also { parsed = feed to it }
        }
        val now = System.currentTimeMillis()
        // A reading older than six hours would mislead, so it is not shown.
        val reading = settings.forecast?.takeIf { now - settings.forecastAt < 6 * 3_600_000L }
            ?.let { runCatching { OpenMeteo.parseForecast(it, now / 1000) }.getOrNull() }
        GarageState(true, vehicles, logs, settings, cities, reading)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GarageState())

    init { refreshOnOpen() }

    fun refreshOnOpen() {
        viewModelScope.launch { repo.refreshPrices() }
        viewModelScope.launch { repo.refreshWeather() }
    }

    /** Saves first so the user never waits on the network; the photo arrives afterwards. */
    fun addVehicle(vehicle: VehicleEntity, wikiTitle: String?, onSaved: (Long) -> Unit) = viewModelScope.launch {
        val id = repo.saveVehicle(vehicle)
        if (wikiTitle != null) viewModelScope.launch { repo.fetchPhoto(id, wikiTitle) }
        onSaved(id)
    }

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

    fun refreshPrices(onDone: (Boolean) -> Unit) =
        viewModelScope.launch { onDone(repo.refreshPrices(force = true)) }

    fun importMedia(uri: Uri, onDone: (String?) -> Unit) =
        viewModelScope.launch { onDone(repo.importMedia(uri)) }
}
