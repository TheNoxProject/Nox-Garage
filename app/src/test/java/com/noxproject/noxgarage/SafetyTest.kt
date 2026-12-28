package com.noxproject.noxgarage

import com.noxproject.noxgarage.alarm.AlarmPlan
import com.noxproject.noxgarage.domain.backup.MediaName
import com.noxproject.noxgarage.security.Pin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SafetyTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test fun onlyFutureRingsAtNine() {
        val now = LocalDate.of(2026, 12, 28).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val rings = AlarmPlan.rings(2, 1, "PUC", "Swift", LocalDate.of(2027, 1, 10).toEpochDay(), now, zone)
        assertEquals(listOf(211, 212), rings.map { it.code })
        assertEquals(LocalDate.of(2027, 1, 3).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), rings.first().at)
        assertTrue(AlarmPlan.rings(2, 1, "PUC", "Swift", LocalDate.of(2026, 12, 28).toEpochDay(), now, zone).isEmpty())
    }

    @Test fun pinIsSaltedAndChecked() {
        val salt = Pin.newSalt()
        val hash = Pin.hash("2580", salt)
        assertTrue(Pin.matches("2580", salt, hash))
        assertFalse(Pin.matches("2581", salt, hash))
        assertFalse(hash == Pin.hash("2580", Pin.newSalt()))
    }

    @Test fun backupCannotWriteOutsideItsFolder() {
        assertEquals("media_ab-1.jpg", MediaName.fromEntry("media/media_ab-1.jpg"))
        assertNull(MediaName.fromEntry("media/../databases/nox_garage.db"))
        assertNull(MediaName.fromEntry("media/media_x/../../y.jpg"))
    }
}
