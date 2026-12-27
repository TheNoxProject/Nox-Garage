package com.noxproject.noxgarage.data.network

import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder

data class WikiSummary(val title: String, val description: String, val imageUrl: String?)

object Wikipedia {
    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    fun summaryUrl(title: String) =
        "https://en.wikipedia.org/api/rest_v1/page/summary/" + encode(title.replace(' ', '_'))

    fun creditUrl(fileName: String) =
        "https://en.wikipedia.org/w/api.php?action=query&format=json&prop=imageinfo&iiprop=extmetadata&titles=" +
            encode("File:$fileName")

    fun parseSummary(json: String): WikiSummary {
        val root = JSONObject(json)
        return WikiSummary(
            root.optString("title"),
            root.optString("description"),
            root.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() },
        )
    }

    private val vehicleWords = Regex(
        "\\b(car|cars|motorcycle|motorbike|scooter|automobile|vehicle|suv|sedan|hatchback|crossover|mpv|moped)\\b",
        RegexOption.IGNORE_CASE,
    )

    fun looksLikeVehicle(description: String) = vehicleWords.containsMatchIn(description)

    /** Only freely licensed Commons files are used; Wikipedia's fair-use images are skipped. */
    fun isFreeImage(url: String) = url.startsWith("https://upload.wikimedia.org/wikipedia/commons/")

    /** .../commons/thumb/a/ab/Name.jpg/330px-Name.jpg -> Name.jpg */
    fun fileName(url: String): String {
        val parts = url.substringBefore('?').split('/')
        val name = if ("thumb" in parts) parts[parts.size - 2] else parts.last()
        return URLDecoder.decode(name.replace("+", "%2B"), "UTF-8")
    }

    fun larger(url: String) = url.replace(Regex("/\\d+px-"), "/960px-")

    fun parseCredit(json: String): String {
        val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages")
        val info = pages?.keys()?.asSequence()?.firstOrNull()
            ?.let { pages.optJSONObject(it) }
            ?.optJSONArray("imageinfo")?.optJSONObject(0)?.optJSONObject("extmetadata")
        fun value(key: String) = info?.optJSONObject(key)?.optString("value")
            ?.replace(Regex("<[^>]*>"), "")?.trim()?.takeIf { it.isNotEmpty() }
        return listOfNotNull(value("Artist"), value("LicenseShortName"), "Wikimedia Commons").joinToString(" · ")
    }
}
