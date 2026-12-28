package com.noxproject.noxgarage.alarm

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One ring. [code] is stable per vehicle, item and lead time. */
data class Ring(val code: Int, val at: Long, val title: String, val text: String)

object AlarmPlan {
    val leadDays = listOf(30, 7, 0)
    private val time = LocalTime.of(9, 0)

    /** Future rings only, at 9 in the morning local time. */
    fun rings(vehicleId: Long, kindIndex: Int, kind: String, vehicle: String, dueDay: Long, now: Long, zone: ZoneId): List<Ring> =
        leadDays.mapIndexedNotNull { i, lead ->
            val at = LocalDate.ofEpochDay(dueDay - lead).atTime(time).atZone(zone).toInstant().toEpochMilli()
            if (at <= now) null else Ring(
                code = (vehicleId * 100 + kindIndex * 10 + i).toInt(),
                at = at,
                title = "$kind · $vehicle",
                text = when (lead) { 0 -> "Due today"; else -> "Due in $lead days" },
            )
        }
}
