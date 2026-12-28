package com.noxproject.noxgarage.ui.screens.care

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.domain.fuel.MileageEngine
import com.noxproject.noxgarage.ui.toFill
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import com.noxproject.noxgarage.ui.screens.settings.rememberNotificationGate
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.CareKind
import com.noxproject.noxgarage.data.db.ComplianceEntity
import com.noxproject.noxgarage.data.db.ModEntity
import com.noxproject.noxgarage.data.db.NoteEntity
import com.noxproject.noxgarage.data.db.PartEntity
import com.noxproject.noxgarage.data.db.PartKind
import com.noxproject.noxgarage.data.db.ServiceLogEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.domain.care.CareEngine
import com.noxproject.noxgarage.domain.care.Due
import com.noxproject.noxgarage.domain.care.Urgency
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Readout
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.Warn
import java.time.LocalDate
import java.time.format.DateTimeFormatter

val Urgency.color: Color
    get() = when (this) { Urgency.OK -> Color(0xFF46B57C); Urgency.SOON -> Warn; Urgency.OVERDUE -> Color(0xFFE0525C) }

fun dayText(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("d MMM yyyy", Lang.locale))

@Composable
fun Tabs(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label -> FilterChip(i == selected, { onPick(i) }, { Text(label) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(label: String, day: Long?, onPick: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text("$label: ${day?.let(::dayText) ?: tr("not set", "तय नहीं")}")
    }
    if (open) {
        val picker = rememberDatePickerState(day?.let { it * 86_400_000L })
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = { onPick(picker.selectedDateMillis?.let { it / 86_400_000L }); open = false }) { Text(tr("OK", "ठीक है")) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Cancel", "रहने दें")) } },
        ) { DatePicker(picker) }
    }
}

/** A scrolling form in a dialog. */
@Composable
fun FormDialog(
    title: String, onDismiss: () -> Unit, onSave: () -> Unit, canSave: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                content()
            }
        },
        confirmButton = { TextButton(enabled = canSave, onClick = { onSave(); onDismiss() }) { Text(tr("Save", "सेव करें")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "रहने दें")) } },
    )
}

