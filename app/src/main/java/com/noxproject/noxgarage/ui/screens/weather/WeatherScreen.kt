package com.noxproject.noxgarage.ui.screens.weather

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.i18n.Lang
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
        Screen(tr("Weather", "मौसम"), onBack) {
            val reading = state.reading
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(settings.weatherCity ?: tr("No city chosen", "कोई शहर नहीं चुना"), fontWeight = FontWeight.Bold)
                    if (reading != null) Text(
                        tr("Updated ", "अपडेट: ") + DateFormat.getTimeInstance(DateFormat.SHORT, Lang.locale).format(Date(settings.forecastAt)),
                        color = Muted, fontSize = 13.sp,
                    )
                }
                IconButton(
                    enabled = !settings.offlineOnly && settings.weatherCity != null,
                    onClick = {
                        status = tr("Refreshing…", "ताज़ा हो रहा है…")
                        vm.refreshWeather { status = if (it) "" else tr("Couldn't update.", "अपडेट नहीं हो सका।") }
                    },
                ) { Icon(Icons.Filled.Refresh, tr("Refresh weather", "मौसम ताज़ा करें")) }
                IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, tr("Change city", "शहर बदलें")) }
            }
            if (status.isNotEmpty()) Text(status, color = Muted)
            if (settings.offlineOnly) Text(tr("Offline Only Mode (no internet) is on. Weather is not updated.", "“सिर्फ़ ऑफ़लाइन” (बिना इंटरनेट) चालू है। मौसम अपडेट नहीं होगा।"), color = Muted)

            if (reading == null) {
                Text(
                    if (settings.weatherCity == null) tr("Tap the pencil to set your city.", "शहर चुनने के लिए पेंसिल दबाएँ।") else tr("No recent reading.", "अभी की जानकारी नहीं है।"),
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

                Line(if (twoWheeler) tr("Visor mist", "हेलमेट के शीशे पर धुंध") else tr("Windscreen mist", "आगे के शीशे पर धुंध"),
                    when (now.mist) { Mist.HIGH -> tr("High", "ज़्यादा"); Mist.LIGHT -> tr("Light", "हल्की"); Mist.NONE -> tr("Low", "कम") }, now.mist != Mist.NONE)
                val units = LocalUnits.current
                val visibility = reading.visibility?.let {
                    "${(it / if (units.miles) 1609.344 else 1000.0).fmt()} ${units.distance}"
                } ?: tr("no data", "जानकारी नहीं")
                Line(tr("How far you can see", "कितनी दूर तक दिखेगा"), (if (now.fog) tr("Fog · ", "कोहरा · ") else "") + visibility, now.fog)
                Line(tr("Rain, next 3 hours", "अगले 3 घंटे में बारिश"), reading.rainChance?.let { "$it%" } ?: tr("no data", "जानकारी नहीं"), now.rain)
                Line(tr("Humidity (moisture in air)", "नमी (हवा में पानी)"), reading.humidity?.let { "${it.fmt(0)}%" } ?: tr("no data", "जानकारी नहीं"), false)
                Line(tr("Dew point (when dew forms)", "ओस बिंदु (जिस गर्मी पर ओस जमती है)"), reading.dewPoint?.let { "${it.fmt(0)}°" } ?: tr("no data", "जानकारी नहीं"), false)

                if (reading.hours.isNotEmpty()) {
                    Text(tr("NEXT ${reading.hours.size} HOURS", "अगले ${reading.hours.size} घंटे"), color = Muted, fontSize = 12.sp)
                    val clock = SimpleDateFormat("h a", Lang.locale)
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(20.dp)) {
                        reading.hours.forEach { hour ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(clock.format(Date(hour.time * 1000)), color = Muted, fontSize = 12.sp)
                                Text(hour.temperature?.let { "${it.fmt(0)}°" } ?: "—", fontWeight = FontWeight.Bold)
                                Text(describeWeather(hour.weatherCode), fontSize = 12.sp, color = Soft)
                                Text(hour.rainChance?.let { tr("Rain $it%", "बारिश ${it}%") } ?: "", fontSize = 12.sp, color = accent)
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
        title = { Text(tr("Change city", "शहर बदलें")) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (!offline) {
                    Field(query, { query = it }, tr("City name", "शहर का नाम"))
                    TextButton(enabled = query.isNotBlank(), onClick = {
                        status = tr("Searching…", "ढूँढ रहे हैं…")
                        vm.searchPlaces(query.trim()) {
                            places = it.orEmpty()
                            status = when { it == null -> tr("Search failed.", "खोज नहीं हो सकी।"); it.isEmpty() -> tr("No match.", "कुछ नहीं मिला।"); else -> "" }
                        }
                    }) { Text(tr("Search", "ढूँढें")) }
                    places.forEach { place ->
                        HudCard(onClick = { vm.setPlace(place.name, place.latitude, place.longitude); onDone() }) {
                            Text("${place.name}, ${place.region}")
                        }
                    }
                    if (status.isNotEmpty()) Text(status, color = Muted)
                    TextButton(onClick = { coordinates = !coordinates }) { Text(tr("Enter map position (coordinates) instead", "इसकी जगह नक्शे के निर्देशांक (coordinates) डालें")) }
                }
                if (coordinates || offline) {
                    // Signed values need the text keyboard.
                    Field(latitude, { latitude = it }, tr("Latitude (north-south number)", "अक्षांश (latitude)"))
                    Field(longitude, { longitude = it }, tr("Longitude (east-west number)", "देशांतर (longitude)"))
                    TextButton(enabled = lat != null && lon != null, onClick = {
                        vm.setPlace(tr("My location", "मेरी जगह"), lat!!, lon!!); onDone()
                    }) { Text(tr("Use these", "यही रखें")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(tr("Close", "बंद करें")) } },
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
