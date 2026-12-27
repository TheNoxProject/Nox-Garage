package com.noxproject.noxgarage.data.network

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class FuelPrice(val price: Double, val asOf: String, val stale: Boolean)

data class FuelCity(val slug: String, val name: String, val state: String, val prices: Map<String, FuelPrice>)

object FuelRate {
    const val ENDPOINT = "https://fuelrate.in/widget/data.json"
    const val SITE = "https://fuelrate.in"

    /** Parses the feed: cities is an object keyed by slug; each fuel carries its own as_of. */
    fun parse(json: String): List<FuelCity> {
        val cities = JSONObject(json).getJSONObject("cities")
        return cities.keys().asSequence().mapNotNull { slug ->
            val city = cities.optJSONObject(slug) ?: return@mapNotNull null
            val fuels = city.optJSONObject("fuels") ?: return@mapNotNull null
            val prices = fuels.keys().asSequence().mapNotNull { kind ->
                val fuel = fuels.optJSONObject(kind) ?: return@mapNotNull null
                val price = fuel.optDouble("price")
                if (price.isNaN() || price <= 0) null
                else kind to FuelPrice(price, fuel.optString("as_of"), fuel.optBoolean("stale"))
            }.toMap()
            FuelCity(slug, city.optString("name", slug), city.optString("state"), prices)
        }.sortedBy { it.name }.toList()
    }

    /** Blocking; call off the main thread. No parameters or user data are sent. */
    fun download(): String {
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private const val DAY = 24 * 60 * 60 * 1000L

    fun shouldFetch(offlineOnly: Boolean, lastFetch: Long, now: Long): Boolean =
        !offlineOnly && (lastFetch == 0L || now - lastFetch >= DAY || now < lastFetch)
}
