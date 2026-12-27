package com.noxproject.noxgarage

import com.noxproject.noxgarage.data.network.FuelRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelRateTest {
    // Made-up figures in the feed's shape.
    private val sample = """{"generated":"2026-01-02","cities":{"sample":{"name":"Sample","state":"S",
        "fuels":{"petrol":{"price":100.5,"as_of":"2026-01-02","stale":false},
        "cng":{"price":80.0,"as_of":"2025-11-01","stale":true},"diesel":{"price":null}}}}}"""

    @Test fun parsesPerFuelDatesAndSkipsMissingPrices() {
        val city = FuelRate.parse(sample).single()
        assertEquals("2026-01-02", city.prices.getValue("petrol").asOf)
        assertTrue(city.prices.getValue("cng").stale)
        assertFalse("diesel" in city.prices)
    }

    @Test fun fetchesAtMostDailyAndNeverOffline() {
        val day = 86_400_000L
        assertTrue(FuelRate.shouldFetch(false, 0, day))
        assertFalse(FuelRate.shouldFetch(false, day, day + 1000))
        assertTrue(FuelRate.shouldFetch(false, day, 2 * day))
        assertFalse(FuelRate.shouldFetch(true, 0, day))
    }
}
