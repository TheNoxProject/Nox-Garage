package com.noxproject.noxgarage.domain.care

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.domain.units.Units
import java.time.LocalDate

enum class Urgency { OK, SOON, OVERDUE }

data class Due(val urgency: Urgency, val daysLeft: Long?, val kmLeft: Int?) {
    fun text(units: Units = Units()): String = listOfNotNull(
        daysLeft?.let { if (it < 0) tr("${-it} days overdue", "${-it} दिन ऊपर हो गए") else if (it == 0L) tr("due today", "आज आखिरी तारीख") else tr("$it days left", "${it} दिन बाकी") },
        kmLeft?.let { if (it < 0) tr("${units.distance(-it)} ${units.distance} over", "${units.distance(-it)} ${units.distance} ज़्यादा हो गए") else tr("${units.distance(it)} ${units.distance} left", "${units.distance(it)} ${units.distance} बाकी") },
    ).joinToString(" · ")
}

object CareEngine {
    const val SOON_DAYS = 30L
    const val SOON_KM = 500

    /** Null when nothing is set. Dates are epoch days; whichever limit is hit first wins. */
    fun due(dueDay: Long?, dueKm: Int?, today: Long, odometer: Int, soonDays: Long = SOON_DAYS): Due? {
        val days = dueDay?.let { it - today }
        val km = if (dueKm != null && odometer > 0) dueKm - odometer else null
        if (days == null && km == null) return null
        val urgency = when {
            (days != null && days < 0) || (km != null && km < 0) -> Urgency.OVERDUE
            (days != null && days <= soonDays) || (km != null && km <= SOON_KM) -> Urgency.SOON
            else -> Urgency.OK
        }
        return Due(urgency, days, km)
    }

    /** 100 with everything in date; null when nothing is tracked. */
    fun health(dues: List<Due>): Int? = if (dues.isEmpty()) null else
        (100 - dues.sumOf { when (it.urgency) { Urgency.OVERDUE -> 30; Urgency.SOON -> 10; else -> 0 }.toInt() })
            .coerceAtLeast(0)

    fun worst(dues: List<Due>): Urgency? = dues.maxOfOrNull { it.urgency }

    /** A policy renewed early runs from the old expiry, a lapsed one from today. */
    fun renewedInsurance(oldDue: Long?, today: Long): Long =
        LocalDate.ofEpochDay(maxOf(oldDue ?: today, today)).plusMonths(12).toEpochDay()

    fun monthsFrom(day: Long, months: Int): Long = LocalDate.ofEpochDay(day).plusMonths(months.toLong()).toEpochDay()

    /** Share of life left, 0..1, by whichever of age or distance is further along. */
    fun lifeLeft(installedDay: Long, installedKm: Int, months: Int, km: Int, today: Long, odometer: Int): Float? {
        val used = listOfNotNull(
            months.takeIf { it > 0 }?.let { (today - installedDay) / (it * 30.44) },
            km.takeIf { it > 0 && odometer > 0 }?.let { (odometer - installedKm).toDouble() / it },
        ).maxOrNull() ?: return null
        return (1.0 - used).coerceIn(0.0, 1.0).toFloat()
    }
}
