package com.noxproject.noxgarage.ui.screens.onboarding

import com.noxproject.noxgarage.ui.components.FadedPhoto
import com.noxproject.noxgarage.domain.paint.PaintSampler
import android.graphics.BitmapFactory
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

/** The main colour of the vehicle in the photo. */
private fun accentFrom(path: String): Int? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 200) sample *= 2
    val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return PaintSampler.dominant(pixels, bitmap.width, bitmap.height)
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

    val pickPhoto = rememberPhotoPicker(vm) { media = it }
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

            Text("Paint colour")
            PaintPicker(accent) { accent = it }

            media?.let {
                FadedPhoto(it, "Vehicle photo", Modifier.fillMaxWidth().height(220.dp))
            }
            media?.let { path ->
                TextButton(onClick = { accentFrom(path)?.let { accent = it } }) { Text("Use colour from photo") }
            }
            OutlinedButton(onClick = pickPhoto) { Text(if (media == null) "Add photo or GIF" else "Change photo") }
            if (media != null) TextButton(onClick = { media = null }) { Text("Remove photo") }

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
