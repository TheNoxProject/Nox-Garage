package com.noxproject.noxgarage.i18n

import com.noxproject.noxgarage.i18n.tr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The app's own language choice, separate from the phone's. Screens redraw when it changes. */
object Lang {
    var hindi by mutableStateOf(false)

    /** For dates and clock times. */
    val locale: Locale get() = if (hindi) Locale("hi", "IN") else Locale("en", "IN")
}

/** Both wordings sit where they are used, so one can't be changed without seeing the other. */
fun tr(en: String, hi: String): String = if (Lang.hindi) hi else en
