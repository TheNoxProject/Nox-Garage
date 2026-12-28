package com.noxproject.noxgarage.data.network

import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** District level petrol and diesel from the OpenFuel project (MIT), a daily public file. */
object OpenFuel {
    const val ENDPOINT = "https://raw.githubusercontent.com/SHN2004/OpenFuel/main/prices.json"
    const val SITE = "https://github.com/SHN2004/OpenFuel"

    fun parse(json: String, today: LocalDate = LocalDate.now()): List<FuelCity> {
        val root = JSONObject(json)
        val asOf = root.optString("last_updated_ist").take(10)
        val age = runCatching { ChronoUnit.DAYS.between(LocalDate.parse(asOf), today) }.getOrNull()
        val stale = age == null || age > 5
        val places = LinkedHashMap<Pair<String, String>, MutableMap<String, FuelPrice>>()
        for (kind in listOf("petrol", "diesel")) {
            val list = root.getJSONArray(kind)
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val name = item.optString("city")
                val price = item.optDouble("price")
                if (name.isBlank() || price.isNaN() || price <= 0) continue
                places.getOrPut(name to item.optString("state")) { mutableMapOf() }[kind] = FuelPrice(price, asOf, stale)
            }
        }
        return places.map { (place, prices) -> FuelCity("of:${place.second}:${place.first}", place.first, place.second, prices) }
    }

    /** FuelRate wins where both list a place (it also has CNG); districts fill the gaps. */
    fun merge(main: List<FuelCity>, districts: List<FuelCity>): List<FuelCity> {
        fun key(c: FuelCity) = (c.name + "|" + c.state).lowercase().filter { it.isLetter() || it == '|' }
        val known = main.map(::key).toSet()
        return (main + districts.filterNot { key(it) in known }).sortedBy { it.name }
    }
}
