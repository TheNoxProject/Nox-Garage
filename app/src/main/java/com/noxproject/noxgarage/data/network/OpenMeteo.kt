package com.noxproject.noxgarage.data.network

import com.noxproject.noxgarage.domain.weather.Hour
import com.noxproject.noxgarage.domain.weather.Reading
import org.json.JSONObject
import java.net.URLEncoder

data class Place(val name: String, val region: String, val latitude: Double, val longitude: Double)

object OpenMeteo {
    fun forecastUrl(latitude: Double, longitude: Double) =
        "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,relative_humidity_2m,dew_point_2m,weather_code,visibility" +
            "&hourly=temperature_2m,precipitation_probability,weather_code&forecast_days=2&timeformat=unixtime"

    fun searchUrl(city: String) =
        "https://geocoding-api.open-meteo.com/v1/search?count=8&name=" + URLEncoder.encode(city, "UTF-8")

    fun parsePlaces(json: String): List<Place> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map {
            val item = results.getJSONObject(it)
            val region = listOf(item.optString("admin1"), item.optString("country"))
                .filter { part -> part.isNotBlank() }.joinToString(", ")
            Place(item.getString("name"), region, item.getDouble("latitude"), item.getDouble("longitude"))
        }
    }

    /** [now] in epoch seconds. Rain is the highest chance over the coming three hours. */
    fun parseForecast(json: String, now: Long): Reading {
        val root = JSONObject(json)
        val current = root.getJSONObject("current")
        fun number(key: String) = current.optDouble(key).takeIf { !it.isNaN() }
        var rain: Int? = null
        val hourly = root.optJSONObject("hourly")
        val times = hourly?.optJSONArray("time")
        val chances = hourly?.optJSONArray("precipitation_probability")
        if (times != null && chances != null) {
            for (i in 0 until minOf(times.length(), chances.length())) {
                val time = times.getLong(i)
                if (time > now - 3600 && time <= now + 3 * 3600 && !chances.isNull(i)) {
                    rain = maxOf(rain ?: 0, chances.getInt(i))
                }
            }
        }
        val hours = mutableListOf<Hour>()
        if (times != null) {
            val temps = hourly.optJSONArray("temperature_2m")
            val codes = hourly.optJSONArray("weather_code")
            for (i in 0 until times.length()) {
                val time = times.getLong(i)
                if (time <= now || hours.size >= 12) continue
                hours += Hour(
                    time,
                    temps?.optDouble(i)?.takeIf { !it.isNaN() },
                    if (chances == null || chances.isNull(i)) null else chances.optInt(i),
                    if (codes == null || codes.isNull(i)) null else codes.optInt(i),
                )
            }
        }
        return Reading(
            hours = hours,
            temperature = number("temperature_2m"),
            humidity = number("relative_humidity_2m"),
            dewPoint = number("dew_point_2m"),
            weatherCode = number("weather_code")?.toInt(),
            visibility = number("visibility"),
            rainChance = rain,
        )
    }
}