@Composable
fun ConfirmDelete(what: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Delete $what?", "${what} मिटाएँ?")) },
        confirmButton = { TextButton(onClick = { onDelete(); onDismiss() }) { Text(tr("Delete", "मिटाएँ")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Keep", "रहने दें")) } },
    )
}

/** Opens the calendar app with an all-day event filled in; no calendar permission is needed. */
private fun addToCalendar(context: Context, title: String, day: Long) {
    val start = day * 86_400_000L
    val event = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, title)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 86_400_000L)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
    try {
        context.startActivity(event)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, tr("No calendar app found", "फ़ोन में कोई कैलेंडर ऐप नहीं मिला"), Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun CareReadouts(dues: List<Pair<CareKind, Due>>) {
    val units = LocalUnits.current
    val health = CareEngine.health(dues.map { it.second })
    val next = dues.minByOrNull { it.second.daysLeft ?: Long.MAX_VALUE }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Readout(tr("Condition", "गाड़ी की हालत"), health?.toString() ?: "—", Modifier.weight(1f), if (health == null) tr("add due dates", "तारीखें जोड़ें") else tr("out of 100", "100 में से"))
        Readout(tr("Next due", "अगली तारीख"), next?.first?.label ?: "—", Modifier.weight(2f), next?.second?.text(units))
    }
}

/** Fuel plus servicing and mods, over the distance covered since the first logged fill. */
@Composable
fun AllInCost(state: GarageState, vehicle: VehicleEntity) {
    val units = LocalUnits.current
    val logs = state.logsFor(vehicle.id)
    val fuel = MileageEngine.compute(logs.map { it.toFill() }).costPerKm ?: return
    val distance = logs.maxOf { it.odometer } - logs.minOf { it.odometer }
    if (distance <= 0) return
    val since = logs.minOf { it.date } / 86_400_000L
    val extras = state.care.services.filter { it.vehicleId == vehicle.id && it.day >= since }.sumOf { it.cost } +
        state.care.mods.filter { it.vehicleId == vehicle.id && it.day >= since }.sumOf { it.price }
    HudCard {
        Readout(tr("Total cost", "कुल खर्च"), units.money(units.perDistance(fuel + extras / distance), 2),
            hint = tr("per ${units.distance}: fuel, service and changes since your first fill", "हर ${units.distance}: पहली भराई से तेल, सर्विस और बदलाव"))
    }
}

@Composable
fun ComplianceCards(
    vm: GarageViewModel, state: GarageState, vehicle: VehicleEntity, today: Long, onRenew: (CareKind) -> Unit,
) {
    val units = LocalUnits.current
    var editing by remember { mutableStateOf<CareKind?>(null) }
    val gate = rememberNotificationGate()
    val context = LocalContext.current
    val items = state.care.compliance.filter { it.vehicleId == vehicle.id }.associateBy { it.kind }
    CareKind.entries.forEach { kind ->
        val item = items[kind]
        val due = item?.let { CareEngine.due(it.dueDay, it.dueKm, today, vehicle.odometer, state.settings.soonDays) }
        HudCard(border = due?.urgency?.color ?: Muted.copy(alpha = 0.3f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(kind.label, fontWeight = FontWeight.Bold)
                TextButton(onClick = { editing = kind }) { Text(if (item == null) tr("Set due date", "तारीख डालें") else tr("Change", "बदलें")) }
            }
            if (due != null) Text(due.text(units), color = due.urgency.color)
            item?.dueDay?.let { Text(tr("Due ", "आखिरी तारीख ") + dayText(it) + (item.dueKm?.let { km -> tr(" or ", " या ") + units.distanceText(km) } ?: ""), color = Muted, fontSize = 13.sp) }
            val day = item?.dueDay
            if (day != null) {
                val key = "${vehicle.id}:${kind.name}"
                val on = key in state.settings.alarms
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(tr("Alarm", "अलार्म"))
                    Switch(on, { wanted -> if (wanted) gate { vm.setAlarm(key, true) } else vm.setAlarm(key, false) })
                }
                if (on && day <= today) Text(tr("No alarm left to ring for this date.", "इस तारीख के लिए अब कोई अलार्म नहीं बजेगा।"), color = Muted, fontSize = 13.sp)
                TextButton(onClick = { addToCalendar(context, tr("${kind.label} due: ${vehicle.name}", "${kind.label} की तारीख: ${vehicle.name}"), day) }) { Text(tr("Add to calendar", "कैलेंडर में जोड़ें")) }
            }
            OutlinedButton(onClick = { onRenew(kind) }) { Text(kind.button) }
        }
    }
    editing?.let { kind ->
        val item = items[kind]
        var day by remember(kind) { mutableStateOf(item?.dueDay) }
        var km by remember(kind) { mutableStateOf(item?.dueKm?.let { units.distance(it).toString() } ?: "") }
        FormDialog(tr("${kind.label} date", "${kind.label}: तारीख"), { editing = null }, { vm.save(ComplianceEntity(vehicle.id, kind, day, units.km(km, item?.dueKm))) }) {
            DateButton(tr("Last date", "आखिरी तारीख"), day) { day = it }
            if (kind == CareKind.SERVICE) Field(km, { km = it.filter(Char::isDigit) }, tr("Or at km meter (odometer) reading (${units.distance})", "या km मीटर (ओडोमीटर) पर (${units.distance})"), number = true)
        }
    }
}

