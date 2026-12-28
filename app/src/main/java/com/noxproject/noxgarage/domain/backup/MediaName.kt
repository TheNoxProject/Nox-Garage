package com.noxproject.noxgarage.domain.backup

/** Only our own flat file names are accepted from a backup, so nothing can be written elsewhere. */
object MediaName {
    private val safe = Regex("media_[A-Za-z0-9-]+\\.[A-Za-z0-9]{1,5}")

    fun fromEntry(entry: String): String? =
        entry.takeIf { it.startsWith("media/") }?.removePrefix("media/")?.takeIf { safe.matches(it) }
}
