package com.noxproject.noxgarage.ui.screens.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.noxproject.noxgarage.data.db.FuelKind
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.domain.weather.ConditionsEvaluator
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.components.Silhouette
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Readout
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.toFill
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun CockpitScreen(
    vm: GarageViewModel, state: GarageState, id: Long, onBack: () -> Unit,
    onFill: (Long) -> Unit, onWeather: () -> Unit, onEdit: () -> Unit,
) {
    val vehicle = state.vehicle(id) ?: return
    val logs = state.logsFor(id)
    var editingOdometer by remember { mutableStateOf(false) }
    val pickPhoto = rememberPhotoPicker(vm) { vm.saveVehicle(vehicle.copy(mediaPath = it, photoCredit = null)) }

    NoxTheme(Color(vehicle.accentColor)) {
        val accent = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize()) {
            Screen(vehicle.name, onBack) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                        Text("  Edit")
                    }
                    OutlinedButton(onClick = pickPhoto) {
                        Text(if (vehicle.mediaPath == null) "Add photo" else "Change photo")
                    }
                }
                val twoWheeler = vehicle.vehicleType == VehicleType.TWO_WHEELER
                Text(
                    listOf(vehicle.model, vehicle.powertrain.label,
                        if (vehicle.capacity > 0) "${vehicle.capacity.fmt()} ${vehicle.powertrain.fuels.first().unit}" else "")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    color = Muted,
                )
                val reading = state.reading
                HudCard(border = accent, onClick = onWeather) {
                    Text(
                        when {
                            reading != null -> "${reading.temperature?.fmt(0) ?: "—"}° · " +
                                ConditionsEvaluator.evaluate(reading).headline(twoWheeler)
                            state.settings.weatherCity == null -> "Set your city for weather"
                            else -> "Weather · no recent reading"
                        }
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(200.dp)
                        .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent))),
                    Alignment.Center,
                ) {
                    if (vehicle.mediaPath != null) {
                        AsyncImage(File(vehicle.mediaPath), vehicle.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else {
                        Silhouette(Color(vehicle.accentColor), twoWheeler)
                    }
                }
                vehicle.photoCredit?.let { Text("Photo: $it", color = Muted, fontSize = 11.sp) }
                Text(
                    if (vehicle.odometer > 0) "${vehicle.odometer} km" else "Add odometer reading",
                    fontSize = if (vehicle.odometer > 0) 36.sp else 20.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (vehicle.odometer > 0) Color.White else accent,
                    modifier = Modifier.fillMaxWidth().clickable { editingOdometer = true }.padding(vertical = 4.dp),
                )
                if (vehicle.capacity <= 0) {
                    TextButton(onClick = onEdit) { Text("Add tank size to see range") }
                }

                if (vehicle.powertrain == Powertrain.PETROL_CNG) {
                    val cost = MileageEngine.combinedCostPerKm(logs.map { it.toFill() })
                    HudCard(border = accent) {
                        Readout("Combined fuel cost", cost?.let { "₹${it.fmt(2)}/km" } ?: "—",
                            hint = "Per-fuel mileage is hidden: the odometer can't be split between fuels")
                    }
                } else {
                    val fuel = vehicle.powertrain.fuels.first()
                    val unit = "km/${fuel.unit}"
                    val stats = MileageEngine.compute(logs.map { it.toFill() })
                    HudCard(border = accent) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Readout("Full-to-full", stats.fullToFull?.fmt() ?: "—", Modifier.weight(1f), unit)
                            Readout("Rolling", stats.rolling?.fmt() ?: "—", Modifier.weight(1f),
                                if (stats.rolling != null) "over ${stats.rollingDistance} km" else unit)
                            Readout("MID claimed", stats.midLatest?.fmt() ?: "—", Modifier.weight(1f),
                                stats.midOffset?.let {
                                    "${if (it >= 0) "+" else ""}${it.fmt()} ${if (it >= 0) "optimistic" else "pessimistic"}"
                                } ?: unit)
                        }
                    }
                    HudCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Readout("Fuel cost", stats.costPerKm?.let { "₹${it.fmt(2)}" } ?: "—", Modifier.weight(1f), "per km")
                            Readout("Est. range", stats.rangeAverage?.takeIf { vehicle.capacity > 0 }?.let { "${(it * vehicle.capacity).fmt(0)} km" } ?: "—",
                                Modifier.weight(1f), when {
                                    vehicle.capacity <= 0 -> "add tank size"
                                    fuel == FuelKind.ELECTRIC -> "full charge"
                                    else -> "full tank"
                                })
                        }
                    }
                }

                Text("LOG", color = Muted, fontSize = 12.sp)
                if (logs.isEmpty()) Text("No entries yet. Tap + to add your first.", color = Muted)
                logs.forEach { log ->
                    HudCard(onClick = { onFill(log.id) }) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("${log.odometer} km", fontWeight = FontWeight.Bold)
                            Text("₹${log.amount.fmt(0)}", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "${DateFormat.getDateInstance().format(Date(log.date))} · ${log.quantity.fmt(2)} ${log.fuel.unit}" +
                                " · ${if (log.isFull) "Full" else "Partial"}" +
                                if (log.missedPrevious) " · missed fill before" else "",
                            color = Muted, fontSize = 13.sp,
                        )
                        if (log.note.isNotBlank()) Text(log.note, color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(72.dp))
            }
            BigButton(
                if (vehicle.powertrain == Powertrain.ELECTRIC) "Log charge" else "Log fuel",
                Modifier.align(Alignment.BottomCenter).padding(16.dp),
            ) { onFill(0) }
        }

        if (editingOdometer) {
            var text by remember { mutableStateOf(if (vehicle.odometer > 0) vehicle.odometer.toString() else "") }
            AlertDialog(
                onDismissRequest = { editingOdometer = false },
                title = { Text("Update odometer") },
                text = {
                    Field(text, { text = it.filter(Char::isDigit) }, "km", number = true,
                        supporting = text.toIntOrNull()?.let { MileageEngine.odometerWarning(it, vehicle.odometer) })
                },
                confirmButton = {
                    TextButton(onClick = {
                        text.toIntOrNull()?.let { vm.setOdometer(id, it) }
                        editingOdometer = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editingOdometer = false }) { Text("Cancel") } },
            )
        }
    }
}
