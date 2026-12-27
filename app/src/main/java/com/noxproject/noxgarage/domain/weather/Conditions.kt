package com.noxproject.noxgarage.domain.weather

data class Reading(
    val temperature: Double?,
    val humidity: Double?,
    val dewPoint: Double?,
    val weatherCode: Int?,
    /** Metres. */
    val visibility: Double?,
    val rainChance: Int?,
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
