package com.noxproject.noxgarage.ui.screens.onboarding

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.PaintPresets
import java.io.File

/** Picks a preset-safe accent from a photo; dull or extreme colours keep the current choice. */
private fun accentFrom(path: String): Int? {
    val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 8 }) ?: return null
    val swatch = Palette.from(bitmap).generate().vibrantSwatch ?: return null
    val (_, saturation, lightness) = swatch.hsl
    if (saturation < 0.25f || lightness !in 0.2f..0.7f) return null
    val hsl = swatch.hsl.copyOf().also { it[1] = minOf(it[1], 0.65f) }
    return androidx.core.graphics.ColorUtils.HSLToColor(hsl)
}

@Composable
fun VehicleFormScreen(vm: GarageViewModel, existing: VehicleEntity?, onDone: () -> Unit, onBack: (() -> Unit)?) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var model by rememberSaveable { mutableStateOf(existing?.model ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.vehicleType ?: VehicleType.TWO_WHEELER) }
    var power by rememberSaveable { mutableStateOf(existing?.powertrain ?: Powertrain.PETROL) }
    var odometer by rememberSaveable { mutableStateOf(existing?.odometer?.takeIf { it > 0 }?.toString() ?: "") }
    var capacity by rememberSaveable { mutableStateOf(existing?.capacity?.takeIf { it > 0 }?.toString() ?: "") }
    var accent by rememberSaveable { mutableIntStateOf(existing?.accentColor ?: PaintPresets[0].second) }
    var media by rememberSaveable { mutableStateOf(existing?.mediaPath) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importMedia(uri) { path -> media = path ?: media }
    }
    // A downloaded photo can arrive while this form is open.
    LaunchedEffect(existing?.mediaPath) { if (media == null) media = existing?.mediaPath }
    val valid = name.isNotBlank()

    NoxTheme(Color(accent)) {
        Screen(if (existing == null) "Add your vehicle" else "Edit vehicle", onBack) {
            Field(name, { name = it }, "Name")
            Field(model, { model = it }, "Model / year")
            Chips(VehicleType.entries, type, { it.label }) { type = it }
            Chips(Powertrain.entries, power, { it.label }) { power = it }
            Field(odometer, { odometer = it.filter(Char::isDigit) }, "Current odometer (km)", number = true)
            val capacityLabel = when (power) {
                Powertrain.ELECTRIC -> "Battery capacity (kWh)"
                Powertrain.CNG -> "CNG capacity (kg)"
                Powertrain.PETROL_CNG -> "Petrol tank (L)"
                else -> "Tank capacity (L)"
            }
            Field(capacity, { capacity = it }, capacityLabel, number = true)

            Text("Paint accent")
            Chips(PaintPresets, PaintPresets.find { it.second == accent }, { it.first }) { accent = it.second }

            media?.let {
                AsyncImage(File(it), "Vehicle photo", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Crop)
            }
            media?.let { path ->
                TextButton(onClick = { accentFrom(path)?.let { accent = it } }) { Text("Use colour from photo") }
            }
            OutlinedButton(onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(if (media == null) "Add photo or GIF (optional)" else "Change photo") }

            Button(
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    vm.saveVehicle(
                        VehicleEntity(
                            id = existing?.id ?: 0,
                            name = name.trim(), vehicleType = type, model = model.trim(),
                            odometer = odometer.toIntOrNull() ?: 0, powertrain = power,
                            capacity = capacity.toDoubleOrNull() ?: 0.0,
                            accentColor = accent, mediaPath = media,
                            sortOrder = existing?.sortOrder ?: Int.MAX_VALUE,
                            archived = existing?.archived ?: false,
                            photoCredit = existing?.photoCredit?.takeIf { media == existing?.mediaPath },
                        )
                    )
                    onDone()
                },
            ) { Text("Save vehicle") }
        }
    }
}

@Composable
private fun <T> Chips(options: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(it == selected, { onPick(it) }, { Text(label(it)) }) }
    }
}
