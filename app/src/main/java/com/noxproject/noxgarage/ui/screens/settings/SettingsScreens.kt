package com.noxproject.noxgarage.ui.screens.settings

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
fun SettingsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    Screen("Settings", onBack) {
        listOf("garage" to "Manage garage", "prices" to "Fuel prices & offline mode", "weather" to "Weather", "units" to "Units & reminders", "alarms" to "Alarms", "lock" to "App lock", "backup" to "Backup & restore", "about" to "About & credits")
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
    Screen("Manage garage", onBack) {
        OutlinedButton(onClick = onAdd) { Text("Add new vehicle") }
        state.vehicles.forEach { v ->
            HudCard {
                Text(v.name + if (v.archived) " (archived)" else "", fontWeight = FontWeight.Bold)
                Row {
                    TextButton(onClick = { onEdit(v.id) }) { Text("Edit") }
                    TextButton(onClick = { vm.move(v, -1) }) { Text("Up") }
                    TextButton(onClick = { vm.move(v, 1) }) { Text("Down") }
                }
                Row {
                    TextButton(onClick = { vm.saveVehicle(v.copy(archived = !v.archived)) }) {
                        Text(if (v.archived) "Restore" else "Archive")
                    }
                    TextButton(onClick = { deleting = v }) { Text("Delete") }
                }
            }
        }
    }
    deleting?.let { v ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${v.name}?") },
            text = { Text("Its whole log is deleted too. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteVehicle(v); deleting = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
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
        status = "Downloading…"
        vm.refreshPrices { error -> status = error?.let { "Couldn't download. $it" } ?: "Up to date" }
    }
    // Opening this screen with nothing saved tries straight away, so a failure is visible.
    LaunchedEffect(Unit) { if (state.cities.isEmpty()) refresh() }

    Screen("Fuel prices", onBack) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(city?.let { "${it.name}, ${it.state}" } ?: "No city chosen", fontWeight = FontWeight.Bold)
            IconButton(onClick = { picking = true }) { Icon(Icons.Filled.Edit, "Change city") }
        }
        city?.prices?.forEach { (kind, price) ->
            HudCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(if (kind == "cng" || kind == "lpg") kind.uppercase() else kind.replaceFirstChar { it.uppercase() })
                    val unit = when (kind) { "cng" -> "/kg"; "lpg" -> "/cylinder"; else -> "/L" }
                    Text("₹${price.price.fmt(2)}$unit", fontWeight = FontWeight.Bold)
                }
                Text("As of ${price.asOf}" + if (price.stale) " · old rate, check it" else "",
                    color = if (price.stale) Warn else Muted, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Offline Only Mode")
            Switch(settings.offlineOnly, { vm.setOfflineOnly(it) })
        }
        Text(
            if (settings.priceFetchedAt == 0L) "No prices downloaded yet"
            else "Last download: " + DateFormat.getDateTimeInstance().format(Date(settings.priceFetchedAt)),
            color = Muted,
        )
        OutlinedButton(enabled = !settings.offlineOnly, onClick = { refresh() }) { Text("Refresh now") }
        if (status.isNotEmpty()) Text(status, color = Muted)
        Text("Data from fuelrate.in and OpenFuel", color = Muted, fontSize = 12.sp)
    }

    if (picking) AlertDialog(
        onDismissRequest = { picking = false },
        title = { Text("Fuel city") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Field(query, { query = it }, "City or district")
                if (state.cities.isEmpty()) Text("No city list yet. Close this and tap Refresh now.", color = Muted)
                val matches = state.cities.filter { it.name.contains(query, true) || it.state.contains(query, true) }
                    .sortedByDescending { it.name.startsWith(query, true) }
                if (matches.size > 40) Text("${matches.size} places. Type your district's name.", color = Muted)
                matches.take(40).forEach {
                    TextButton(onClick = { vm.setFuelCity(it.slug); query = ""; picking = false }) {
                        Text("${it.name}, ${it.state}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { picking = false }) { Text("Close") } },
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    Screen("About", onBack) {
        Text("Nox Garage ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold)
        Text("Offline-first. Your vehicle data stays on this phone.", color = Muted)
        HudCard(onClick = { uri.openUri(FuelRate.SITE) }) {
            Text("Fuel prices", fontWeight = FontWeight.Bold)
            Text("Data from fuelrate.in", color = Muted)
        }
        HudCard(onClick = { uri.openUri(OpenFuel.SITE) }) {
            Text("District fuel prices", fontWeight = FontWeight.Bold)
            Text("OpenFuel by SHN2004, MIT licence")
        }
        HudCard {
            Text("3D viewer", fontWeight = FontWeight.Bold)
            Text("model-viewer by Google, Apache 2.0 licence")
        }
        HudCard {
            Text("Typeface", fontWeight = FontWeight.Bold)
            Text("Saira, SIL Open Font License 1.1", color = Muted)
        }
        HudCard(onClick = { uri.openUri("https://open-meteo.com/") }) {
            Text("Weather", fontWeight = FontWeight.Bold)
            Text("Weather data by Open-Meteo.com, CC BY 4.0", color = Muted)
        }
        Row {
            Text("Developed by ", color = Muted, fontSize = 13.sp)
            Text("Priyam Rai", color = Color.White, fontSize = 13.sp)
        }
    }
}
