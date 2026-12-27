package com.noxproject.noxgarage.ui.screens.onboarding

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.noxproject.noxgarage.ui.components.PaintPicker
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import java.io.File
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.components.Dial
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.Silhouette
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.PaintPresets
import com.noxproject.noxgarage.ui.theme.Soft

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Screen(null, null) {
        Text("NOX GARAGE", color = Muted, fontSize = 14.sp, letterSpacing = 6.sp)
        Dial(accent)
        Column {
            Text("YOUR RIDE,", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold)
            Text("READ LIKE A COCKPIT.", color = accent, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column {
            Feature("MILEAGE", "Full tank or partial, both tracked")
            Feature("WEATHER", "Mist, fog, rain and heat before you leave")
            Feature("PRIVATE", "Your records stay on this phone")
        }
        BigButton("Open the garage", onClick = onStart)
    }
}

@Composable
private fun Feature(title: String, text: String) {
    HorizontalDivider()
    Row(Modifier.padding(vertical = 14.dp), Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.width(100.dp), fontWeight = FontWeight.Bold)
        Text(text, Modifier.weight(1f), color = Soft, fontSize = 14.sp)
    }
}

/** One screen: name and colour. Type and fuel are preselected; the photo is optional. */
@Composable
fun NameScreen(vm: GarageViewModel, onBack: (() -> Unit)?, onSaved: (Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var paint by rememberSaveable { mutableIntStateOf(PaintPresets[0].second) }
    var type by rememberSaveable { mutableStateOf(VehicleType.FOUR_WHEELER) }
    var power by rememberSaveable { mutableStateOf(Powertrain.PETROL) }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val pickPhoto = rememberPhotoPicker(vm) { photo = it }

    NoxTheme(Color(paint)) {
        Screen(null, onBack) {
            Text("WHAT DO YOU\nDRIVE OR RIDE?", fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
            Field(name, { name = it }, "Car or bike name, e.g. Swift")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VehicleType.entries.forEach { FilterChip(type == it, { type = it }, { Text(it.label) }) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Powertrain.entries.forEach { FilterChip(power == it, { power = it }, { Text(it.label) }) }
            }
            val file = photo
            if (file != null) {
                AsyncImage(File(file), "Your photo", Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit)
            } else {
                Silhouette(Color(paint), type == VehicleType.TWO_WHEELER)
            }
            OutlinedButton(onClick = pickPhoto) { Text(if (file == null) "Add your own photo (optional)" else "Change photo") }
            Text("Paint colour", color = Muted)
            PaintPicker(paint) { paint = it }
            BigButton("Park it in my garage", enabled = name.isNotBlank() && !saving) {
                saving = true
                vm.addVehicle(
                    VehicleEntity(
                        name = name.trim(), vehicleType = type, model = "", odometer = 0, powertrain = power,
                        capacity = 0.0, accentColor = paint, mediaPath = photo, sortOrder = Int.MAX_VALUE,
                    ),
                    onSaved,
                )
            }
        }
    }
}
