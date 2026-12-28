package com.noxproject.noxgarage.domain.pdf

import com.noxproject.noxgarage.data.db.CareKind
import com.noxproject.noxgarage.data.db.ComplianceEntity
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.ModEntity
import com.noxproject.noxgarage.data.db.ServiceLogEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.domain.fuel.Fill
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.domain.units.Units
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class Style { TITLE, HEADING, BODY, SMALL }

data class Line(val text: String, val style: Style = Style.BODY)

/** The words of the resale summary. Policy and roadside numbers are never included. */
object Dossier {
    private val format = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private fun day(epoch: Long) = LocalDate.ofEpochDay(epoch).format(format)

    fun build(
        vehicle: VehicleEntity, logs: List<FuelLogEntity>, services: List<ServiceLogEntity>, mods: List<ModEntity>,
        compliance: List<ComplianceEntity>, numbers: GloveboxEntity?, units: Units, today: Long,
    ): List<Line> = buildList {
        add(Line(vehicle.name, Style.TITLE))
        add(Line(listOf(vehicle.model, vehicle.vehicleType.label, vehicle.powertrain.label)
            .filter { it.isNotBlank() }.joinToString(" · ")))
        if (vehicle.odometer > 0) add(Line("Odometer: ${units.distanceText(vehicle.odometer)}"))

        val fuel = vehicle.powertrain.fuels.first()
        if (vehicle.powertrain.fuels.size == 1) {
            val stats = MileageEngine.compute(logs.map { Fill(it.odometer, it.quantity, it.amount, it.isFull, it.missedPrevious) })
            stats.rangeAverage?.let {
                val shown = String.format(Locale.US, "%.1f", units.economy(it, fuel.unit))
                add(Line("Average mileage: $shown ${units.economyUnit(fuel.unit)} (from ${logs.size} logged fills)"))
            }
        }

        add(Line("Service history", Style.HEADING))
        val done = services.filter { it.kind == CareKind.SERVICE }.sortedByDescending { it.day }
        if (done.isEmpty()) add(Line("No services recorded."))
        done.forEach {
            val at = if (it.odometer > 0) ", ${units.distanceText(it.odometer)}" else ""
            add(Line("${day(it.day)}$at, ${units.money(it.cost)}"))
            if (it.note.isNotBlank()) add(Line(it.note, Style.SMALL))
        }

        val next = compliance.filter { it.dueDay != null }.sortedBy { it.kind }
        if (next.isNotEmpty()) {
            add(Line("Next due", Style.HEADING))
            next.forEach { add(Line("${it.kind.label}: ${day(it.dueDay!!)}")) }
        }

        if (mods.isNotEmpty()) {
            add(Line("Upgrades and parts", Style.HEADING))
            mods.sortedByDescending { it.day }.forEach {
                val warranty = it.warrantyDay?.takeIf { end -> end >= today }?.let { end -> ", warranty till ${day(end)}" } ?: ""
                add(Line("${it.name}: fitted ${day(it.day)}, ${units.money(it.price)}$warranty"))
            }
        }

        if (numbers != null) {
            val rows = listOf("RC number" to numbers.rc, "Chassis number" to numbers.chassis, "Engine number" to numbers.engine)
                .filter { it.second.isNotBlank() }
            if (rows.isNotEmpty()) {
                add(Line("Registration", Style.HEADING))
                rows.forEach { add(Line("${it.first}: ${it.second}")) }
            }
        }

        add(Line("Recorded by the owner in Nox Garage, ${day(today)}. Not an official or verified document.", Style.SMALL))
    }
}
