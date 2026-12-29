package com.noxproject.noxgarage.ui.screens.cockpit

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.ui.components.ModelViewer
import androidx.compose.foundation.layout.Column
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.FadedPhoto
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
import androidx.compose.runtime.saveable.rememberSaveable
import com.noxproject.noxgarage.data.db.CareKind
import com.noxproject.noxgarage.data.db.ModEntity
import com.noxproject.noxgarage.ui.screens.care.*
import java.time.LocalDate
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.FuelKind
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.domain.weather.ConditionsEvaluator
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.components.BackgroundButton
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
import java.text.DateFormat
import java.util.Date

@Composable
fun CockpitScreen(
    vm: GarageViewModel, state: GarageState, id: Long, onBack: () -> Unit,
    onFill: (Long) -> Unit, onWeather: () -> Unit, onEdit: () -> Unit,
) {
    val vehicle = state.vehicle(id) ?: return
    val logs = state.logsFor(id)
    val units = LocalUnits.current
    var editingOdometer by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var logKind by rememberSaveable { mutableStateOf(0) }
    var quick by remember { mutableStateOf(false) }
    var flat by rememberSaveable { mutableStateOf(false) }
    var addingNote by remember { mutableStateOf(false) }
    var renewing by remember { mutableStateOf<CareKind?>(null) }
    var addingService by remember { mutableStateOf(false) }
    var editingMod by remember { mutableStateOf<ModEntity?>(null) }
    val today = LocalDate.now().toEpochDay()
    val dues = state.dues(vehicle, today)
    fun newMod() = ModEntity(vehicleId = id, name = "", day = today, odometer = vehicle.odometer, price = 0.0, warrantyDay = null)
    val pickPhoto = rememberPhotoPicker(vm) { vm.saveVehicle(vehicle.copy(mediaPath = it, photoCredit = null)) }

    NoxTheme(Color(vehicle.accentColor)) {
        val accent = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize()) {
            Screen(vehicle.name, onBack) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                        Text(tr("  Edit", "  बदलें"))
                    }
                    OutlinedButton(onClick = pickPhoto) {
                        Text(if (vehicle.mediaPath == null) tr("Add photo", "फ़ोटो लगाएँ") else tr("Change photo", "फ़ोटो बदलें"))
                    }
                }
                val twoWheeler = vehicle.vehicleType == VehicleType.TWO_WHEELER
                Text(
                    listOf(vehicle.model, vehicle.powertrain.label,
                        if (vehicle.capacity > 0) vehicle.powertrain.fuels.first().unit.let { "${units.quantity(vehicle.capacity, it).fmt()} ${units.volume(it)}" } else "")
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    color = Muted,
                )
                val model = vehicle.modelPath
                if (model != null && !flat) ModelViewer(model, Modifier.fillMaxWidth().height(260.dp))
                else Box(
                    Modifier.fillMaxWidth().height(200.dp)
                        .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent))),
                    Alignment.Center,
                ) {
                    if (vehicle.mediaPath != null) {
                        FadedPhoto(vehicle.mediaPath, vehicle.name, Modifier.fillMaxSize())
                    } else {
                        Silhouette(Color(vehicle.accentColor), twoWheeler)
                    }
                }
                if (model == null || flat) vehicle.mediaPath?.let { photo ->
                    BackgroundButton(vm, photo) { vm.saveVehicle(vehicle.copy(mediaPath = it, photoCredit = null)) }
                }
                if (model != null) TextButton(onClick = { flat = !flat }) {
                    Text(if (flat) tr("Show 3D model", "3D मॉडल देखें") else tr("Show photo", "फ़ोटो देखें"))
                }
                vehicle.photoCredit?.let { Text(tr("Photo: $it", "फ़ोटो: ${it}"), color = Muted, fontSize = 11.sp) }
                Text(
                    if (vehicle.odometer > 0) units.distanceText(vehicle.odometer) else tr("Add odometer (km meter) reading", "ओडोमीटर (km मीटर) की रीडिंग लिखें"),
                    fontSize = if (vehicle.odometer > 0) 36.sp else 20.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (vehicle.odometer > 0) Color.White else accent,
                    modifier = Modifier.fillMaxWidth().clickable { editingOdometer = true }.padding(vertical = 4.dp),
                )
                if (vehicle.capacity <= 0) {
                    TextButton(onClick = onEdit) { Text(tr("Add tank size to see how far it can go", "कितना चलेगी, यह देखने के लिए टंकी का साइज़ लिखें")) }
                }

                CareReadouts(dues)
                Tabs(listOf(tr("Summary", "सार"), tr("History", "रिकॉर्ड"), tr("Notes", "नोट"), tr("Details", "जानकारी")), tab) { tab = it }
                when (tab) {
                    0 -> {
                        val reading = state.reading
                        HudCard(border = accent, onClick = onWeather) {
                            Text(
                                when {
                                    reading != null -> "${reading.temperature?.fmt(0) ?: "—"}° · " +
                                        ConditionsEvaluator.evaluate(reading).headline(twoWheeler)
                                    state.settings.weatherCity == null -> tr("Set your city for weather", "मौसम के लिए अपना शहर चुनें")
                                    else -> tr("Weather · no recent reading", "मौसम · अभी जानकारी नहीं")
                                }
                            )
                        }
                        if (vehicle.powertrain == Powertrain.PETROL_CNG) {
                            val cost = MileageEngine.combinedCostPerKm(logs.map { it.toFill() })
                            HudCard(border = accent) {
                                Readout(tr("Combined fuel cost", "दोनों ईंधन का कुल खर्च"), cost?.let { "${units.money(units.perDistance(it), 2)}/${units.distance}" } ?: "—",
                                    hint = tr("Per-fuel mileage is hidden: the odometer can't be split between fuels", "पेट्रोल और CNG का माइलेज अलग-अलग नहीं निकल सकता, क्योंकि km मीटर एक ही है"))
                            }
                        } else {
                            val fuel = vehicle.powertrain.fuels.first()
                            val unit = units.economyUnit(fuel.unit)
                            fun shown(value: Double) = units.economy(value, fuel.unit)
                            val stats = MileageEngine.compute(logs.map { it.toFill() })
                            HudCard(border = accent) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Readout(tr("Full-to-full", "फुल से फुल"), stats.fullToFull?.let(::shown)?.fmt() ?: "—", Modifier.weight(1f), unit)
                                    Readout(tr("Recent average", "हाल का औसत"), stats.rolling?.let(::shown)?.fmt() ?: "—", Modifier.weight(1f),
                                        if (stats.rolling != null) tr("over ${units.distanceText(stats.rollingDistance)}", "पिछले ${units.distanceText(stats.rollingDistance)}") else unit)
                                    Readout(tr("Dashboard (MID) says", "मीटर स्क्रीन (MID) वाला"), stats.midLatest?.let(::shown)?.fmt() ?: "—", Modifier.weight(1f),
                                        stats.midOffset?.let {
                                            "${if (it >= 0) "+" else ""}${shown(it).fmt()} ${if (it >= 0) tr("higher", "ज़्यादा") else tr("lower", "कम")}"
                                        } ?: unit)
                                }
                            }
                            HudCard {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Readout(tr("Fuel cost", "तेल का खर्च"), stats.costPerKm?.let { units.money(units.perDistance(it), 2) } ?: "—", Modifier.weight(1f), tr("per ${units.distance}", "हर ${units.distance}"))
                                    Readout(tr("Can go about", "अंदाज़न कितना चलेगी"), stats.rangeAverage?.takeIf { vehicle.capacity > 0 }?.let { units.distanceText((it * vehicle.capacity).toInt()) } ?: "—",
                                        Modifier.weight(1f), when {
                                            vehicle.capacity <= 0 -> tr("add tank size", "टंकी का साइज़ लिखें")
                                            fuel == FuelKind.ELECTRIC -> tr("full charge", "फुल चार्ज पर")
                                            else -> tr("full tank", "फुल टंकी पर")
                                        })
                                }
                            }
                        }

                        AllInCost(state, vehicle)
                        ComplianceCards(vm, state, vehicle, today, onRenew = { renewing = it })
                        PartsSection(vm, state, vehicle, today)
                    }
                    1 -> {
                        Tabs(listOf(tr("Fuel", "तेल"), tr("Service", "सर्विस"), tr("Changes", "बदलाव")), logKind) { logKind = it }
                        when (logKind) {
                            0 -> {
                            if (logs.isEmpty()) Text(tr("Nothing written yet. Use the button below to add the first.", "अभी कुछ नहीं लिखा। नीचे का बटन दबाकर पहली बार लिखें।"), color = Muted)
                            logs.forEach { log ->
                                HudCard(onClick = { onFill(log.id) }) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                        Text(units.distanceText(log.odometer), fontWeight = FontWeight.Bold)
                                        Text(units.money(log.amount), fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        "${DateFormat.getDateInstance(DateFormat.MEDIUM, Lang.locale).format(Date(log.date))} · ${units.quantity(log.quantity, log.fuel.unit).fmt(2)} ${units.volume(log.fuel.unit)}" +
                                            " · ${if (log.isFull) tr("Full tank", "फुल टंकी") else tr("Not full", "फुल नहीं")}" +
                                            if (log.missedPrevious) tr(" · one fill before was not written", " · इससे पहले की एक भराई नहीं लिखी") else "",
                                        color = Muted, fontSize = 13.sp,
                                    )
                                    if (log.note.isNotBlank()) Text(log.note, color = Muted, fontSize = 13.sp)
                                }
                            }
                            }
                            1 -> ServiceHistory(vm, state, id)
                            else -> ModList(vm, state, id, today, onEdit = { editingMod = it }, onAdd = { editingMod = newMod() })
                        }
                    }
                    2 -> Notebook(vm, state, id, onAdd = { addingNote = true })
                    else -> Glovebox(vm, state, vehicle)
                }
                Spacer(Modifier.height(132.dp))
            }
            Column(Modifier.align(Alignment.BottomCenter).background(Color.Black).padding(horizontal = 16.dp, vertical = 8.dp)) {
                BigButton(if (vehicle.powertrain == Powertrain.ELECTRIC) tr("Add charge", "चार्ज लिखें") else tr("Add fuel", "तेल लिखें")) { onFill(0) }
                TextButton(onClick = { quick = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Add something else", "कुछ और लिखें")) }
            }
        }

        if (quick) QuickLog(
            electric = vehicle.powertrain == Powertrain.ELECTRIC,
            onDismiss = { quick = false },
            onFuel = { quick = false; onFill(0) },
            onService = { quick = false; addingService = true },
            onOdometer = { quick = false; editingOdometer = true },
            onNote = { quick = false; addingNote = true },
            onMod = { quick = false; editingMod = newMod() },
        )
        renewing?.let { RenewDialog(vm, state, vehicle, it, today) { renewing = null } }
        if (addingService) RenewDialog(vm, state, vehicle, CareKind.SERVICE, today) { addingService = false }
        if (addingNote) NoteDialog(vm, state, id) { addingNote = false }
        editingMod?.let { ModDialog(vm, it) { editingMod = null } }

        if (editingOdometer) {
            var text by remember { mutableStateOf(if (vehicle.odometer > 0) units.distance(vehicle.odometer).toString() else "") }
            AlertDialog(
                onDismissRequest = { editingOdometer = false },
                title = { Text(tr("Update odometer (km meter)", "ओडोमीटर (km मीटर) बदलें")) },
                text = {
                    Field(text, { text = it.filter(Char::isDigit) }, units.distance, number = true,
                        supporting = text.toIntOrNull()?.let { MileageEngine.odometerWarning(it, units.distance(vehicle.odometer), units.distance) })
                },
                confirmButton = {
                    TextButton(onClick = {
                        units.km(text, vehicle.odometer)?.let { vm.setOdometer(id, it) }
                        editingOdometer = false
                    }) { Text(tr("Save", "सेव करें")) }
                },
                dismissButton = { TextButton(onClick = { editingOdometer = false }) { Text(tr("Cancel", "रहने दें")) } },
            )
        }
    }
}
