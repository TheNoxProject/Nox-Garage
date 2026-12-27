package com.noxproject.noxgarage.domain.weather

data class Hour(val time: Long, val temperature: Double?, val rainChance: Int?, val weatherCode: Int?)

data class Reading(
    val temperature: Double?,
    val humidity: Double?,
    val dewPoint: Double?,
    val weatherCode: Int?,
    /** Metres. */
    val visibility: Double?,
    val rainChance: Int?,
    val hours: List<Hour> = emptyList(),
)

enum class Mist { NONE, LIGHT, HIGH }

data class Conditions(val mist: Mist, val fog: Boolean, val rain: Boolean, val heat: Boolean) {
    /** The most pressing condition, phrased for a car or a two-wheeler. */
    fun headline(twoWheeler: Boolean): String {
        val glass = if (twoWheeler) "visor" else "windscreen"
        return when {
            fog -> "Fog risk, low visibility"
            rain -> "Rain on the way"
            mist == Mist.HIGH -> "Mist likely on your $glass"
            heat -> "Extreme heat"
            mist == Mist.LIGHT -> "Light mist risk on your $glass"
            else -> "Good to go"
        }
    }

    /** What to do about each active condition. */
    fun advice(twoWheeler: Boolean): List<String> = buildList {
        if (fog) add("Use low beam, slow down and leave a longer gap.")
        if (rain) add(if (twoWheeler) "Carry rain gear. Brake early on wet roads." else "Check the wipers. Brake early on wet roads.")
        if (mist != Mist.NONE) add(if (twoWheeler) "Keep the visor slightly open or use an anti-fog insert." else "Run the defogger or AC.")
        if (heat) add(if (twoWheeler) "Wear breathable gear and drink water. Check tyre pressure cold." else "Watch engine temperature. Check tyre pressure cold.")
    }.ifEmpty { listOf("Nothing to watch out for right now.") }
}

object ConditionsEvaluator {
    fun evaluate(reading: Reading): Conditions {
        val temp = reading.temperature
        val dew = reading.dewPoint
        val spread = if (temp != null && dew != null) temp - dew else null
        return Conditions(
            mist = when {
                spread == null -> Mist.NONE
                spread <= 3.0 -> Mist.HIGH
                spread <= 5.0 -> Mist.LIGHT
                else -> Mist.NONE
            },
            fog = reading.weatherCode == 45 || reading.weatherCode == 48 ||
                (reading.visibility != null && reading.visibility < 1000),
            rain = (reading.rainChance ?: 0) >= 50,
            heat = temp != null && temp >= 40,
        )
    }
}

/** WMO weather code in plain words. */
fun describeWeather(code: Int?): String = when (code) {
    0 -> "Clear"
    1, 2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Showers"
    85, 86 -> "Snow showers"
    in 95..99 -> "Thunderstorm"
    else -> ""
}
