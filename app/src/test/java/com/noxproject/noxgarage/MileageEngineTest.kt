package com.noxproject.noxgarage

import com.noxproject.noxgarage.domain.fuel.Fill
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.domain.fuel.MileageEngine.Field
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MileageEngineTest {
    private fun fill(odo: Int, qty: Double, full: Boolean, missed: Boolean = false, mid: Double? = null) =
        Fill(odo, qty, qty * 100, full, missed, mid)

    @Test fun emptyAndSingleFillGiveNothing() {
        assertNull(MileageEngine.compute(emptyList()).rolling)
        assertNull(MileageEngine.compute(listOf(fill(1000, 10.0, true))).fullToFull)
    }

    @Test fun partialsArePooledBetweenFullTanks() {
        val stats = MileageEngine.compute(
            listOf(fill(1000, 30.0, true), fill(1200, 10.0, false), fill(1600, 30.0, true))
        )
        assertEquals(15.0, stats.fullToFull!!, 0.001)
    }

    @Test fun rollingExcludesLatestFill() {
        val stats = MileageEngine.compute(listOf(fill(1000, 10.0, false), fill(1300, 20.0, false)))
        assertEquals(30.0, stats.rolling!!, 0.001)
        assertEquals(300, stats.rollingDistance)
        assertEquals(1000.0 / 300, stats.costPerKm!!, 0.001)
        assertNull(stats.fullToFull)
    }

    @Test fun missedFillBreaksTheChain() {
        val fills = listOf(fill(1000, 10.0, true), fill(2000, 10.0, true, missed = true))
        assertNull(MileageEngine.compute(fills).fullToFull)
        assertNull(MileageEngine.compute(fills).rolling)
        val next = MileageEngine.compute(fills + fill(2150, 10.0, true))
        assertEquals(15.0, next.fullToFull!!, 0.001)
        assertEquals(15.0, next.rolling!!, 0.001)
    }

    @Test fun midOffsetIsPositiveWhenClusterIsOptimistic() {
        val stats = MileageEngine.compute(
            listOf(fill(1000, 10.0, true), fill(1150, 10.0, true, mid = 16.6))
        )
        assertEquals(1.6, stats.midOffset!!, 0.001)
    }

    @Test fun unsortedInputIsHandled() {
        val stats = MileageEngine.compute(listOf(fill(1150, 10.0, true), fill(1000, 10.0, true)))
        assertEquals(15.0, stats.fullToFull!!, 0.001)
    }

    @Test fun odometerWarning() {
        assertNotNull(MileageEngine.odometerWarning(900, 1000))
        assertNull(MileageEngine.odometerWarning(1100, 1000))
        assertNull(MileageEngine.odometerWarning(1, null))
    }

    @Test fun thirdFieldIsSolved() {
        assertEquals(5.0, MileageEngine.solve(null, 500.0, 100.0, Field.QUANTITY)!!, 0.001)
        assertEquals(500.0, MileageEngine.solve(5.0, null, 100.0, Field.AMOUNT)!!, 0.001)
        assertEquals(100.0, MileageEngine.solve(5.0, 500.0, null, Field.RATE)!!, 0.001)
        assertNull(MileageEngine.solve(null, 500.0, 0.0, Field.QUANTITY))
    }
}
