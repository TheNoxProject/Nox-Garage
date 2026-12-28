package com.noxproject.noxgarage.ui.screens.care

import com.noxproject.noxgarage.i18n.tr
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

    OutlinedButton(onClick = { editing = true }) { Text(tr("Edit details", "जानकारी बदलें")) }
    HudCard {
        Spec(tr("Fuel", "ईंधन"), vehicle.powertrain.label)
        Spec(tr("Tank / battery", "टंकी / बैटरी"), if (vehicle.capacity > 0) vehicle.powertrain.fuels.first().unit.let { "${units.quantity(vehicle.capacity, it).fmt()} ${units.volume(it)}" } else "—")
        Spec(tr("Front tyre air (PSI)", "आगे के टायर की हवा (PSI)"), box.frontPsi.ifBlank { "—" })
        Spec(tr("Rear tyre air (PSI)", "पीछे के टायर की हवा (PSI)"), box.rearPsi.ifBlank { "—" })
        Spec(tr("Engine oil", "इंजन ऑयल"), box.oil.ifBlank { "—" })
    }
    Secret(tr("RC number (registration card)", "RC नंबर (रजिस्ट्रेशन कार्ड)"), box.rc)
    Secret(tr("Chassis number (frame number)", "चेसिस नंबर (गाड़ी के ढांचे का नंबर)"), box.chassis)
    Secret(tr("Engine number", "इंजन नंबर"), box.engine)
    Secret(tr("Insurance policy", "बीमा पॉलिसी"), box.policy)
    Secret(tr("Roadside help (if the vehicle breaks down)", "रोडसाइड मदद (रास्ते में गाड़ी खराब होने पर)"), box.roadside)

    // Range and trip cost, from this vehicle's own mileage.
    val fuel = vehicle.powertrain.fuels.first()
    val logs = state.logsFor(vehicle.id)
    val average = if (vehicle.powertrain.fuels.size > 1) null
    else MileageEngine.compute(logs.map { it.toFill() }).rangeAverage
    val rate = logs.filter { it.fuel == fuel }.maxByOrNull { it.date }?.rate
        ?: fuel.feedKey?.takeIf { units.currency == "₹" }?.let { state.city?.prices?.get(it)?.price }
    var distance by remember { mutableStateOf("") }
    HudCard {
        Text(tr("Trip cost estimate", "सफ़र के खर्च का अंदाज़ा"), fontWeight = FontWeight.Bold)
        if (average == null) Text(
            if (vehicle.powertrain.fuels.size > 1) tr("Not available for two-fuel vehicles.", "दो ईंधन वाली गाड़ी के लिए उपलब्ध नहीं।") else tr("Write two fuel fills to see this.", "दो बार तेल भरना लिखें, फिर यह दिखेगा।"),
            color = Muted,
        ) else {
            Field(distance, { distance = it }, tr("Distance (${units.distance})", "दूरी (${units.distance})"), number = true)
            distance.toDoubleOrNull()?.let { km ->
                // [km] is in the shown unit; convert before using the metric average.
                val quantity = km * (if (units.miles) 1.609344 else 1.0) / average
                Text("${units.quantity(quantity, fuel.unit).fmt()} ${units.volume(fuel.unit)}" +
                    (rate?.let { tr(" · about ", " · लगभग ") + units.money(quantity * it) } ?: ""))
            }
        }
    }

    DossierCard(state, vehicle, box)

    if (editing) {
        var draft by remember { mutableStateOf(box) }
        FormDialog(tr("Vehicle details", "गाड़ी की जानकारी"), { editing = false }, { vm.save(draft) }) {
            Field(draft.frontPsi, { draft = draft.copy(frontPsi = it) }, tr("Front tyre air (PSI)", "आगे के टायर की हवा (PSI)"))
            Field(draft.rearPsi, { draft = draft.copy(rearPsi = it) }, tr("Rear tyre air (PSI)", "पीछे के टायर की हवा (PSI)"))
            Field(draft.oil, { draft = draft.copy(oil = it) }, tr("Oil type (grade) and amount", "इंजन ऑयल की किस्म (grade) और मात्रा"))
            Field(draft.rc, { draft = draft.copy(rc = it) }, tr("RC number (registration card)", "RC नंबर (रजिस्ट्रेशन कार्ड)"))
            Field(draft.chassis, { draft = draft.copy(chassis = it) }, tr("Chassis number (frame number)", "चेसिस नंबर (गाड़ी के ढांचे का नंबर)"))
            Field(draft.engine, { draft = draft.copy(engine = it) }, tr("Engine number", "इंजन नंबर"))
            Field(draft.policy, { draft = draft.copy(policy = it) }, tr("Insurance policy number", "बीमा पॉलिसी नंबर"))
            Field(draft.roadside, { draft = draft.copy(roadside = it) }, tr("Roadside help (breakdown) number", "रोडसाइड मदद (रास्ते में खराबी) का नंबर"))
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
                TextButton(onClick = { shown = !shown }) { Text(if (shown) tr("Hide", "छिपाएँ") else tr("Show", "देखें")) }
                TextButton(onClick = { clipboard.setText(AnnotatedString(value)) }) { Text(tr("Copy", "कॉपी")) }
            }
        }
    }
}
