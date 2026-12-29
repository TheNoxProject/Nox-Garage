package com.noxproject.noxgarage.ui.components

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.noxproject.noxgarage.data.media.Cutout
import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.theme.Muted

/** One tap cuts out the background; one more brings the original back. */
@Composable
fun BackgroundButton(vm: GarageViewModel, photo: String, onChange: (String) -> Unit) {
    var original by rememberSaveable { mutableStateOf<String?>(null) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var problem by remember(photo) { mutableStateOf("") }
    // If another photo is picked while this one is being cut, the new one wins.
    val current by rememberUpdatedState(photo)

    if (!Cutout.isCutout(photo)) {
        OutlinedButton(enabled = !working, onClick = {
            working = true
            problem = ""
            val source = photo
            vm.removeBackground(source) { outcome ->
                working = false
                if (current != source) return@removeBackground
                outcome.onSuccess { original = source; result = it; onChange(it) }
                    .onFailure { problem = it.message ?: tr("Couldn't remove the background.", "Background नहीं हट सका।") }
            }
        }) {
            Text(
                if (working) tr("Removing… please wait", "हटा रहे हैं… रुकिए")
                else tr("Remove background", "पीछे का हिस्सा (background) हटाएँ")
            )
        }
    } else if (photo == result) {
        TextButton(onClick = { original?.let(onChange) }) { Text(tr("Use original photo", "असली फ़ोटो वापस लाएँ")) }
    }
    if (problem.isNotEmpty()) Text(problem, color = Muted)
}
