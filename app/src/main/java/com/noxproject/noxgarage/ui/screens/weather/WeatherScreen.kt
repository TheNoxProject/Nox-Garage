package com.noxproject.noxgarage.ui.screens.weather

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import java.util.Date

/** [vehicleId] 0 means opened from Home. */
@Composable
fun WeatherScreen(vm: GarageViewModel, state: GarageState, vehicleId: Long, onBack: () -> Unit) {
    val vehicle = state.vehicle(vehicleId)
    val settings = state.settings
    var query by rememberSaveable { mutableStateOf("") }
    var places by remember { mutableStateOf<List<Place>>(emptyList()) }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    NoxTheme(Color(vehicle?.accentColor ?: PaintPresets[0].second)) {
        val accent = MaterialTheme.colorScheme.primary
        Screen("Weather", onBack) {
            val reading = state.reading
            if (settings.weatherCity != null) {
                Text(
                    settings.weatherCity + if (reading != null)
                        " · updated " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(settings.forecastAt))
                    else "",
                    color = Muted,
                )
            }
            if (reading != null) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(reading.temperature?.let { "${it.fmt(0)}°" } ?: "—", fontSize = 88.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Humidity ${reading.humidity?.fmt(0) ?: "—"}%\nDew point ${reading.dewPoint?.fmt(0) ?: "—"}°",
                        Modifier.padding(bottom = 16.dp), color = Soft, fontSize = 14.sp,
                    )
                }
                val now = ConditionsEvaluator.evaluate(reading)
                Text(
                    now.headline(vehicle?.vehicleType == VehicleType.TWO_WHEELER).uppercase(),
                    color = accent, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold,
                )
                val glass = if (vehicle?.vehicleType == VehicleType.TWO_WHEELER) "Visor mist" else "Windscreen mist"
                Line(glass, when (now.mist) { Mist.HIGH -> "High"; Mist.LIGHT -> "Light"; Mist.NONE -> "Low" }, now.mist != Mist.NONE)
                val visibility = reading.visibility?.let { "${(it / 1000).fmt()} km" } ?: "no data"
                Line("Fog / visibility", (if (now.fog) "Fog · " else "") + visibility, now.fog)
                Line("Rain, next 3 hours", reading.rainChance?.let { "$it%" } ?: "no data", now.rain)
                Line("Extreme heat", if (now.heat) "Yes" else "None", now.heat)
            } else if (settings.weatherCity != null) {
                Text(if (settings.offlineOnly) "Offline, and no recent reading is saved." else "No recent reading yet.", color = Muted)
            }

            if (settings.offlineOnly) {
                Text("Offline Only Mode is on. Turn it off in Settings to fetch weather.", color = Muted)
            } else {
                if (settings.weatherCity != null) OutlinedButton(onClick = {
                    status = "Refreshing…"
                    vm.refreshWeather { status = if (it) "" else "Couldn't update." }
                }) { Text("Refresh") }

                Text(if (settings.weatherCity == null) "Set your city" else "Change city", fontWeight = FontWeight.Bold)
                Field(query, { query = it }, "City name")
                OutlinedButton(enabled = query.isNotBlank(), onClick = {
                    status = "Searching…"
                    vm.searchPlaces(query.trim()) {
                        places = it.orEmpty()
                        status = when { it == null -> "Search failed."; it.isEmpty() -> "No match."; else -> "" }
                    }
                }) { Text("Search") }
                places.forEach { place ->
                    HudCard(onClick = {
                        vm.setPlace(place.name, place.latitude, place.longitude)
                        places = emptyList(); query = ""
                    }) { Text("${place.name}, ${place.region}") }
                }
            }
            Text("Or enter coordinates", color = Muted)
            Field(latitude, { latitude = it }, "Latitude")
            Field(longitude, { longitude = it }, "Longitude")
            val lat = latitude.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
            val lon = longitude.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
            OutlinedButton(enabled = lat != null && lon != null, onClick = {
                vm.setPlace("My location", lat!!, lon!!); latitude = ""; longitude = ""
            }) { Text("Use these") }
            if (status.isNotEmpty()) Text(status, color = Muted)

            val uri = LocalUriHandler.current
            androidx.compose.material3.TextButton(onClick = { uri.openUri("https://open-meteo.com/") }) {
                Text("Weather data by Open-Meteo.com, CC BY 4.0", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Line(label: String, value: String, active: Boolean) {
    HorizontalDivider()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label)
        Text(value, fontWeight = FontWeight.Bold, color = if (active) MaterialTheme.colorScheme.primary else Soft)
    }
}
