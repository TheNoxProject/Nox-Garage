package com.noxproject.noxgarage.ui.screens.weather

import com.noxproject.noxgarage.ui.components.LocalUnits
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.data.network.Place
import com.noxproject.noxgarage.domain.weather.ConditionsEvaluator
import com.noxproject.noxgarage.domain.weather.Mist
import com.noxproject.noxgarage.domain.weather.describeWeather
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.PaintPresets
import com.noxproject.noxgarage.ui.theme.Soft
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** [vehicleId] 0 means opened from Home. */
@Composable
fun WeatherScreen(vm: GarageViewModel, state: GarageState, vehicleId: Long, onBack: () -> Unit) {
    val vehicle = state.vehicle(vehicleId)
    val settings = state.settings
    var editing by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    NoxTheme(Color(vehicle?.accentColor ?: PaintPresets[0].second)) {
        val accent = MaterialTheme.colorScheme.primary
        val twoWheeler = vehicle?.vehicleType == VehicleType.TWO_WHEELER
        Screen("Weather", onBack) {
            val reading = state.reading
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(settings.weatherCity ?: "No city chosen", fontWeight = FontWeight.Bold)
                    if (reading != null) Text(
                        "Updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(settings.forecastAt)),
                        color = Muted, fontSize = 13.sp,
                    )
                }
                IconButton(
                    enabled = !settings.offlineOnly && settings.weatherCity != null,
                    onClick = {
                        status = "Refreshing…"
                        vm.refreshWeather { status = if (it) "" else "Couldn't update." }
                    },
                ) { Icon(Icons.Filled.Refresh, "Refresh weather") }
                IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Change city") }
            }
            if (status.isNotEmpty()) Text(status, color = Muted)
            if (settings.offlineOnly) Text("Offline Only Mode is on. Weather is not updated.", color = Muted)

            if (reading == null) {
                Text(
                    if (settings.weatherCity == null) "Tap the pencil to set your city." else "No recent reading.",
                    color = Muted,
                )
            } else {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(reading.temperature?.let { "${it.fmt(0)}°" } ?: "—", fontSize = 80.sp, fontWeight = FontWeight.ExtraBold)
                    Text(describeWeather(reading.weatherCode), Modifier.padding(bottom = 16.dp), color = Soft, fontSize = 18.sp)
                }
                val now = ConditionsEvaluator.evaluate(reading)
                Text(
                    now.headline(twoWheeler).uppercase(),
                    color = accent, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold,
                )
                now.advice(twoWheeler).forEach { Text(it, color = Soft, fontSize = 14.sp) }

                Line(if (twoWheeler) "Visor mist" else "Windscreen mist",
                    when (now.mist) { Mist.HIGH -> "High"; Mist.LIGHT -> "Light"; Mist.NONE -> "Low" }, now.mist != Mist.NONE)
                val units = LocalUnits.current
                val visibility = reading.visibility?.let {
                    "${(it / if (units.miles) 1609.344 else 1000.0).fmt()} ${units.distance}"
                } ?: "no data"
                Line("Visibility", (if (now.fog) "Fog · " else "") + visibility, now.fog)
                Line("Rain, next 3 hours", reading.rainChance?.let { "$it%" } ?: "no data", now.rain)
                Line("Humidity", reading.humidity?.let { "${it.fmt(0)}%" } ?: "no data", false)
                Line("Dew point", reading.dewPoint?.let { "${it.fmt(0)}°" } ?: "no data", false)

                if (reading.hours.isNotEmpty()) {
                    Text("NEXT ${reading.hours.size} HOURS", color = Muted, fontSize = 12.sp)
                    val clock = SimpleDateFormat("h a", Locale.getDefault())
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(20.dp)) {
                        reading.hours.forEach { hour ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(clock.format(Date(hour.time * 1000)), color = Muted, fontSize = 12.sp)
                                Text(hour.temperature?.let { "${it.fmt(0)}°" } ?: "—", fontWeight = FontWeight.Bold)
                                Text(describeWeather(hour.weatherCode), fontSize = 12.sp, color = Soft)
                                Text(hour.rainChance?.let { "Rain $it%" } ?: "", fontSize = 12.sp, color = accent)
                            }
                        }
                    }
                }
            }

            val uri = LocalUriHandler.current
            TextButton(onClick = { uri.openUri("https://open-meteo.com/") }) {
                Text("Weather data by Open-Meteo.com, CC BY 4.0", color = Muted, fontSize = 12.sp)
            }
        }
        if (editing) CityDialog(vm, settings.offlineOnly) { editing = false }
    }
}

@Composable
private fun CityDialog(vm: GarageViewModel, offline: Boolean, onDone: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var places by remember { mutableStateOf<List<Place>>(emptyList()) }
    var coordinates by rememberSaveable { mutableStateOf(offline) }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val lat = latitude.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lon = longitude.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Change city") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (!offline) {
                    Field(query, { query = it }, "City name")
                    TextButton(enabled = query.isNotBlank(), onClick = {
                        status = "Searching…"
                        vm.searchPlaces(query.trim()) {
                            places = it.orEmpty()
                            status = when { it == null -> "Search failed."; it.isEmpty() -> "No match."; else -> "" }
                        }
                    }) { Text("Search") }
                    places.forEach { place ->
                        HudCard(onClick = { vm.setPlace(place.name, place.latitude, place.longitude); onDone() }) {
                            Text("${place.name}, ${place.region}")
                        }
                    }
                    if (status.isNotEmpty()) Text(status, color = Muted)
                    TextButton(onClick = { coordinates = !coordinates }) { Text("Enter coordinates instead") }
                }
                if (coordinates || offline) {
                    // Signed values need the text keyboard.
                    Field(latitude, { latitude = it }, "Latitude")
                    Field(longitude, { longitude = it }, "Longitude")
                    TextButton(enabled = lat != null && lon != null, onClick = {
                        vm.setPlace("My location", lat!!, lon!!); onDone()
                    }) { Text("Use these") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Close") } },
    )
}

@Composable
private fun Line(label: String, value: String, active: Boolean) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold, color = if (active) MaterialTheme.colorScheme.primary else Soft)
    }
}
