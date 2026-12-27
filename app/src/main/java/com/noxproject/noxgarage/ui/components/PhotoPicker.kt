package com.noxproject.noxgarage.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.noxproject.noxgarage.ui.GarageViewModel

/** Returns a function that opens the system picker and copies the chosen image into the app. */
@Composable
fun rememberPhotoPicker(vm: GarageViewModel, onPicked: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importMedia(uri) { path -> if (path != null) onPicked(path) }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}
