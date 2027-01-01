package com.noxproject.noxgarage.ui.screens.settings

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.ui.components.LanguagePicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Warn
import com.noxproject.noxgarage.data.network.OpenFuel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.BuildConfig
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.network.FuelRate
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.theme.Muted
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(onBack: () -> Unit, onLanguage: (Boolean) -> Unit, onOpen: (String) -> Unit) {
    Screen(tr("Settings", "सेटिंग"), onBack) {
        LanguagePicker(onLanguage)
        listOf(
            "garage" to tr("My vehicles", "मेरी गाड़ियाँ"),
            "prices" to tr("Fuel prices and offline mode (no internet)", "तेल का भाव और ऑफ़लाइन (बिना इंटरनेट)"),
            "weather" to tr("Weather", "मौसम"),
            "units" to tr("Units and reminders", "नाप (units) और याद दिलाना"),
            "alarms" to tr("Alarms", "अलार्म"),
            "lock" to tr("App lock", "ऐप लॉक"),
            "backup" to tr("Backup (spare copy) and restore", "बैकअप (डेटा की कॉपी) और वापस लाना"),
            "about" to tr("About the app", "ऐप के बारे में"),
        )
            .forEach { (route, label) ->
                HudCard(onClick = { onOpen(route) }) { Text(label, fontWeight = FontWeight.Bold) }
            }
    }
}

@Composable
fun GarageManageScreen(
    vm: GarageViewModel, state: GarageState, onBack: () -> Unit,
    onAdd: () -> Unit, onEdit: (Long) -> Unit, onEmpty: () -> Unit,
) {
    var deleting by remember { mutableStateOf<VehicleEntity?>(null) }
    LaunchedEffect(state.vehicles.isEmpty()) { if (state.vehicles.isEmpty()) onEmpty() }
    Screen(tr("My vehicles", "मेरी गाड़ियाँ"), onBack) {
        OutlinedButton(onClick = onAdd) { Text(tr("Add new vehicle", "नई गाड़ी जोड़ें")) }
        state.vehicles.forEach { v ->
            HudCard {
                Text(v.name + if (v.archived) tr(" (archived, hidden)", " (छिपाई हुई)") else "", fontWeight = FontWeight.Bold)
                Row {
                    TextButton(onClick = { onEdit(v.id) }) { Text(tr("Edit", "बदलें")) }
                    TextButton(onClick = { vm.move(v, -1) }) { Text(tr("Up", "ऊपर")) }
                    TextButton(onClick = { vm.move(v, 1) }) { Text(tr("Down", "नीचे")) }
                }
                Row {
                    TextButton(onClick = { vm.saveVehicle(v.copy(archived = !v.archived)) }) {
                        Text(if (v.archived) tr("Restore", "वापस लाएँ") else tr("Archive (hide)", "छिपाएँ"))
                    }
                    TextButton(onClick = { deleting = v }) { Text(tr("Delete", "मिटाएँ")) }
                }
            }
        }
    }
    deleting?.let { v ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("Delete ${v.name}?", "${v.name} को मिटाएँ?")) },
            text = { Text(tr("Its whole record is deleted too. This can't be undone.", "इसका पूरा रिकॉर्ड भी मिट जाएगा। यह वापस नहीं होगा।")) },
            confirmButton = {
                TextButton(onClick = { vm.deleteVehicle(v); deleting = null }) { Text(tr("Delete", "मिटाएँ")) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(tr("Cancel", "रहने दें")) } },
        )
    }
}

