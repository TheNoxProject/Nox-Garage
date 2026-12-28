package com.noxproject.noxgarage.domain.units

import java.util.Locale
import kotlin.math.roundToInt

private const val KM_PER_MILE = 1.609344
private const val LITRES_PER_GALLON = 3.785411784 // US gallon

/**
 * How figures are shown. Records are always stored in km and litres, so switching units never
 * alters them. CNG stays in kg and charging in kWh.
 */
data class Units(val miles: Boolean = false, val gallons: Boolean = false, val currency: String = "₹") {
    val distance get() = if (miles) "mi" else "km"
    fun distance(km: Int): Int = if (miles) (km / KM_PER_MILE).roundToInt() else km
    fun toKm(shown: Int): Int = if (miles) (shown * KM_PER_MILE).roundToInt() else shown
    fun distanceText(km: Int) = "${distance(km)} $distance"

    /** Reads a typed distance. An untouched value keeps its exact stored figure. */
    fun km(text: String, original: Int? = null): Int? {
        val shown = text.toIntOrNull() ?: return null
        return if (original != null && distance(original) == shown) original else toKm(shown)
    }

    private fun factor(unit: String) = if (gallons && unit == "L") LITRES_PER_GALLON else 1.0
    fun volume(unit: String) = if (gallons && unit == "L") "gal" else unit
    fun quantity(metric: Double, unit: String) = metric / factor(unit)
    fun toMetric(shown: Double, unit: String) = shown * factor(unit)
    /** A price per litre as a price per shown unit. */
    fun rate(perMetric: Double, unit: String) = perMetric * factor(unit)

    fun economy(kmPerMetric: Double, unit: String) = kmPerMetric * factor(unit) / if (miles) KM_PER_MILE else 1.0
    fun economyUnit(unit: String) = "$distance/${volume(unit)}"
    fun perDistance(perKm: Double) = if (miles) perKm * KM_PER_MILE else perKm

    fun money(value: Double, decimals: Int = 0) = currency + String.format(Locale.US, "%.${decimals}f", value)
}
