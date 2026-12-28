package com.noxproject.noxgarage.domain.weather

import com.noxproject.noxgarage.i18n.tr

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
        val glass = if (twoWheeler) tr("visor", "हेलमेट के शीशे") else tr("windscreen", "आगे के शीशे")
        return when {
            fog -> tr("Fog risk, low visibility", "कोहरा हो सकता है, कम दिखेगा")
            rain -> tr("Rain on the way", "बारिश आने वाली है")
            mist == Mist.HIGH -> tr("Mist likely on your $glass", "${glass} पर धुंध हो सकती है")
            heat -> tr("Extreme heat", "बहुत तेज़ गर्मी")
            mist == Mist.LIGHT -> tr("Light mist risk on your $glass", "${glass} पर हल्की धुंध हो सकती है")
            else -> tr("Good to go", "सब ठीक, निकल सकते हैं")
        }
    }

    /** What to do about each active condition. */
    fun advice(twoWheeler: Boolean): List<String> = buildList {
        if (fog) add(tr("Use low beam, slow down and leave a longer gap.", "हेडलाइट नीची (low beam) रखें, धीरे चलें और ज़्यादा दूरी रखें।"))
        if (rain) add(if (twoWheeler) tr("Carry rain gear. Brake early on wet roads.", "रेनकोट साथ रखें। गीली सड़क पर पहले से ब्रेक लगाएँ।") else tr("Check the wipers. Brake early on wet roads.", "वाइपर जाँच लें। गीली सड़क पर पहले से ब्रेक लगाएँ।"))
        if (mist != Mist.NONE) add(if (twoWheeler) tr("Keep the visor slightly open or use an anti-fog insert.", "हेलमेट का शीशा थोड़ा खुला रखें या एंटी-फ़ॉग (धुंध रोकने वाली) शीट लगाएँ।") else tr("Run the defogger or AC.", "डीफ़ॉगर (शीशे की धुंध हटाने वाला) या AC चलाएँ।"))
        if (heat) add(if (twoWheeler) tr("Wear breathable gear and drink water. Check tyre pressure cold.", "हवादार कपड़े पहनें और पानी पीते रहें। टायर की हवा ठंडे टायर पर जाँचें।") else tr("Watch engine temperature. Check tyre pressure cold.", "इंजन की गर्मी पर नज़र रखें। टायर की हवा ठंडे टायर पर जाँचें।"))
    }.ifEmpty { listOf(tr("Nothing to watch out for right now.", "अभी कोई खास बात नहीं।")) }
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
    0 -> tr("Clear", "साफ़")
    1, 2 -> tr("Partly cloudy", "थोड़े बादल")
    3 -> tr("Overcast", "घने बादल")
    45, 48 -> tr("Fog", "कोहरा")
    in 51..57 -> tr("Drizzle", "बूंदाबांदी")
    in 61..67 -> tr("Rain", "बारिश")
    in 71..77 -> tr("Snow", "बर्फ़")
    in 80..82 -> tr("Showers", "बौछारें")
    85, 86 -> tr("Snow showers", "बर्फ़ की बौछारें")
    in 95..99 -> tr("Thunderstorm", "आंधी-तूफ़ान")
    else -> ""
}
