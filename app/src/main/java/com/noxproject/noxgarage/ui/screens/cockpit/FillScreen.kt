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
import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.i18n.tr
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

/** Money, price, litres, km meter and full tank up front; the rare extras wait under "More details". */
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
    // Null until typed over: until then the litres are worked out from the money and the price.
    var typedLitres by rememberSaveable { mutableStateOf<String?>(null) }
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
    val fill = SimpleFill.solve(amount.toDoubleOrNull(), typedLitres?.toDoubleOrNull(), rate.toDoubleOrNull())
    // An entry whose figures were not touched keeps its exact stored quantity.
    val untouched = existing != null && fuel == first && amount == shownAmount && rate == shownRate && typedLitres == null
    val shownLitres = typedLitres
        ?: if (untouched) units.quantity(existing!!.quantity, fuel.unit).fmt(2) else fill?.quantity?.fmt(2) ?: ""
    // Litres from the bill decide the price, unless the price was typed too.
    val shownPrice = if (typedRate == null && !typedLitres.isNullOrBlank() && fill != null && amount.isNotBlank())
        fill.rate.fmt(2) else rate
    val electric = fuel == FuelKind.ELECTRIC
    val volume = units.volume(fuel.unit)
    val word = when (volume) {
        "L" -> tr("litre", "लीटर"); "gal" -> tr("gallon", "गैलन"); "kWh" -> tr("unit", "यूनिट"); else -> volume
    }

    fun store() {
        val result = fill ?: return
        val km = units.km(odometer, existing?.odometer) ?: return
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
        Toast.makeText(context, tr("Saved", "सेव हो गया"), Toast.LENGTH_SHORT).show()
        onBack()
    }

    // The button always works, and says in plain words what is still needed.
    fun save() {
        val km = units.km(odometer, existing?.odometer)
        problem = when {
            amount.isBlank() && typedLitres.isNullOrBlank() -> tr("Please enter how much you paid.", "कृपया लिखें कि कितने पैसे दिए।")
            fill == null -> tr("Please enter the price of one $word.", "कृपया एक ${word} का भाव लिखें।")
            km == null -> tr(
                "Please enter the ${units.distance} reading from your meter.",
                "कृपया मीटर की ${units.distance} रीडिंग लिखें।",
            )
            full == null -> if (electric) tr("Please tap Yes or No for a full charge.", "बैटरी फुल हुई? हाँ या नहीं दबाएँ।")
            else tr("Please tap Yes or No for a full tank.", "टंकी फुल हुई? हाँ या नहीं दबाएँ।")
            else -> ""
        }
        if (problem.isNotEmpty()) return
        if (existing == null && SimpleFill.unusual(km!!, previous)) checking = true else store()
    }

    NoxTheme(Color(vehicle.accentColor)) {
        Screen(if (electric) tr("Add charge", "चार्ज लिखें") else tr("Add fuel", "तेल लिखें"), onBack) {
            if (vehicle.powertrain.fuels.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                vehicle.powertrain.fuels.forEach {
                    Choice(it.label, fuel == it, Modifier.weight(1f)) { fuel = it; typedRate = null; typedLitres = null }
                }
            }

            Question(tr("How much did you pay? (${units.currency})", "कितने पैसे दिए? (${units.currency})"))
            NumberBox(amount, { amount = it; problem = "" }, decimal = true)

            Question(tr("Price of one $word (${units.currency})", "एक ${word} का भाव (${units.currency})"))
            NumberBox(shownPrice, { typedRate = it; problem = "" }, decimal = true)
            if (typedRate == null && typedLitres.isNullOrBlank() && usual != null) Hint(
                if (quote != null) tr("Today's city price, ${quote.asOf}", "शहर का भाव, ${quote.asOf}") +
                    if (quote.stale) tr(" (old)", " (पुराना)") else ""
                else tr("What you paid last time", "पिछली बार वाला भाव")
            )

            Question(
                if (electric) tr("How many units? (kWh)", "कितनी यूनिट (kWh) चार्ज हुई?")
                else tr("How much fuel? ($volume)", "कितना तेल भरा? ($volume)")
            )
            NumberBox(shownLitres, { typedLitres = it; problem = "" }, decimal = true)
            Hint(tr("Filled in for you. If the bill shows a different number, type that.", "यह अपने आप भरता है। बिल में अलग हो तो वही लिखें।"))

            Question(tr("What does your ${units.distance} meter show?", "${units.distance} मीटर (ओडोमीटर) में क्या लिखा है?"))
            NumberBox(odometer, { odometer = it.filter(Char::isDigit); problem = "" }, decimal = false)
            if (previous != null) Hint(tr("Last time: ${units.distanceText(previous)}", "पिछली बार: ${units.distanceText(previous)}"))

            Question(if (electric) tr("Charged to 100%?", "बैटरी 100% हुई?") else tr("Did you fill the tank full?", "टंकी पूरी भरवाई?"))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice(tr("Yes", "हाँ"), full == true, Modifier.weight(1f)) { full = true; problem = "" }
                Choice(tr("No", "नहीं"), full == false, Modifier.weight(1f)) { full = false; problem = "" }
            }

            if (problem.isNotEmpty()) Text(problem, color = Warn, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(tr("SAVE", "सेव करें"), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }

            TextButton(onClick = { more = !more }) {
                Text(if (more) tr("Hide details", "बाकी बातें छिपाएँ") else tr("More details", "और बातें लिखें"), fontSize = 15.sp)
            }
            if (more) {
                OutlinedButton(onClick = { pickingDate = true }) {
                    Text(tr("Date: ", "तारीख: ") + DateFormat.getDateInstance(DateFormat.MEDIUM, Lang.locale).format(Date(date)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(missed, { missed = it })
                    Text(tr("I forgot to add the fill before this one", "इससे पहले वाली भराई लिखना भूल गए"))
                }
                Field(mid, { mid = it }, tr(
                    "Average shown on dashboard (${units.economyUnit(fuel.unit)})",
                    "मीटर स्क्रीन पर दिखा माइलेज (${units.economyUnit(fuel.unit)})",
                ), number = true)
                Field(note, { note = it }, tr("Note", "नोट"))
                val slip = receipt
                val receiptName = tr("Receipt (bill)", "रसीद (बिल)")
                if (slip != null) FadedPhoto(slip, receiptName, Modifier.fillMaxWidth().height(160.dp).clickable { viewing = true })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = pickReceipt) {
                        Text(if (slip == null) tr("Add bill photo", "बिल की फ़ोटो लगाएँ") else tr("Change bill photo", "बिल की फ़ोटो बदलें"))
                    }
                    if (slip != null) TextButton(onClick = { receipt = null }) { Text(tr("Remove", "हटाएँ")) }
                }
                if (viewing && slip != null) Dialog(onDismissRequest = { viewing = false }) {
                    AsyncImage(File(slip), receiptName, Modifier.fillMaxWidth().clickable { viewing = false })
                }
                if (existing != null) TextButton(onClick = { vm.deleteLog(existing.id); onBack() }) {
                    Text(tr("Delete entry", "यह एंट्री मिटाएँ"), color = Muted)
                }
            }
        }

        if (checking) AlertDialog(
            onDismissRequest = { checking = false },
            title = { Text(tr("Is $odometer ${units.distance} right?", "क्या $odometer ${units.distance} सही है?")) },
            text = {
                val last = previous?.let(units::distanceText)
                Text(tr("Last time it was $last.", "पिछली बार $last था।"), fontSize = 15.sp)
            },
            confirmButton = { TextButton(onClick = { checking = false; store() }) { Text(tr("Yes, save", "हाँ, सेव करें")) } },
            dismissButton = { TextButton(onClick = { checking = false }) { Text(tr("No, change it", "नहीं, बदलना है")) } },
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
                    }) { Text(tr("OK", "ठीक है")) }
                },
            ) { DatePicker(picker) }
        }
    }
}

@Composable
private fun Question(text: String) {
    Text(text, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Hint(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
private fun NumberBox(value: String, onChange: (String) -> Unit, decimal: Boolean) {
    OutlinedTextField(
        value, { text -> onChange(text.filter { it.isDigit() || (decimal && it == '.') }) },
        Modifier.fillMaxWidth(), singleLine = true,
        textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = modifier.height(48.dp)
    val content: @Composable () -> Unit = { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    if (selected) Button(onClick, shape) { content() } else OutlinedButton(onClick, shape) { content() }
}