/** Logs today's service or renewal and sets the next due point; every figure can be changed. */
@Composable
fun RenewDialog(
    vm: GarageViewModel, state: GarageState, vehicle: VehicleEntity, kind: CareKind, today: Long, onDone: () -> Unit,
) {
    val units = LocalUnits.current
    val bike = vehicle.vehicleType == VehicleType.TWO_WHEELER
    val old = state.care.compliance.find { it.vehicleId == vehicle.id && it.kind == kind }
    val notes = state.care.notes.filter { it.vehicleId == vehicle.id }
    var odometer by remember { mutableStateOf(vehicle.odometer.takeIf { it > 0 }?.let { units.distance(it).toString() } ?: "") }
    var cost by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var nextDay by remember {
        mutableStateOf<Long?>(
            when (kind) {
                CareKind.SERVICE -> CareEngine.monthsFrom(today, if (bike) 6 else 12)
                CareKind.PUC -> CareEngine.monthsFrom(today, 12)
                CareKind.INSURANCE -> CareEngine.renewedInsurance(old?.dueDay, today)
            }
        )
    }
    var nextKm by remember {
        mutableStateOf(
            if (kind == CareKind.SERVICE && vehicle.odometer > 0) units.distance(vehicle.odometer + if (bike) 5000 else 10000).toString() else ""
        )
    }
    var picked by remember { mutableStateOf(notes.filter { it.done }.map { it.id }.toSet()) }

    FormDialog(kind.button, onDone, {
        val done = if (kind == CareKind.SERVICE) notes.filter { it.id in picked } else emptyList()
        vm.renew(
            ServiceLogEntity(
                vehicleId = vehicle.id, kind = kind, day = today, odometer = units.km(odometer, vehicle.odometer) ?: 0,
                cost = cost.toDoubleOrNull() ?: 0.0,
                note = (listOf(note.trim()) + done.map { it.text }).filter { it.isNotEmpty() }.joinToString("; "),
            ),
            ComplianceEntity(vehicle.id, kind, nextDay, units.km(nextKm)),
            done.map { it.id },
        )
    }) {
        Field(cost, { cost = it }, tr("Cost (${units.currency})", "खर्च (${units.currency})"), number = true)
        Field(odometer, { odometer = it.filter(Char::isDigit) }, tr("Km meter (odometer) (${units.distance})", "km मीटर (ओडोमीटर) (${units.distance})"), number = true)
        Field(note, { note = it }, tr("Note", "नोट"))
        DateButton(tr("Next due", "अगली तारीख"), nextDay) { nextDay = it }
        if (kind == CareKind.SERVICE) {
            Field(nextKm, { nextKm = it.filter(Char::isDigit) }, tr("Or at km meter (odometer) reading (${units.distance})", "या km मीटर (ओडोमीटर) पर (${units.distance})"), number = true)
            if (notes.isNotEmpty()) Text(tr("Jobs done from your notes", "आपके नोट में से जो काम हो गए"), color = Muted)
            notes.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(item.id in picked, { on -> picked = if (on) picked + item.id else picked - item.id })
                    Text(item.text)
                }
            }
        }
    }
}

@Composable
fun PartsSection(vm: GarageViewModel, state: GarageState, vehicle: VehicleEntity, today: Long) {
    val units = LocalUnits.current
    var editing by remember { mutableStateOf<PartKind?>(null) }
    val parts = state.care.parts.filter { it.vehicleId == vehicle.id }.associateBy { it.kind }
    PartKind.entries.forEach { kind ->
        val part = parts[kind]
        val left = part?.let { CareEngine.lifeLeft(it.installedDay, it.installedKm, it.lifeMonths, it.lifeKm, today, vehicle.odometer) }
        HudCard(onClick = { editing = kind }) {
            Text(kind.label, fontWeight = FontWeight.Bold)
            if (left == null) Text(tr("Tap to see how long they will last", "कितना चलेंगे, यह देखने के लिए दबाएँ"), color = Muted)
            else {
                LinearProgressIndicator(progress = { left }, modifier = Modifier.fillMaxWidth())
                Text(tr("About ${(left * 100).toInt()}% left (estimate)", "लगभग ${(left * 100).toInt()}% बाकी (अंदाज़ा)"), color = Muted, fontSize = 13.sp)
            }
        }
    }
    editing?.let { kind ->
        val part = parts[kind]
        val tyre = kind == PartKind.TYRE
        var day by remember(kind) { mutableStateOf<Long?>(part?.installedDay ?: today) }
        var at by remember(kind) { mutableStateOf(units.distance(part?.installedKm ?: vehicle.odometer).toString()) }
        var months by remember(kind) { mutableStateOf((part?.lifeMonths ?: if (tyre) 60 else 48).toString()) }
        var km by remember(kind) { mutableStateOf(units.distance(part?.lifeKm ?: if (tyre) 40000 else 0).toString()) }
        FormDialog(kind.label, { editing = null }, {
            vm.save(PartEntity(vehicle.id, kind, day ?: today, units.km(at, part?.installedKm) ?: 0, months.toIntOrNull() ?: 0, units.km(km, part?.lifeKm) ?: 0))
        }) {
            DateButton(tr("Fitted on", "लगाने की तारीख"), day) { day = it }
            Field(at, { at = it.filter(Char::isDigit) }, tr("Km meter (odometer) when fitted", "लगाते समय km मीटर (ओडोमीटर)"), number = true)
            Field(months, { months = it.filter(Char::isDigit) }, tr("How many months it should last", "कितने महीने चलेगा"), number = true)
            Field(km, { km = it.filter(Char::isDigit) }, tr("How many ${units.distance} it should last (0 to skip)", "कितने ${units.distance} चलेगा (ज़रूरत न हो तो 0)"), number = true)
        }
    }
}

