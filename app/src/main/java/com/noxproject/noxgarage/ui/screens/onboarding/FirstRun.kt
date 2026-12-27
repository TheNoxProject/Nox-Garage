package com.noxproject.noxgarage.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.catalog.Catalog
import com.noxproject.noxgarage.data.catalog.CatalogEntry
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.components.Dial
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.Silhouette
import com.noxproject.noxgarage.ui.components.fmt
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

/** Step one: only a name and a colour. */
@Composable
fun NameScreen(onBack: (() -> Unit)?, onFind: (name: String, paint: Int) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var paint by rememberSaveable { mutableIntStateOf(PaintPresets[0].second) }
    NoxTheme(Color(paint)) {
        Screen(null, onBack) {
            Text("WHAT DO YOU\nDRIVE OR RIDE?", fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
            Field(name, { name = it }, "Car or bike name, e.g. Swift")
            val twoWheeler = Catalog.search(name).firstOrNull()?.type == VehicleType.TWO_WHEELER
            Silhouette(Color(paint), twoWheeler)
            Text("Paint: ${PaintPresets.first { it.second == paint }.first}", color = Muted)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                PaintPresets.forEach { (label, value) ->
                    Box(
                        Modifier.size(48.dp)
                            .border(3.dp, if (value == paint) Color.White else Color.Black, CircleShape)
                            .padding(5.dp).background(Color(value), CircleShape)
                            .clickable { paint = value }
                            .semantics { contentDescription = label }
                    )
                }
            }
            BigButton("Find my model", enabled = name.isNotBlank()) { onFind(name.trim(), paint) }
        }
    }
}

/** Step two: pick a match, or keep just the name and colour. */
@Composable
fun PickScreen(
    vm: GarageViewModel, state: GarageState, name: String, paint: Int,
    onBack: () -> Unit, onSaved: (Long) -> Unit,
) {
    val matches = remember(name) { Catalog.search(name) }
    var picked by rememberSaveable { mutableIntStateOf(if (matches.size == 1) 0 else -1) }
    var type by rememberSaveable { mutableStateOf(VehicleType.FOUR_WHEELER) }
    var saving by remember { mutableStateOf(false) }
    val offline = state.settings.offlineOnly

    fun save(entry: CatalogEntry?) {
        if (saving) return
        saving = true
        vm.addVehicle(
            VehicleEntity(
                name = entry?.name ?: name, vehicleType = entry?.type ?: type, model = "",
                odometer = 0, powertrain = entry?.powertrain ?: Powertrain.PETROL,
                capacity = entry?.capacity ?: 0.0, accentColor = paint, sortOrder = Int.MAX_VALUE,
            ),
            // For a name that isn't listed, the typed name is tried as a page title.
            entry?.wikiTitle ?: name,
            onSaved,
        )
    }

    NoxTheme(Color(paint)) {
        val accent = MaterialTheme.colorScheme.primary
        Screen(null, onBack) {
            Text("Results for \"$name\"", color = Muted, fontSize = 13.sp)
            Text(if (matches.isEmpty()) "NOT IN THE LIST" else "WHICH ONE IS YOURS?",
                fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            matches.forEachIndexed { index, entry ->
                HudCard(
                    border = if (index == picked) accent else MaterialTheme.colorScheme.outline,
                    onClick = { picked = index },
                ) {
                    Text(entry.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    val unit = if (entry.powertrain == Powertrain.ELECTRIC) "battery" else "tank"
                    val size = if (entry.capacity > 0) " · ${entry.capacity.fmt()} L $unit" else ""
                    Text(entry.powertrain.label + size, color = Soft, fontSize = 13.sp)
                }
            }
            if (matches.isNotEmpty()) {
                Text("Tank sizes are a guide. Check your owner's manual.", color = Muted, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Offline Only Mode")
                Switch(offline, { vm.setOfflineOnly(it) })
            }
            Text(
                if (offline) "No photo will be fetched."
                else "A photo is looked up on Wikipedia. Only the model name is sent.",
                color = Muted, fontSize = 12.sp,
            )
            if (matches.isNotEmpty()) {
                BigButton("Park it in my garage", enabled = picked >= 0 && !saving) { save(matches[picked]) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == VehicleType.FOUR_WHEELER, { type = VehicleType.FOUR_WHEELER }, { Text("Car") })
                    FilterChip(type == VehicleType.TWO_WHEELER, { type = VehicleType.TWO_WHEELER }, { Text("Two-wheeler") })
                }
            }
            TextButton(onClick = { save(null) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                Text(if (matches.isEmpty()) "Save name and colour" else "Not listed? Save name and colour only")
            }
        }
    }
}
