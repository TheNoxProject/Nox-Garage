package com.noxproject.noxgarage.ui.screens.care

import com.noxproject.noxgarage.ui.components.LocalUnits
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.toFill

@Composable
fun Glovebox(vm: GarageViewModel, state: GarageState, vehicle: VehicleEntity) {
    val box = state.care.gloveboxes.find { it.vehicleId == vehicle.id } ?: GloveboxEntity(vehicle.id)
    val units = LocalUnits.current
    var editing by remember { mutableStateOf(false) }

    OutlinedButton(onClick = { editing = true }) { Text("Edit glovebox") }
    HudCard {
        Spec("Fuel", vehicle.powertrain.label)
        Spec("Tank / battery", if (vehicle.capacity > 0) vehicle.powertrain.fuels.first().unit.let { "${units.quantity(vehicle.capacity, it).fmt()} ${units.volume(it)}" } else "—")
        Spec("Tyre PSI, front", box.frontPsi.ifBlank { "—" })
        Spec("Tyre PSI, rear", box.rearPsi.ifBlank { "—" })
        Spec("Engine oil", box.oil.ifBlank { "—" })
    }
    Secret("RC number", box.rc)
    Secret("Chassis number", box.chassis)
    Secret("Engine number", box.engine)
    Secret("Insurance policy", box.policy)
    Secret("Roadside assistance", box.roadside)

    // Range and trip cost, from this vehicle's own mileage.
    val fuel = vehicle.powertrain.fuels.first()
    val logs = state.logsFor(vehicle.id)
    val average = if (vehicle.powertrain.fuels.size > 1) null
    else MileageEngine.compute(logs.map { it.toFill() }).rangeAverage
    val rate = logs.filter { it.fuel == fuel }.maxByOrNull { it.date }?.rate
        ?: fuel.feedKey?.takeIf { units.currency == "₹" }?.let { state.city?.prices?.get(it)?.price }
    var distance by remember { mutableStateOf("") }
    HudCard {
        Text("Trip estimate", fontWeight = FontWeight.Bold)
        if (average == null) Text(
            if (vehicle.powertrain.fuels.size > 1) "Not available for two-fuel vehicles." else "Log two fills to unlock this.",
            color = Muted,
        ) else {
            Field(distance, { distance = it }, "Distance (${units.distance})", number = true)
            distance.toDoubleOrNull()?.let { km ->
                // [km] is in the shown unit; convert before using the metric average.
                val quantity = km * (if (units.miles) 1.609344 else 1.0) / average
                Text("${units.quantity(quantity, fuel.unit).fmt()} ${units.volume(fuel.unit)}" +
                    (rate?.let { " · about ${units.money(quantity * it)}" } ?: ""))
            }
        }
    }

    DossierCard(state, vehicle, box)

    if (editing) {
        var draft by remember { mutableStateOf(box) }
        FormDialog("Glovebox", { editing = false }, { vm.save(draft) }) {
            Field(draft.frontPsi, { draft = draft.copy(frontPsi = it) }, "Tyre PSI, front")
            Field(draft.rearPsi, { draft = draft.copy(rearPsi = it) }, "Tyre PSI, rear")
            Field(draft.oil, { draft = draft.copy(oil = it) }, "Oil grade and quantity")
            Field(draft.rc, { draft = draft.copy(rc = it) }, "RC number")
            Field(draft.chassis, { draft = draft.copy(chassis = it) }, "Chassis number")
            Field(draft.engine, { draft = draft.copy(engine = it) }, "Engine number")
            Field(draft.policy, { draft = draft.copy(policy = it) }, "Insurance policy number")
            Field(draft.roadside, { draft = draft.copy(roadside = it) }, "Roadside assistance number")
        }
    }
}

@Composable
private fun Spec(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label, color = Muted)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

/** Hidden until asked for. */
@Composable
private fun Secret(label: String, value: String) {
    var shown by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    HudCard {
        Text(label, color = Muted)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                when { value.isBlank() -> "—"; shown -> value; else -> "••••••••" },
                Modifier.weight(1f), fontWeight = FontWeight.Bold,
            )
            if (value.isNotBlank()) {
                TextButton(onClick = { shown = !shown }) { Text(if (shown) "Hide" else "Show") }
                TextButton(onClick = { clipboard.setText(AnnotatedString(value)) }) { Text("Copy") }
            }
        }
    }
}
