package com.noxproject.noxgarage

import com.noxproject.noxgarage.alarm.AlarmPlan
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.domain.pdf.Dossier
import com.noxproject.noxgarage.domain.units.Units
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class UnitsTest {
    private val us = Units(miles = true, gallons = true, currency = "$")

    @Test fun typedMilesSurviveARoundTrip() {
        for (miles in 0..200_000 step 7) assertEquals(miles, us.distance(us.toKm(miles)))
        assertEquals(12345, us.km(us.distance(12345).toString(), 12345))
    }

    @Test fun economyAndRatesConvert() {
        assertEquals(47.04, us.economy(20.0, "L"), 0.01)
        assertEquals(378.54, us.rate(100.0, "L"), 0.01)
        assertEquals("mi/kg", us.economyUnit("kg"))
        assertEquals(20.0, Units().economy(20.0, "L"), 0.0)
    }

    @Test fun leadDaysDriveTheRings() {
        val rings = AlarmPlan.rings(1, 0, "Service", "Swift", 100_000, 0, ZoneOffset.UTC, listOf(1, 15))
        assertEquals(listOf("Due in 15 days", "Due tomorrow", "Due today"), rings.map { it.text })
    }

    @Test fun dossierLeavesPrivateNumbersOutUnlessAsked() {
        val car = VehicleEntity(1, "Swift", VehicleType.FOUR_WHEELER, "", 1000, Powertrain.PETROL, 37.0, 0)
        val box = GloveboxEntity(1, rc = "UP65XX0000", policy = "SECRET-POLICY")
        val today = LocalDate.of(2026, 12, 28).toEpochDay()
        fun text(numbers: GloveboxEntity?) =
            Dossier.build(car, emptyList(), emptyList(), emptyList(), emptyList(), numbers, Units(), today).joinToString { it.text }
        assertFalse(text(null).contains("UP65"))
        assertTrue(text(box).contains("UP65XX0000"))
        assertFalse(text(box).contains("SECRET-POLICY"))
    }
}
