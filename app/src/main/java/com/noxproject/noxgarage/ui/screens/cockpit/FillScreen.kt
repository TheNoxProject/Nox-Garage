package com.noxproject.noxgarage.ui.screens.cockpit

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.noxproject.noxgarage.data.db.FuelKind
import com.noxproject.noxgarage.data.db.FuelLogEntity
import com.noxproject.noxgarage.domain.fuel.SimpleFill
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.FadedPhoto
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.Soft
import com.noxproject.noxgarage.ui.theme.Warn
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone

/** Three large questions and one Save button; everything else waits under "More details". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillScreen(vm: GarageViewModel, state: GarageState, vehicleId: Long, logId: Long, onBack: () -> Unit) {
    val vehicle = state.vehicle(vehicleId) ?: return
    val existing = state.logs.find { it.id == logId }
    val units = LocalUnits.current
    val context = LocalContext.current
    val first = existing?.fuel ?: vehicle.powertrain.fuels.first()
    // Text is in the chosen units; stored figures are km and litres.
    val shownAmount = existing?.amount?.fmt(2)?.removeSuffix(".00")
    val shownRate = existing?.let { units.rate(it.rate, first.unit).fmt(2) }

    var fuel by rememberSaveable { mutableStateOf(first) }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: System.currentTimeMillis()) }
    var amount by rememberSaveable { mutableStateOf(shownAmount ?: "") }
    var odometer by rememberSaveable { mutableStateOf(existing?.let { units.distance(it.odometer).toString() } ?: "") }
    var full by rememberSaveable { mutableStateOf(existing?.isFull) }
    var litres by rememberSaveable { mutableStateOf("") }
    var typedRate by rememberSaveable { mutableStateOf<String?>(shownRate) }
    var missed by rememberSaveable { mutableStateOf(existing?.missedPrevious ?: false) }
    var mid by rememberSaveable { mutableStateOf(existing?.midAvg?.let { units.economy(it, first.unit).fmt(1) } ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var receipt by rememberSaveable { mutableStateOf(existing?.receiptPath) }
    var more by rememberSaveable { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    val pickReceipt = rememberPhotoPicker(vm) { receipt = it }

    val logs = state.logsFor(vehicleId)
    val previous = logs.filter { it.id != logId && it.date <= date }.maxOfOrNull { it.odometer }
    // Today's city price (rupees only), else the price paid last time.
    val quote = fuel.feedKey?.takeIf { units.currency == "₹" }?.let { state.city?.prices?.get(it) }
    val lastPaid = logs.filter { it.fuel == fuel }.maxByOrNull { it.date }?.rate
    val usual = (quote?.price ?: lastPaid)?.let { units.rate(it, fuel.unit).fmt(2) }
    val rate = typedRate ?: usual ?: ""
    val fill = SimpleFill.solve(amount.toDoubleOrNull(), litres.toDoubleOrNull(), rate.toDoubleOrNull())
    val electric = fuel == FuelKind.ELECTRIC
    val volume = units.volume(fuel.unit)
    val word = when (volume) { "L" -> "litre"; "gal" -> "gallon"; "kWh" -> "unit"; else -> volume }

    fun store() {
        val result = fill ?: return
        val km = units.km(odometer, existing?.odometer) ?: return
        // An entry whose figures were not touched keeps its exact stored quantity.
        val untouched = existing != null && fuel == first && amount == shownAmount && rate == shownRate && litres.isEmpty()
        val quantity = if (untouched) existing!!.quantity else units.toMetric(result.quantity, fuel.unit)
        vm.saveLog(
            FuelLogEntity(
                id = existing?.id ?: 0, vehicleId = vehicleId, date = date, odometer = km, fuel = fuel,
                quantity = quantity, amount = result.amount, rate = result.amount / quantity,
                isFull = full == true, missedPrevious = missed,
                midAvg = mid.toDoubleOrNull()?.let { it / units.economy(1.0, fuel.unit) },
                note = note.trim(), receiptPath = receipt,
            )
        )
        Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
        onBack()
    }

    // The button always works, and says in plain words what is still needed.
    fun save() {
        val km = units.km(odometer, existing?.odometer)
        problem = when {
            amount.isBlank() && litres.isBlank() -> "Please enter how much you paid."
            fill == null -> "Please enter the price of one $word."
            km == null -> "Please enter the ${units.distance} reading from your meter."
            full == null -> if (electric) "Please tap Yes or No for a full charge." else "Please tap Yes or No for a full tank."
            else -> ""
        }
        if (problem.isNotEmpty()) return
        if (existing == null && SimpleFill.unusual(km!!, previous)) checking = true else store()
    }

    NoxTheme(Color(vehicle.accentColor)) {
        Screen(if (electric) "Add charge" else "Add fuel", onBack) {
            if (vehicle.powertrain.fuels.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                vehicle.powertrain.fuels.forEach {
                    Choice(it.label, fuel == it, Modifier.weight(1f)) { fuel = it; typedRate = null }
                }
            }

            Question("How much did you pay? (${units.currency})")
            BigNumber(amount, { amount = it; problem = "" }, decimal = true)
            // No known price: ask for it here rather than hiding it.
            if (usual == null) {
                Question("Price of one $word (${units.currency})")
                BigNumber(typedRate ?: "", { typedRate = it; problem = "" }, decimal = true)
            }
            if (fill != null) Text(
                "That is ${fill.quantity.fmt(2)} $volume at ${units.currency}${fill.rate.fmt(2)} each.",
                color = Soft, fontSize = 18.sp,
            )

            Question("What does your ${units.distance} meter show?")
            BigNumber(odometer, { odometer = it.filter(Char::isDigit); problem = "" }, decimal = false)
            if (previous != null) Text("Last time: ${units.distanceText(previous)}", color = Muted, fontSize = 16.sp)

            Question(if (electric) "Charged to 100%?" else "Did you fill the tank full?")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice("Yes", full == true, Modifier.weight(1f)) { full = true; problem = "" }
                Choice("No", full == false, Modifier.weight(1f)) { full = false; problem = "" }
            }

            if (problem.isNotEmpty()) Text(problem, color = Warn, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().height(68.dp)) {
                Text("SAVE", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            }

            TextButton(onClick = { more = !more }) { Text(if (more) "Hide details" else "More details", fontSize = 18.sp) }
            if (more) {
                OutlinedButton(onClick = { pickingDate = true }) { Text("Date: " + DateFormat.getDateInstance().format(Date(date))) }
                if (usual != null) Field(rate, { typedRate = it }, "Price of one $word (${units.currency})", number = true,
                    supporting = when {
                        typedRate == null && quote != null -> "Today's city price, ${quote.asOf}" + if (quote.stale) " (old)" else ""
                        typedRate == null -> "What you paid last time"
                        else -> null
                    })
                Field(litres, { litres = it }, "Quantity on the bill ($volume)", number = true,
                    supporting = "Only if you want it exact")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(missed, { missed = it })
                    Text("I forgot to add the fill before this one")
                }
                Field(mid, { mid = it }, "Average shown on dashboard (${units.economyUnit(fuel.unit)})", number = true)
                Field(note, { note = it }, "Note")
                val slip = receipt
                if (slip != null) FadedPhoto(slip, "Receipt", Modifier.fillMaxWidth().height(160.dp).clickable { viewing = true })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = pickReceipt) { Text(if (slip == null) "Add receipt photo" else "Change receipt") }
                    if (slip != null) TextButton(onClick = { receipt = null }) { Text("Remove") }
                }
                if (viewing && slip != null) Dialog(onDismissRequest = { viewing = false }) {
                    AsyncImage(File(slip), "Receipt", Modifier.fillMaxWidth().clickable { viewing = false })
                }
                if (existing != null) TextButton(onClick = { vm.deleteLog(existing.id); onBack() }) {
                    Text("Delete entry", color = Muted)
                }
            }
        }

        if (checking) AlertDialog(
            onDismissRequest = { checking = false },
            title = { Text("Is ${odometer} ${units.distance} right?") },
            text = { Text("Last time it was ${previous?.let(units::distanceText)}.", fontSize = 18.sp) },
            confirmButton = { TextButton(onClick = { checking = false; store() }) { Text("Yes, save", fontSize = 18.sp) } },
            dismissButton = { TextButton(onClick = { checking = false }) { Text("No, change it", fontSize = 18.sp) } },
        )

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

@Composable
private fun Question(text: String) {
    Text(text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun BigNumber(value: String, onChange: (String) -> Unit, decimal: Boolean) {
    OutlinedTextField(
        value, { text -> onChange(text.filter { it.isDigit() || (decimal && it == '.') }) },
        Modifier.fillMaxWidth(), singleLine = true,
        textStyle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = modifier.height(60.dp)
    val content: @Composable () -> Unit = { Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    if (selected) Button(onClick, shape) { content() } else OutlinedButton(onClick, shape) { content() }
}
