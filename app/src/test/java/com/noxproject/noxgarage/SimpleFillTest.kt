package com.noxproject.noxgarage

import com.noxproject.noxgarage.domain.fuel.SimpleFill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleFillTest {
    @Test fun moneyAndPriceGiveLitres() {
        assertEquals(10.0, SimpleFill.solve(1000.0, null, 100.0)!!.quantity, 1e-9)
    }

    @Test fun typedLitresWinOverThePrice() {
        assertEquals(125.0, SimpleFill.solve(1000.0, 8.0, 100.0)!!.rate, 1e-9)
        assertEquals(800.0, SimpleFill.solve(null, 8.0, 100.0)!!.amount, 1e-9)
    }

    @Test fun notEnoughIsNothing() {
        assertNull(SimpleFill.solve(1000.0, null, null))
        assertNull(SimpleFill.solve(null, null, 100.0))
        assertNull(SimpleFill.solve(0.0, null, 100.0))
    }

    @Test fun oddReadingsAreQueried() {
        assertTrue(SimpleFill.unusual(900, 1000))
        assertTrue(SimpleFill.unusual(5000, 1000))
        assertFalse(SimpleFill.unusual(1400, 1000))
        assertFalse(SimpleFill.unusual(1400, null))
    }
}
