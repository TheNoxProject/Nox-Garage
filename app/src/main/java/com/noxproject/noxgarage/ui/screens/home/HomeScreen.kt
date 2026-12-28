package com.noxproject.noxgarage.ui.screens.home

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.FadedPhoto
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.domain.weather.ConditionsEvaluator
import com.noxproject.noxgarage.ui.components.Silhouette
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Readout
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.readable
import java.util.Calendar
import java.time.LocalDate
import com.noxproject.noxgarage.domain.care.CareEngine
import com.noxproject.noxgarage.domain.care.Urgency
import com.noxproject.noxgarage.ui.screens.care.color

@Composable
fun HomeScreen(state: GarageState, onOpen: (Long) -> Unit, onSettings: () -> Unit, onWeather: () -> Unit, onPrices: () -> Unit, onFill: (Long) -> Unit) {
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val activeIds = state.active.map { it.id }.toSet()
    val units = LocalUnits.current
    val today = LocalDate.now()
    val firstDay = today.withDayOfMonth(1).toEpochDay()
    val spend = state.logs.filter { it.vehicleId in activeIds && it.date >= monthStart }.sumOf { it.amount } +
        state.care.services.filter { it.vehicleId in activeIds && it.day >= firstDay }.sumOf { it.cost } +
        state.care.mods.filter { it.vehicleId in activeIds && it.day >= firstDay }.sumOf { it.price }
    val dues = state.active.associate { it.id to state.dues(it, today.toEpochDay()) }
    val nearest = state.active.flatMap { v -> dues.getValue(v.id).map { v to it } }
        .minByOrNull { (_, item) -> item.second.daysLeft ?: Long.MAX_VALUE }

    Screen("Nox Garage", null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Readout(tr("This month's spend", "इस महीने का खर्च"), units.money(spend))
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, tr("Settings", "सेटिंग")) }
        }
        if (nearest != null) {
            val (vehicle, item) = nearest
            HudCard(border = item.second.urgency.color, onClick = { onOpen(vehicle.id) }) {
                Text("${item.first.label} · ${vehicle.name}: ${item.second.text(units)}")
            }
        }
        val headline = state.reading?.let { ConditionsEvaluator.evaluate(it).headline(false) }
        if (headline != null || state.settings.weatherCity == null) {
            HudCard(onClick = onWeather) {
                Text(
                    if (headline == null) tr("Set your city for weather", "मौसम के लिए अपना शहर चुनें")
                    else "${state.reading?.temperature?.fmt(0) ?: "—"}° · ${headline.replace("your windscreen", "glass").replace("आगे के शीशे", "शीशे")}"
                )
            }
        }
        HudCard(onClick = onPrices) {
            val city = state.city
            val petrol = city?.prices?.get("petrol")
            Text(
                if (city == null || petrol == null) tr("Fuel prices: tap to set up", "तेल का भाव: चुनने के लिए दबाएँ")
                else tr("Petrol ₹${petrol.price.fmt(2)} · ${city.name} · as of ${petrol.asOf}", "पेट्रोल ₹${petrol.price.fmt(2)} · ${city.name} · तारीख ${petrol.asOf}")
            )
        }
        state.active.forEach { vehicle ->
            val accent = Color(vehicle.accentColor).readable()
            HudCard(border = accent.copy(alpha = 0.55f), onClick = { onOpen(vehicle.id) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (vehicle.mediaPath != null) {
                        FadedPhoto(vehicle.mediaPath, null, Modifier.size(width = 148.dp, height = 96.dp))
                    } else {
                        Silhouette(Color(vehicle.accentColor), vehicle.vehicleType == VehicleType.TWO_WHEELER, Modifier.width(96.dp))
                    }
                    Column {
                        CareEngine.worst(dues.getValue(vehicle.id).map { it.second })?.let { urgency ->
                            Text(
                                when (urgency) { Urgency.OK -> tr("● All good", "● सब ठीक"); Urgency.SOON -> tr("● Due soon", "● तारीख पास है"); else -> tr("● Overdue", "● तारीख निकल गई") },
                                color = urgency.color, fontSize = 12.sp,
                            )
                        }
                        Text(vehicle.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (vehicle.model.isNotBlank()) Text(vehicle.model, color = Muted)
                        Text(if (vehicle.odometer > 0) units.distanceText(vehicle.odometer) else tr("No reading yet", "अभी रीडिंग नहीं"), color = accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            BigButton(
                if (vehicle.powertrain == Powertrain.ELECTRIC) tr("Add charge: ${vehicle.name}", "चार्ज लिखें: ${vehicle.name}") else tr("Add fuel: ${vehicle.name}", "तेल लिखें: ${vehicle.name}"),
            ) { onFill(vehicle.id) }
        }
        if (state.active.isEmpty()) Text(tr("All vehicles are archived (hidden). Restore one in Settings.", "सभी गाड़ियाँ छिपाई हुई हैं। सेटिंग में किसी को वापस लाएँ।"), color = Muted)
    }
}
