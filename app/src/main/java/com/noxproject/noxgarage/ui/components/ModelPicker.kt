package com.noxproject.noxgarage.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.theme.Muted

@Composable
fun ModelPicker(vm: GarageViewModel, path: String?, onChange: (String?) -> Unit) {
    var status by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            status = tr("Copying…", "कॉपी हो रहा है…")
            vm.importModel(uri) { result ->
                result.onSuccess { onChange(it); status = tr("3D model added.", "3D मॉडल जुड़ गया।") }
                    .onFailure { status = it.message ?: tr("Couldn't read that file.", "यह फ़ाइल पढ़ी नहीं जा सकी।") }
            }
        }
    }
    Text(tr("3D model (a picture you can turn, optional)", "3D मॉडल (घूमने वाली तस्वीर, ज़रूरी नहीं)"))
    Text(
        tr(
            "Add a .glb file of your vehicle to turn it around on its page. The app can't make or find one for you.",
            "गाड़ी की .glb (3D मॉडल) फ़ाइल जोड़ें, फिर उसे घुमाकर देख सकते हैं। ऐप खुद यह फ़ाइल न बना सकता है, न ढूँढ सकता है।",
        ),
        color = Muted,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }) {
            Text(if (path == null) tr("Add 3D model", "3D मॉडल जोड़ें") else tr("Change model", "मॉडल बदलें"))
        }
        if (path != null) TextButton(onClick = { onChange(null); status = "" }) { Text(tr("Remove", "हटाएँ")) }
    }
    if (status.isNotEmpty()) Text(status, color = Muted)
}
