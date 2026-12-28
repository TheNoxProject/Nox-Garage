package com.noxproject.noxgarage.ui.screens.onboarding

import com.noxproject.noxgarage.i18n.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.components.FadedPhoto
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.PaintPicker
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.PaintPresets
import java.io.File

@Composable
fun VehicleFormScreen(vm: GarageViewModel, existing: VehicleEntity?, onDone: () -> Unit, onBack: (() -> Unit)?) {
    val units = LocalUnits.current
    var model3d by rememberSaveable { mutableStateOf(existing?.modelPath) }
    var modelStatus by rememberSaveable { mutableStateOf("") }
    val pickModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            modelStatus = tr("Copying…", "कॉपी हो रहा है…")
            vm.importModel(uri) { result ->
                result.onSuccess { model3d = it; modelStatus = tr("Added. Tap Save vehicle.", "जुड़ गया। “गाड़ी सेव करें” दबाएँ।") }
                    .onFailure { modelStatus = it.message ?: tr("Couldn't read that file.", "यह फ़ाइल पढ़ी नहीं जा सकी।") }
            }
        }
    }
    val tankUnit = existing?.powertrain?.fuels?.first()?.unit ?: "L"
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var model by rememberSaveable { mutableStateOf(existing?.model ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.vehicleType ?: VehicleType.TWO_WHEELER) }
    var power by rememberSaveable { mutableStateOf(existing?.powertrain ?: Powertrain.PETROL) }
    var odometer by rememberSaveable { mutableStateOf(existing?.odometer?.takeIf { it > 0 }?.let { units.distance(it).toString() } ?: "") }
    var capacity by rememberSaveable { mutableStateOf(existing?.capacity?.takeIf { it > 0 }?.let { units.quantity(it, tankUnit).let { q -> if (units.volume(tankUnit) == tankUnit) q.toString() else q.fmt(2) } } ?: "") }
    var accent by rememberSaveable { mutableIntStateOf(existing?.accentColor ?: PaintPresets[0].second) }
    var media by rememberSaveable { mutableStateOf(existing?.mediaPath) }

    val pickPhoto = rememberPhotoPicker(vm) { media = it }
    val valid = name.isNotBlank()

    NoxTheme(Color(accent)) {
        Screen(if (existing == null) tr("Add your vehicle", "अपनी गाड़ी जोड़ें") else tr("Edit vehicle", "गाड़ी की जानकारी बदलें"), onBack) {
            Field(name, { name = it }, tr("Name", "नाम"))
            Field(model, { model = it }, tr("Model / year", "मॉडल / साल"))
            Chips(VehicleType.entries, type, { it.label }) { type = it }
            Chips(Powertrain.entries, power, { it.label }) { power = it }
            Field(odometer, { odometer = it.filter(Char::isDigit) }, tr("Odometer (km meter) reading now (${units.distance})", "ओडोमीटर (km मीटर) की अभी की रीडिंग (${units.distance})"), number = true)
            val capacityLabel = when (power) {
                Powertrain.ELECTRIC -> tr("Battery size (kWh, electricity units)", "बैटरी कितनी बड़ी है (kWh, बिजली की यूनिट)")
                Powertrain.CNG -> tr("CNG (gas) tank (kg)", "CNG (गैस) टंकी (kg)")
                Powertrain.PETROL_CNG -> tr("Petrol tank (L)", "पेट्रोल टंकी (L)")
                else -> tr("Tank size (${units.volume("L")})", "टंकी कितनी बड़ी है (${units.volume("L")})")
            }
            Field(capacity, { capacity = it }, capacityLabel, number = true)

            Text(tr("Paint colour", "गाड़ी का रंग"))
            PaintPicker(accent, media) { accent = it }

            media?.let {
                FadedPhoto(it, tr("Vehicle photo", "गाड़ी की फ़ोटो"), Modifier.fillMaxWidth().height(220.dp))
            }
            OutlinedButton(onClick = pickPhoto) { Text(if (media == null) tr("Add photo or GIF (moving picture)", "फ़ोटो या GIF (चलती तस्वीर) लगाएँ") else tr("Change photo", "फ़ोटो बदलें")) }
            if (media != null) TextButton(onClick = { media = null }) { Text(tr("Remove photo", "फ़ोटो हटाएँ")) }

            Text(tr("3D model (a picture you can turn, optional)", "3D मॉडल (घूमने वाली तस्वीर, ज़रूरी नहीं)"))
            Text(tr("Add a .glb file of your vehicle to turn it around on its page. The app can't find one for you.", "गाड़ी की .glb (3D मॉडल) फ़ाइल जोड़ें, फिर उसे घुमाकर देख सकते हैं। ऐप खुद यह फ़ाइल नहीं ढूँढ सकता।"), color = Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickModel.launch(arrayOf("*/*")) }) {
                    Text(if (model3d == null) tr("Add 3D model", "3D मॉडल जोड़ें") else tr("Change model", "मॉडल बदलें"))
                }
                if (model3d != null) TextButton(onClick = { model3d = null }) { Text(tr("Remove", "हटाएँ")) }
            }
            if (modelStatus.isNotEmpty()) Text(modelStatus, color = Muted)

            Button(
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    vm.saveVehicle(
                        VehicleEntity(
                            id = existing?.id ?: 0,
                            name = name.trim(), vehicleType = type, model = model.trim(),
                            odometer = units.km(odometer, existing?.odometer) ?: 0, powertrain = power,
                            capacity = capacity.toDoubleOrNull()?.let { units.toMetric(it, power.fuels.first().unit) } ?: 0.0,
                            accentColor = accent, mediaPath = media,
                            sortOrder = existing?.sortOrder ?: Int.MAX_VALUE,
                            archived = existing?.archived ?: false, modelPath = model3d,
                            photoCredit = existing?.photoCredit?.takeIf { media == existing?.mediaPath },
                        )
                    )
                    onDone()
                },
            ) { Text(tr("Save vehicle", "गाड़ी सेव करें")) }
        }
    }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onPick(it) }, { Text(label(it)) }) }
    }
}
