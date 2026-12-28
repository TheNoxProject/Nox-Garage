package com.noxproject.noxgarage.ui.screens.cockpit

import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.FadedPhoto
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.data.db.FuelKind
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.domain.fuel.MileageEngine.Field.AMOUNT
import com.noxproject.noxgarage.domain.fuel.MileageEngine.Field.QUANTITY
import com.noxproject.noxgarage.domain.fuel.MileageEngine.Field.RATE
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.Warn
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillScreen(vm: GarageViewModel, state: GarageState, vehicleId: Long, logId: Long, onBack: () -> Unit) {
    val vehicle = state.vehicle(vehicleId) ?: return
    val existing = state.logs.find { it.id == logId }
    val units = LocalUnits.current
    val first = existing?.fuel ?: vehicle.powertrain.fuels.first()
    // Kept as typed text in the chosen units; stored figures are km and litres.
    val shownQuantity = existing?.let { units.quantity(it.quantity, first.unit).fmt(2) }
    val shownRate = existing?.let { units.rate(it.rate, first.unit).fmt(2) }
    var receipt by rememberSaveable { mutableStateOf(existing?.receiptPath) }
    var viewing by remember { mutableStateOf(false) }
    val pickReceipt = rememberPhotoPicker(vm) { receipt = it }

    var fuel by rememberSaveable { mutableStateOf(existing?.fuel ?: vehicle.powertrain.fuels.first()) }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: System.currentTimeMillis()) }
    var odometer by rememberSaveable { mutableStateOf(existing?.let { units.distance(it.odometer).toString() } ?: "") }
    var quantity by rememberSaveable { mutableStateOf(shownQuantity ?: "") }
    var amount by rememberSaveable { mutableStateOf(existing?.amount?.fmt(2) ?: "") }
    var rate by rememberSaveable { mutableStateOf(shownRate ?: "") }
    var rateTyped by rememberSaveable { mutableStateOf(false) }
    var quantityTyped by rememberSaveable { mutableStateOf(existing != null) }
    var amountTyped by rememberSaveable { mutableStateOf(existing != null) }
    var lastEdited by rememberSaveable { mutableStateOf(AMOUNT) }
    var full by rememberSaveable { mutableStateOf(existing?.isFull ?: false) }
    var missed by rememberSaveable { mutableStateOf(existing?.missedPrevious ?: false) }
    var mid by rememberSaveable { mutableStateOf(existing?.midAvg?.let { units.economy(it, first.unit).fmt(1) } ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    // The city list is in rupees, so it is only used with that currency.
    val quote = fuel.feedKey?.takeIf { units.currency == "₹" }?.let { state.city?.prices?.get(it) }
    val quoted = quote?.let { units.rate(it.price, fuel.unit).fmt(2) }

    // Two figures the user typed always win; the third is derived from them.
    fun recalc(edited: MileageEngine.Field) {
        val q = quantity.toDoubleOrNull()
        val a = amount.toDoubleOrNull()
        val r = rate.toDoubleOrNull()
        fun deriveRate() { MileageEngine.solve(q, a, r, RATE)?.let { rate = it.fmt(2) } }
        fun deriveAmount() { MileageEngine.solve(q, a, r, AMOUNT)?.let { amount = it.fmt(2) } }
        fun deriveQuantity() { MileageEngine.solve(q, a, r, QUANTITY)?.let { quantity = it.fmt(2) } }
        when (edited) {
            AMOUNT -> if (!rateTyped && (quantityTyped || r == null)) deriveRate() else deriveQuantity()
            QUANTITY -> if (!rateTyped && (amountTyped || r == null)) deriveRate() else deriveAmount()
            RATE -> if (lastEdited == QUANTITY) deriveAmount() else deriveQuantity()
        }
    }

    // Auto-fill from the cached feed until the user types their own rate.
    LaunchedEffect(fuel, quote) {
        if (!rateTyped && !(quantityTyped && amountTyped)) {
            rate = quoted ?: ""
            if (rate.isNotEmpty()) recalc(RATE)
        }
    }

    val previous = state.logsFor(vehicleId).filter { it.id != logId && it.date <= date }
        .maxOfOrNull { it.odometer }?.let { units.distance(it) }
    val valid = odometer.toIntOrNull() != null && (quantity.toDoubleOrNull() ?: 0.0) > 0 &&
        (amount.toDoubleOrNull() ?: -1.0) >= 0

    NoxTheme(Color(vehicle.accentColor)) {
        val electric = fuel == FuelKind.ELECTRIC
        Screen(if (electric) "Charging" else "Fill-up", onBack) {
            if (vehicle.powertrain.fuels.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vehicle.powertrain.fuels.forEach {
                    FilterChip(fuel == it, { fuel = it; rateTyped = false }, { Text(it.label) })
                }
            }
            OutlinedButton(onClick = { pickingDate = true }) {
                Text(DateFormat.getDateInstance().format(Date(date)))
            }
            Field(odometer, { odometer = it.filter(Char::isDigit) }, "Odometer (${units.distance})", number = true,
                supporting = odometer.toIntOrNull()?.let { MileageEngine.odometerWarning(it, previous, units.distance) })
            Field(quantity, { quantity = it; quantityTyped = true; lastEdited = QUANTITY; recalc(QUANTITY) }, "Quantity (${units.volume(fuel.unit)})", number = true)
            Field(amount, { amount = it; amountTyped = true; lastEdited = AMOUNT; recalc(AMOUNT) }, "Amount (${units.currency})", number = true)
            val rateHint = when {
                quote != null && rate == quoted ->
                    "FuelRate, as of ${quote.asOf}" + if (quote.stale) " (old rate, check it)" else ""
                quote != null -> "Feed: ₹$quoted as of ${quote.asOf}"
                electric -> "Enter your electricity tariff"
                state.settings.fuelCity == null -> "Pick a fuel city in Settings to auto-fill"
                else -> "No cached rate. Enter it manually"
            }
            Field(rate, { rate = it; rateTyped = true; recalc(RATE) }, "Rate (${units.currency}/${units.volume(fuel.unit)})", number = true,
                supporting = rateHint)
            if (quote?.stale == true) Text("This feed rate has not been updated recently.", color = Warn)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!full, { full = false }, { Text(if (electric) "Partial charge" else "Partial fill") })
                FilterChip(full, { full = true }, { Text(if (electric) "Charged to 100%" else "Full tank") })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(missed, { missed = it })
                Text("I missed logging a fill before this one")
            }
            Field(mid, { mid = it }, "Dashboard average (${units.economyUnit(fuel.unit)}), optional", number = true)
            Field(note, { note = it }, "Note, optional")
            val slip = receipt
            if (slip != null) FadedPhoto(slip, "Receipt", Modifier.fillMaxWidth().height(160.dp).clickable { viewing = true })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = pickReceipt) { Text(if (slip == null) "Add receipt photo" else "Change receipt") }
                if (slip != null) TextButton(onClick = { receipt = null }) { Text("Remove") }
            }
            if (viewing && slip != null) Dialog(onDismissRequest = { viewing = false }) {
                AsyncImage(File(slip), "Receipt", Modifier.fillMaxWidth().clickable { viewing = false })
            }

            Button(
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    // Untouched figures keep their exact stored values.
                    val q = if (existing != null && quantity == shownQuantity && fuel == first) existing.quantity
                    else units.toMetric(quantity.toDouble(), fuel.unit)
                    val a = amount.toDouble()
                    vm.saveLog(
                        FuelLogEntity(
                            id = existing?.id ?: 0, vehicleId = vehicleId, date = date,
                            odometer = units.km(odometer, existing?.odometer)!!, fuel = fuel, quantity = q, amount = a,
                            rate = rate.toDoubleOrNull()?.let { it / units.rate(1.0, fuel.unit) } ?: (a / q), isFull = full,
                            missedPrevious = missed, midAvg = mid.toDoubleOrNull()?.let { it / units.economy(1.0, fuel.unit) }, receiptPath = receipt, note = note.trim(),
                        )
                    )
                    onBack()
                },
            ) { Text("Save") }
            if (existing != null) TextButton(onClick = { vm.deleteLog(existing.id); onBack() }) {
                Text("Delete entry", color = Muted)
            }
        }

        if (pickingDate) {
            val offset = TimeZone.getDefault().getOffset(date)
            val picker = rememberDatePickerState(initialSelectedDateMillis = date + offset)
            DatePickerDialog(
                onDismissRequest = { pickingDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        // The picker works in UTC midnight; store local noon.
                        picker.selectedDateMillis?.let { date = it + 12 * 3_600_000L - offset }
                        pickingDate = false
                    }) { Text("OK") }
                },
            ) { DatePicker(picker) }
        }
    }
}
