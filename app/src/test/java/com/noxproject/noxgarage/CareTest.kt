package com.noxproject.noxgarage

import com.noxproject.noxgarage.data.db.Schema
import com.noxproject.noxgarage.data.network.OpenFuel
import com.noxproject.noxgarage.domain.care.CareEngine
import com.noxproject.noxgarage.domain.care.Urgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class CareTest {
    private val today = LocalDate.of(2026, 12, 28).toEpochDay()

    @Test fun whicheverLimitComesFirstWins() {
        assertEquals(Urgency.OVERDUE, CareEngine.due(today + 200, 9000, today, 9100)!!.urgency)
        assertEquals(Urgency.SOON, CareEngine.due(today + 30, null, today, 0)!!.urgency)
        assertEquals(Urgency.OK, CareEngine.due(today + 31, 10000, today, 9000)!!.urgency)
        assertNull(CareEngine.due(null, 10000, today, 0))
    }

    @Test fun earlyInsuranceRunsFromOldExpiry() {
        assertEquals(LocalDate.of(2028, 1, 10).toEpochDay(),
            CareEngine.renewedInsurance(LocalDate.of(2027, 1, 10).toEpochDay(), today))
        assertEquals(LocalDate.of(2027, 12, 28).toEpochDay(), CareEngine.renewedInsurance(today - 40, today))
    }

    @Test fun lifeUsesTheFurtherAlongLimit() {
        assertEquals(0.5f, CareEngine.lifeLeft(today, 1000, 60, 40000, today, 21000)!!, 0.01f)
        assertNull(CareEngine.lifeLeft(today, 0, 0, 0, today, 100))
    }

    @Test fun districtsFillTheGaps() {
        val json = """{"last_updated_ist":"2026-12-27T11:00:00+05:30",
            "petrol":[{"city":"Bhadohi","state":"Uttar Pradesh","price":102.5},{"city":"Varanasi","state":"Uttar Pradesh","price":1.0}],
            "diesel":[{"city":"Bhadohi","state":"Uttar Pradesh","price":96.0}]}"""
        val districts = OpenFuel.parse(json, LocalDate.of(2026, 12, 28))
        assertEquals(2, districts.first().prices.size)
        assertEquals(false, districts.first().prices["petrol"]!!.stale)
        val main = listOf(districts.last().copy(slug = "varanasi"))
        assertEquals(listOf("of:Uttar Pradesh:Bhadohi", "varanasi"), OpenFuel.merge(main, districts).map { it.slug })
    }

    @Test fun migrationMatchesRoomsOwnSchema() {
        val generated = File("build/generated/ksp").walk().first { it.name.startsWith("NoxDatabase_Impl") }.readText()
        Schema.v3.forEach { assertTrue(it, generated.contains(it)) }
    }
}
