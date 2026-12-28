package com.noxproject.noxgarage.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
)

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

    val settings = context.store.data.map {
        Settings(
            it[offline] ?: false, it[city], it[feed], it[fetched] ?: 0,
            it[place], it[lat], it[lon], it[forecast], it[forecastAt] ?: 0, it[districts],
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