@Composable
fun PricesScreen(vm: GarageViewModel, state: GarageState, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    val settings = state.settings
    val city = state.city
    fun refresh() {
        status = tr("Downloading…", "डाउनलोड हो रहा है…")
        vm.refreshPrices { error -> status = error?.let { tr("Couldn't download. $it", "डाउनलोड नहीं हो सका। ${it}") } ?: tr("Up to date", "भाव ताज़ा है") }
    }
    // Opening this screen with nothing saved tries straight away, so a failure is visible.
    LaunchedEffect(Unit) { if (state.cities.isEmpty()) refresh() }

    Screen(tr("Fuel prices", "तेल का भाव"), onBack) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(city?.let { "${it.name}, ${it.state}" } ?: tr("No city chosen", "कोई शहर नहीं चुना"), fontWeight = FontWeight.Bold)
            IconButton(onClick = { picking = true }) { Icon(Icons.Filled.Edit, tr("Change city", "शहर बदलें")) }
        }
        city?.prices?.forEach { (kind, price) ->
            HudCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(when (kind) {
                        "petrol" -> tr("Petrol", "पेट्रोल")
                        "diesel" -> tr("Diesel", "डीज़ल")
                        "cng" -> tr("CNG (gas)", "CNG (गैस)")
                        "lpg" -> tr("LPG (cooking gas)", "LPG (रसोई गैस)")
                        else -> kind.replaceFirstChar { it.uppercase() }
                    })
                    val unit = when (kind) { "cng" -> "/kg"; "lpg" -> tr("/cylinder", "/सिलेंडर"); else -> "/L" }
                    Text("₹${price.price.fmt(2)}$unit", fontWeight = FontWeight.Bold)
                }
                Text(tr("As of ${price.asOf}", "तारीख ${price.asOf}") + if (price.stale) tr(" · old price, check it", " · पुराना भाव, जाँच लें") else "",
                    color = if (price.stale) Warn else Muted, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(tr("Offline Only Mode (no internet)", "सिर्फ़ ऑफ़लाइन (इंटरनेट बंद)"))
            Switch(settings.offlineOnly, { vm.setOfflineOnly(it) })
        }
        Text(
            if (settings.priceFetchedAt == 0L) tr("No prices downloaded yet", "अभी कोई भाव डाउनलोड नहीं हुआ")
            else tr("Last download: ", "आखिरी डाउनलोड: ") + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(settings.priceFetchedAt)),
            color = Muted,
        )
        OutlinedButton(enabled = !settings.offlineOnly, onClick = { refresh() }) { Text(tr("Refresh now", "अभी ताज़ा करें")) }
        if (status.isNotEmpty()) Text(status, color = Muted)
        Text(tr("Data from fuelrate.in and OpenFuel", "जानकारी fuelrate.in और OpenFuel से"), color = Muted, fontSize = 12.sp)
    }

    if (picking) AlertDialog(
        onDismissRequest = { picking = false },
        title = { Text(tr("City for fuel price", "तेल के भाव का शहर")) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Field(query, { query = it }, tr("City or district", "शहर या ज़िला"))
                if (state.cities.isEmpty()) Text(tr("No city list yet. Close this and tap Refresh now.", "अभी शहरों की सूची नहीं है। इसे बंद करके “अभी ताज़ा करें” दबाएँ।"), color = Muted)
                val matches = state.cities.filter { it.name.contains(query, true) || it.state.contains(query, true) }
                    .sortedByDescending { it.name.startsWith(query, true) }
                if (matches.size > 40) Text(tr("${matches.size} places. Type your district's name.", "${matches.size} जगहें। अपने ज़िले का नाम लिखें।"), color = Muted)
                matches.take(40).forEach {
                    TextButton(onClick = { vm.setFuelCity(it.slug); query = ""; picking = false }) {
                        Text("${it.name}, ${it.state}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { picking = false }) { Text(tr("Close", "बंद करें")) } },
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    Screen(tr("About", "ऐप के बारे में"), onBack) {
        Text("Nox Garage ${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
        Text(tr("Stable release · build ${BuildConfig.VERSION_CODE}", "स्टेबल (पक्का) वर्शन · build ${BuildConfig.VERSION_CODE}"), color = Muted, fontSize = 13.sp)
        Text(tr("Works without internet. Your vehicle data stays on this phone.", "बिना इंटरनेट भी चलता है। आपकी गाड़ी की जानकारी इसी फ़ोन में रहती है।"), color = Muted)
        HudCard(onClick = { uri.openUri(FuelRate.SITE) }) {
            Text(tr("Fuel prices", "तेल का भाव"), fontWeight = FontWeight.Bold)
            Text(tr("Data from fuelrate.in", "जानकारी fuelrate.in से"), color = Muted)
        }
        HudCard(onClick = { uri.openUri(OpenFuel.SITE) }) {
            Text(tr("District fuel prices", "ज़िले के तेल के भाव"), fontWeight = FontWeight.Bold)
            Text("OpenFuel by SHN2004, MIT licence")
        }
        HudCard {
            Text(tr("3D viewer", "3D दिखाने वाला टूल"), fontWeight = FontWeight.Bold)
            Text("model-viewer by Google, Apache 2.0 licence")
        }
        HudCard {
            Text(tr("Background removal", "फ़ोटो का background हटाना"), fontWeight = FontWeight.Bold)
            Text(
                tr(
                    "Google ML Kit. Your photo stays on this phone; Google's tool may send its own usage data.",
                    "Google ML Kit. आपकी फ़ोटो इसी फ़ोन में रहती है; Google का टूल अपने इस्तेमाल की जानकारी भेज सकता है।",
                ),
                color = Muted,
            )
        }
        HudCard {
            Text(tr("Typeface (letter design)", "अक्षरों का डिज़ाइन (font)"), fontWeight = FontWeight.Bold)
            Text("Saira, SIL Open Font License 1.1", color = Muted)
        }
        HudCard(onClick = { uri.openUri("https://open-meteo.com/") }) {
            Text(tr("Weather", "मौसम"), fontWeight = FontWeight.Bold)
            Text("Weather data by Open-Meteo.com, CC BY 4.0", color = Muted)
        }
        Row {
            Text(tr("Developed by ", "बनाने वाले: "), color = Muted, fontSize = 13.sp)
            Text("Priyam Rai", color = Color.White, fontSize = 13.sp)
        }
    }
}
