package com.noxproject.noxgarage

import com.noxproject.noxgarage.data.network.OpenMeteo
import com.noxproject.noxgarage.domain.weather.ConditionsEvaluator
import com.noxproject.noxgarage.domain.weather.Mist
import com.noxproject.noxgarage.domain.weather.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionsTest {
    private fun reading(temp: Double?, dew: Double?, code: Int? = 0, vis: Double? = null, rain: Int? = null) =
        Reading(temp, null, dew, code, vis, rain)

    private fun eval(r: Reading) = ConditionsEvaluator.evaluate(r)

    @Test fun mistThresholds() {
        assertEquals(Mist.HIGH, eval(reading(15.0, 12.0)).mist)
        assertEquals(Mist.LIGHT, eval(reading(17.0, 12.0)).mist)
        assertEquals(Mist.NONE, eval(reading(17.5, 12.0)).mist)
        assertEquals(Mist.NONE, eval(reading(17.0, null)).mist)
    }

    @Test fun fogRainAndHeat() {
        assertTrue(eval(reading(20.0, 5.0, code = 48)).fog)
        assertTrue(eval(reading(20.0, 5.0, vis = 400.0)).fog)
        assertFalse(eval(reading(20.0, 5.0)).fog)
        assertTrue(eval(reading(20.0, 5.0, rain = 50)).rain)
        assertFalse(eval(reading(20.0, 5.0, rain = 49)).rain)
        assertTrue(eval(reading(40.0, 5.0)).heat)
    }

    @Test fun headlineSuitsTheVehicle() {
        val misty = eval(reading(14.0, 12.0))
        assertEquals("Mist likely on your visor", misty.headline(true))
        assertEquals("Mist likely on your windscreen", misty.headline(false))
    }

    @Test fun forecastHandlesNullsAndTakesThreeHourRain() {
        // Made-up figures in the API's shape.
        val json = """{"current":{"temperature_2m":14.0,"dew_point_2m":12.0,"visibility":null},
            "hourly":{"time":[0,3600,7200,10800,14400],"precipitation_probability":[90,10,null,60,99]}}"""
        val result = OpenMeteo.parseForecast(json, 3700)
        assertNull(result.visibility)
        assertEquals(60, result.rainChance)
    }
}