@Composable
fun ServiceHistory(vm: GarageViewModel, state: GarageState, vehicleId: Long) {
    val units = LocalUnits.current
    var deleting by remember { mutableStateOf<ServiceLogEntity?>(null) }
    val entries = state.care.services.filter { it.vehicleId == vehicleId }
    if (entries.isEmpty()) Text(tr("No service or renewal written yet.", "अभी कोई सर्विस या नवीनीकरण नहीं लिखा।"), color = Muted)
    entries.forEach { entry ->
        HudCard(onClick = { deleting = entry }) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(entry.kind.label, fontWeight = FontWeight.Bold)
                Text(units.money(entry.cost), fontWeight = FontWeight.Bold)
            }
            Text(dayText(entry.day) + if (entry.odometer > 0) " · ${units.distanceText(entry.odometer)}" else "", color = Muted, fontSize = 13.sp)
            if (entry.note.isNotBlank()) Text(entry.note, color = Muted, fontSize = 13.sp)
        }
    }
    deleting?.let { ConfirmDelete(tr("this ${it.kind.label} entry", "${it.kind.label} की यह एंट्री"), { deleting = null }) { vm.deleteService(it.id) } }
}

@Composable
fun ModList(
    vm: GarageViewModel, state: GarageState, vehicleId: Long, today: Long,
    onEdit: (ModEntity) -> Unit, onAdd: () -> Unit,
) {
    val units = LocalUnits.current
    var deleting by remember { mutableStateOf<ModEntity?>(null) }
    val mods = state.care.mods.filter { it.vehicleId == vehicleId }
    OutlinedButton(onClick = onAdd) { Text(tr("Add a change or part", "बदलाव या पुर्ज़ा जोड़ें")) }
    mods.forEach { mod ->
        HudCard(onClick = { onEdit(mod) }) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(mod.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text(units.money(mod.price), fontWeight = FontWeight.Bold)
            }
            Text(dayText(mod.day) + if (mod.odometer > 0) " · ${units.distanceText(mod.odometer)}" else "", color = Muted, fontSize = 13.sp)
            mod.warrantyDay?.let {
                Text(if (it < today) tr("Warranty ended ${dayText(it)}", "वारंटी ${dayText(it)} को खत्म") else tr("Warranty till ${dayText(it)}", "वारंटी ${dayText(it)} तक"),
                    color = if (it < today) Muted else Urgency.OK.color, fontSize = 13.sp)
            }
            TextButton(onClick = { deleting = mod }) { Text(tr("Delete", "मिटाएँ")) }
        }
    }
    deleting?.let { ConfirmDelete(it.name, { deleting = null }) { vm.deleteMod(it.id) } }
}

