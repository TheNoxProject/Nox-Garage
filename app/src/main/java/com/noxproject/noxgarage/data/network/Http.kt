package com.noxproject.noxgarage.data.network

import java.net.HttpURLConnection
import java.net.URL

/** Wikimedia asks clients to identify themselves. Nothing about the user is included. */
private const val AGENT = "NoxGarage/0.2 (https://github.com/TheNoxProject/Nox-Garage)"

/** Blocking GET; call off the main thread. */
fun <T> httpGet(url: String, read: (java.io.InputStream) -> T): T {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 20_000
    connection.setRequestProperty("User-Agent", AGENT)
    try {
        check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
        return connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}

fun httpText(url: String): String = httpGet(url) { it.bufferedReader().readText() }
