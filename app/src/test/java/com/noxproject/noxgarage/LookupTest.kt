package com.noxproject.noxgarage

import com.noxproject.noxgarage.data.catalog.Catalog
import com.noxproject.noxgarage.data.network.Wikipedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookupTest {
    @Test fun searchMatchesEveryWord() {
        assertEquals(2, Catalog.search("swift").size)
        assertEquals(1, Catalog.search("classic enfield").size)
        assertTrue(Catalog.search("  ").isEmpty())
        assertTrue(Catalog.search("zzz").isEmpty())
    }

    @Test fun onlyCommonsImagesAreUsed() {
        assertTrue(Wikipedia.isFreeImage("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/X.jpg/330px-X.jpg"))
        assertFalse(Wikipedia.isFreeImage("https://upload.wikimedia.org/wikipedia/en/a/ab/X.jpg"))
    }

    @Test fun fileNameAndSize() {
        val url = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/My_Car%2C_red.jpg/330px-My_Car%2C_red.jpg"
        assertEquals("My_Car,_red.jpg", Wikipedia.fileName(url))
        assertTrue("/960px-" in Wikipedia.larger(url))
    }

    @Test fun rejectsNonVehiclePages() {
        assertTrue(Wikipedia.looksLikeVehicle("Subcompact car"))
        assertFalse(Wikipedia.looksLikeVehicle("Species of bird"))
    }

    @Test fun creditStripsMarkup() {
        val json = """{"query":{"pages":{"1":{"imageinfo":[{"extmetadata":{
            "Artist":{"value":"<a href='x'>Someone</a>"},"LicenseShortName":{"value":"CC BY-SA 4.0"}}}]}}}}"""
        assertEquals("Someone · CC BY-SA 4.0 · Wikimedia Commons", Wikipedia.parseCredit(json))
    }
}