@Composable
fun ModDialog(vm: GarageViewModel, mod: ModEntity, onDone: () -> Unit) {
    val units = LocalUnits.current
    var name by remember { mutableStateOf(mod.name) }
    var price by remember { mutableStateOf(if (mod.price > 0) mod.price.fmt(0) else "") }
    var odometer by remember { mutableStateOf(mod.odometer.takeIf { it > 0 }?.let { units.distance(it).toString() } ?: "") }
    var day by remember { mutableStateOf(mod.day) }
    var warranty by remember { mutableStateOf(mod.warrantyDay) }
    FormDialog(tr("Change or part", "बदलाव या पुर्ज़ा"), onDone, {
        vm.save(mod.copy(name = name.trim(), price = price.toDoubleOrNull() ?: 0.0,
            odometer = units.km(odometer, mod.odometer) ?: 0, day = day, warrantyDay = warranty))
    }, canSave = name.isNotBlank()) {
        Field(name, { name = it }, tr("Name", "नाम"))
        Field(price, { price = it }, tr("Price (${units.currency})", "कीमत (${units.currency})"), number = true)
        Field(odometer, { odometer = it.filter(Char::isDigit) }, tr("Km meter when fitted (${units.distance})", "लगाते समय km मीटर (${units.distance})"), number = true)
        DateButton(tr("Fitted on", "लगाने की तारीख"), day) { day = it ?: day }
        DateButton(tr("Warranty till", "वारंटी कब तक"), warranty) { warranty = it }
    }
}

@Composable
fun Notebook(vm: GarageViewModel, state: GarageState, vehicleId: Long, onAdd: () -> Unit) {
    val notes = state.care.notes.filter { it.vehicleId == vehicleId }
    Text(tr("Things to tell the mechanic", "मिस्त्री को बताने वाली बातें"), color = Muted)
    OutlinedButton(onClick = onAdd) { Text(tr("Add item", "बात जोड़ें")) }
    fun swap(a: Int, b: Int) {
        val list = notes.toMutableList()
        list.add(b, list.removeAt(a))
        list.forEachIndexed { i, n -> vm.save(n.copy(position = i)) }
    }
    notes.forEachIndexed { i, item ->
        HudCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(item.done, { vm.save(item.copy(done = it)) })
                Text("${i + 1}. ${item.text}", Modifier.weight(1f))
            }
            Row {
                TextButton(enabled = i > 0, onClick = { swap(i, i - 1) }) { Text(tr("Up", "ऊपर")) }
                TextButton(enabled = i < notes.lastIndex, onClick = { swap(i, i + 1) }) { Text(tr("Down", "नीचे")) }
                TextButton(onClick = { vm.deleteNote(item.id) }) { Text(tr("Remove", "हटाएँ")) }
            }
        }
    }
    if (notes.any { it.done }) Text(tr("Ticked items move into the record when you tap “Service done today”.", "“आज सर्विस हुई” दबाने पर टिक की हुई बातें रिकॉर्ड में चली जाएँगी।"), color = Muted, fontSize = 13.sp)
}

@Composable
fun NoteDialog(vm: GarageViewModel, state: GarageState, vehicleId: Long, onDone: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val position = state.care.notes.filter { it.vehicleId == vehicleId }.maxOfOrNull { it.position + 1 } ?: 0
    FormDialog(tr("Notebook item", "नोट"), onDone, {
        vm.save(NoteEntity(vehicleId = vehicleId, text = text.trim(), position = position))
    }, canSave = text.isNotBlank()) {
        Field(text, { text = it }, tr("e.g. Rattle at 60 km/h", "जैसे 60 की स्पीड पर आवाज़ आती है"))
    }
}

@Composable
fun QuickLog(
    electric: Boolean, onDismiss: () -> Unit, onFuel: () -> Unit, onService: () -> Unit,
    onOdometer: () -> Unit, onNote: () -> Unit, onMod: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Add", "जोड़ें")) },
        text = {
            Column {
                listOf(
                    (if (electric) tr("Charge", "चार्ज") else tr("Fuel", "तेल")) to onFuel, tr("Service", "सर्विस") to onService,
                    tr("Km meter (odometer)", "km मीटर (ओडोमीटर)") to onOdometer, tr("Note", "नोट") to onNote,
                    tr("Change or part", "बदलाव या पुर्ज़ा") to onMod,
                ).forEach { (label, action) -> TextButton(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(label) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close", "बंद करें")) } },
    )
}
