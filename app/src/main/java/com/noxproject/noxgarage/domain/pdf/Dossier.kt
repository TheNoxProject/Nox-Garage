package com.noxproject.noxgarage.domain.pdf

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.i18n.Lang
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
    private fun day(epoch: Long) = LocalDate.ofEpochDay(epoch).format(DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale))

    fun build(
        vehicle: VehicleEntity, logs: List<FuelLogEntity>, services: List<ServiceLogEntity>, mods: List<ModEntity>,
        compliance: List<ComplianceEntity>, numbers: GloveboxEntity?, units: Units, today: Long,
    ): List<Line> = buildList {
        add(Line(vehicle.name, Style.TITLE))
        add(Line(listOf(vehicle.model, vehicle.vehicleType.label, vehicle.powertrain.label)
            .filter { it.isNotBlank() }.joinToString(" · ")))
        if (vehicle.odometer > 0) add(Line(tr("Odometer (km meter): ${units.distanceText(vehicle.odometer)}", "ओडोमीटर (km मीटर): ${units.distanceText(vehicle.odometer)}")))

        val fuel = vehicle.powertrain.fuels.first()
        if (vehicle.powertrain.fuels.size == 1) {
            val stats = MileageEngine.compute(logs.map { Fill(it.odometer, it.quantity, it.amount, it.isFull, it.missedPrevious) })
            stats.rangeAverage?.let {
                val shown = String.format(Locale.US, "%.1f", units.economy(it, fuel.unit))
                add(Line(tr("Average mileage: $shown ${units.economyUnit(fuel.unit)} (from ${logs.size} logged fills)", "औसत माइलेज: ${shown} ${units.economyUnit(fuel.unit)} (${logs.size} बार भरे तेल के हिसाब से)")))
            }
        }

        add(Line(tr("Service history", "सर्विस का रिकॉर्ड"), Style.HEADING))
        val done = services.filter { it.kind == CareKind.SERVICE }.sortedByDescending { it.day }
        if (done.isEmpty()) add(Line(tr("No services recorded.", "कोई सर्विस दर्ज नहीं।")))
        done.forEach {
            val at = if (it.odometer > 0) ", ${units.distanceText(it.odometer)}" else ""
            add(Line("${day(it.day)}$at, ${units.money(it.cost)}"))
            if (it.note.isNotBlank()) add(Line(it.note, Style.SMALL))
        }

        val next = compliance.filter { it.dueDay != null }.sortedBy { it.kind }
        if (next.isNotEmpty()) {
            add(Line(tr("Next due", "आगे की तारीखें"), Style.HEADING))
            next.forEach { add(Line("${it.kind.label}: ${day(it.dueDay!!)}")) }
        }

        if (mods.isNotEmpty()) {
            add(Line(tr("Upgrades and parts", "बदलाव और पुर्ज़े"), Style.HEADING))
            mods.sortedByDescending { it.day }.forEach {
                val warranty = it.warrantyDay?.takeIf { end -> end >= today }?.let { end -> tr(", warranty till ${day(end)}", ", वारंटी ${day(end)} तक") } ?: ""
                add(Line(tr("${it.name}: fitted ${day(it.day)}, ${units.money(it.price)}$warranty", "${it.name}: ${day(it.day)} को लगाया, ${units.money(it.price)}${warranty}")))
            }
        }

        if (numbers != null) {
            val rows = listOf(tr("RC number (registration card)", "RC नंबर (रजिस्ट्रेशन कार्ड)") to numbers.rc, tr("Chassis number (frame number)", "चेसिस नंबर (गाड़ी के ढांचे का नंबर)") to numbers.chassis, tr("Engine number", "इंजन नंबर") to numbers.engine)
                .filter { it.second.isNotBlank() }
            if (rows.isNotEmpty()) {
                add(Line(tr("Registration", "रजिस्ट्रेशन"), Style.HEADING))
                rows.forEach { add(Line("${it.first}: ${it.second}")) }
            }
        }

        add(Line(tr("Recorded by the owner in Nox Garage, ${day(today)}. Not an official or verified document.", "Nox Garage में मालिक द्वारा दर्ज, ${day(today)}। यह कोई सरकारी या जाँचा हुआ कागज़ नहीं है।"), Style.SMALL))
    }
}
