package com.noxproject.noxgarage.data.prefs

import com.noxproject.noxgarage.domain.units.Units
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("nox_prefs")

data class Settings(
    val offlineOnly: Boolean = false,
    val fuelCity: String? = null,
    val priceFeed: String? = null,
    val priceFetchedAt: Long = 0,
    val weatherCity: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val forecast: String? = null,
    val forecastAt: Long = 0,
    val districtFeed: String? = null,
    /** "vehicleId:KIND" for each due date whose alarm is on. */
    val alarms: Set<String> = emptySet(),
    val pinSalt: String? = null,
    val pinHash: String? = null,
    val biometric: Boolean = false,
    val units: Units = Units(),
    /** Days of warning before a due date; the date itself always counts. */
    val leadDays: Set<Int> = setOf(30, 7),
    val hindi: Boolean = false,
) {
    val soonDays: Long get() = (leadDays.maxOrNull() ?: 0).toLong()
}

class Prefs(private val context: Context) {
    private val offline = booleanPreferencesKey("offline_only")
    private val city = stringPreferencesKey("fuel_city")
    private val feed = stringPreferencesKey("price_feed")
    private val fetched = longPreferencesKey("price_fetched_at")

    private val place = stringPreferencesKey("weather_city")
    private val lat = doublePreferencesKey("latitude")
    private val lon = doublePreferencesKey("longitude")
    private val forecast = stringPreferencesKey("forecast")
    private val forecastAt = longPreferencesKey("forecast_at")
    private val districts = stringPreferencesKey("district_feed")
    private val alarms = stringSetPreferencesKey("alarms")
    private val pinSalt = stringPreferencesKey("pin_salt")
    private val pinHash = stringPreferencesKey("pin_hash")
    private val biometric = booleanPreferencesKey("biometric")
    private val miles = booleanPreferencesKey("miles")
    private val gallons = booleanPreferencesKey("gallons")
    private val currency = stringPreferencesKey("currency")
    private val lead = stringSetPreferencesKey("lead_days")
    private val hindi = booleanPreferencesKey("hindi")

    suspend fun setHindi(value: Boolean) { context.store.edit { it[hindi] = value } }

    suspend fun setUnits(units: Units) {
        context.store.edit { it[miles] = units.miles; it[gallons] = units.gallons; it[currency] = units.currency }
    }

    suspend fun setLeadDays(days: Set<Int>) { context.store.edit { it[lead] = days.map(Int::toString).toSet() } }

    suspend fun setAlarm(key: String, on: Boolean) {
        context.store.edit { it[alarms] = if (on) it[alarms].orEmpty() + key else it[alarms].orEmpty() - key }
    }

    suspend fun setLock(salt: String?, hash: String?) {
        context.store.edit {
            if (salt == null || hash == null) { it.remove(pinSalt); it.remove(pinHash); it.remove(biometric) }
            else { it[pinSalt] = salt; it[pinHash] = hash }
        }
    }

    suspend fun setBiometric(value: Boolean) { context.store.edit { it[biometric] = value } }

    /** What travels in a backup. The PIN never does. */
    suspend fun exported(): JSONObject {
        val s = settings.first()
        return JSONObject().put("offlineOnly", s.offlineOnly).put("fuelCity", s.fuelCity)
            .put("weatherCity", s.weatherCity).put("latitude", s.latitude).put("longitude", s.longitude)
            .put("alarms", JSONArray(s.alarms.toList()))
            .put("miles", s.units.miles).put("gallons", s.units.gallons).put("currency", s.units.currency)
            .put("leadDays", JSONArray(s.leadDays.toList())).put("hindi", s.hindi)
    }

    suspend fun imported(json: JSONObject) {
        context.store.edit {
            it[offline] = json.optBoolean("offlineOnly", false)
            if (json.has("fuelCity")) it[city] = json.getString("fuelCity") else it.remove(city)
            if (json.has("weatherCity") && json.has("latitude") && json.has("longitude")) {
                it[place] = json.getString("weatherCity")
                it[lat] = json.getDouble("latitude")
                it[lon] = json.getDouble("longitude")
            } else { it.remove(place); it.remove(lat); it.remove(lon) }
            it.remove(forecast); it.remove(forecastAt)
            // An older backup, or a wipe, says nothing about language, so the choice stays.
            if (json.has("hindi")) it[hindi] = json.getBoolean("hindi")
            it[miles] = json.optBoolean("miles", false)
            it[gallons] = json.optBoolean("gallons", false)
            it[currency] = json.optString("currency", "₹")
            val days = json.optJSONArray("leadDays")
            if (days == null) it.remove(lead) else it[lead] = (0 until days.length()).map { i -> days.getInt(i).toString() }.toSet()
            val list = json.optJSONArray("alarms")
            it[alarms] = if (list == null) emptySet() else (0 until list.length()).map { i -> list.getString(i) }.toSet()
        }
    }

    val settings = context.store.data.map {
        Settings(
            it[offline] ?: false, it[city], it[feed], it[fetched] ?: 0,
            it[place], it[lat], it[lon], it[forecast], it[forecastAt] ?: 0, it[districts],
            it[alarms] ?: emptySet(), it[pinSalt], it[pinHash], it[biometric] ?: false,
            Units(it[miles] ?: false, it[gallons] ?: false, it[currency] ?: "₹"),
            it[lead]?.map { days -> days.toInt() }?.toSet() ?: setOf(30, 7),
            it[hindi] ?: false,
        )
    }

    suspend fun setPlace(name: String, latitude: Double, longitude: Double) {
        context.store.edit {
            it[place] = name; it[lat] = latitude; it[lon] = longitude
            it.remove(forecast); it.remove(forecastAt)
        }
    }

    suspend fun cacheForecast(json: String, at: Long) {
        context.store.edit { it[forecast] = json; it[forecastAt] = at }
    }

    suspend fun setOfflineOnly(value: Boolean) { context.store.edit { it[offline] = value } }
    suspend fun setFuelCity(slug: String) { context.store.edit { it[city] = slug } }
    /** A null feed failed to download, so its old copy is kept. */
    suspend fun cacheFeeds(main: String?, district: String?, at: Long) {
        context.store.edit {
            if (main != null) it[feed] = main
            if (district != null) it[districts] = district
            it[fetched] = at
        }
    }
}
