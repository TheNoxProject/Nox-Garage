package com.noxproject.noxgarage.ui.screens.onboarding

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.ui.components.LanguagePicker
import com.noxproject.noxgarage.R
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Image
import com.noxproject.noxgarage.ui.components.FadedPhoto
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import com.noxproject.noxgarage.ui.components.PaintPicker
import com.noxproject.noxgarage.ui.components.rememberPhotoPicker
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.data.db.Powertrain
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.db.VehicleType
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.ModelPicker
import com.noxproject.noxgarage.ui.components.BackgroundButton
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.Silhouette
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.NoxTheme
import com.noxproject.noxgarage.ui.theme.PaintPresets
import com.noxproject.noxgarage.ui.theme.Soft

@Composable
fun WelcomeScreen(onLanguage: (Boolean) -> Unit, onStart: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
        // Scrolls only on very small screens or large text; the button never moves off the page.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Text("NOX GARAGE", color = Muted, fontSize = 14.sp, letterSpacing = 6.sp)
            LanguagePicker(onLanguage)
            Image(
                painterResource(R.drawable.ic_launcher_art), null, Modifier.fillMaxWidth().height(84.dp),
                contentScale = ContentScale.Crop,
            )
            Column {
                Text(tr("YOUR RIDE,", "आपकी गाड़ी की,"), fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
                Text(tr("ALWAYS LOOKED AFTER.", "हमेशा अच्छी देखभाल।"), color = accent, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column {
                Feature(tr("MILEAGE", "माइलेज"), tr("Fuel record and cost per km", "तेल का हिसाब और हर km का खर्च"))
                Feature(tr("FUEL PRICE", "तेल का भाव"), tr("Daily rates for your city or district", "आपके शहर या ज़िले का रोज़ का भाव"))
                Feature(tr("WEATHER", "मौसम"), tr("Rain, fog, mist and heat before you leave", "निकलने से पहले बारिश, कोहरा, धुंध और गर्मी"))
                Feature(tr("RENEWALS", "तारीखें"), tr("Service, PUC (pollution check) and insurance, with alarms", "सर्विस, PUC (प्रदूषण जाँच) और बीमा, अलार्म के साथ"))
                Feature(tr("DETAILS", "कागज़ात"), tr("Vehicle numbers, changes and notes for the mechanic", "गाड़ी के नंबर, बदलाव और मिस्त्री के लिए नोट"))
                Feature(tr("PRIVATE", "निजी"), tr("Records stay on this phone, with app lock", "रिकॉर्ड इसी फ़ोन में, ऐप लॉक के साथ"))
            }
        }
        BigButton(tr("Start", "शुरू करें"), onClick = onStart)
    }
}

@Composable
private fun Feature(title: String, text: String) {
    HorizontalDivider()
    Row(Modifier.padding(vertical = 7.dp), Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.width(96.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(text, Modifier.weight(1f), color = Soft, fontSize = 13.sp)
    }
}

/** Only the name is needed. Type and fuel are preselected; everything else can wait. */
@Composable
fun NameScreen(vm: GarageViewModel, onBack: (() -> Unit)?, onSaved: (Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var paint by rememberSaveable { mutableIntStateOf(PaintPresets[0].second) }
    var type by rememberSaveable { mutableStateOf(VehicleType.FOUR_WHEELER) }
    var power by rememberSaveable { mutableStateOf(Powertrain.PETROL) }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var model by rememberSaveable { mutableStateOf("") }
    var odometer by rememberSaveable { mutableStateOf("") }
    var capacity by rememberSaveable { mutableStateOf("") }
    var model3d by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val units = LocalUnits.current
    val pickPhoto = rememberPhotoPicker(vm) { photo = it }

    NoxTheme(Color(paint)) {
        Screen(null, onBack) {
            Text(tr("WHAT DO YOU\nDRIVE OR RIDE?", "आप कौन सी गाड़ी\nचलाते हैं?"), fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
            Field(name, { name = it }, tr("Car or bike name, e.g. Swift", "कार या बाइक का नाम, जैसे Swift"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VehicleType.entries.forEach { FilterChip(type == it, { type = it }, { Text(it.label) }) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                Powertrain.entries.forEach { FilterChip(power == it, { power = it }, { Text(it.label) }) }
            }
            val file = photo
            if (file != null) {
                FadedPhoto(file, tr("Your photo", "आपकी फ़ोटो"), Modifier.fillMaxWidth().height(200.dp))
            } else {
                Silhouette(Color(paint), type == VehicleType.TWO_WHEELER)
            }
            OutlinedButton(onClick = pickPhoto) { Text(if (file == null) tr("Add your own photo (optional)", "अपनी फ़ोटो लगाएँ (ज़रूरी नहीं)") else tr("Change photo", "फ़ोटो बदलें")) }
            photo?.let { BackgroundButton(vm, it) { path -> photo = path } }
            Text(tr("Paint colour", "गाड़ी का रंग"), color = Muted)
            PaintPicker(paint, photo) { paint = it }

            Text(tr("More about it (all optional)", "और जानकारी (ज़रूरी नहीं)"), fontWeight = FontWeight.Bold)
            Field(model, { model = it }, tr("Model / year", "मॉडल / साल"))
            Field(odometer, { odometer = it.filter(Char::isDigit) }, tr("Odometer (km meter) reading now (${units.distance})", "ओडोमीटर (km मीटर) की अभी की रीडिंग (${units.distance})"), number = true)
            val tankUnit = power.fuels.first().unit
            Field(capacity, { capacity = it }, when (power) {
                Powertrain.ELECTRIC -> tr("Battery size (kWh, electricity units)", "बैटरी कितनी बड़ी है (kWh, बिजली की यूनिट)")
                Powertrain.CNG -> tr("CNG (gas) tank (kg)", "CNG (गैस) टंकी (kg)")
                Powertrain.PETROL_CNG -> tr("Petrol tank (${units.volume("L")})", "पेट्रोल टंकी (${units.volume("L")})")
                else -> tr("Tank size (${units.volume("L")})", "टंकी कितनी बड़ी है (${units.volume("L")})")
            }, number = true)
            ModelPicker(vm, model3d) { model3d = it }

            BigButton(tr("Add my vehicle", "गाड़ी जोड़ें"), enabled = name.isNotBlank() && !saving) {
                saving = true
                vm.addVehicle(
                    VehicleEntity(
                        name = name.trim(), vehicleType = type, model = model.trim(), odometer = units.km(odometer) ?: 0,
                        powertrain = power, capacity = capacity.toDoubleOrNull()?.let { units.toMetric(it, tankUnit) } ?: 0.0,
                        accentColor = paint, mediaPath = photo, modelPath = model3d, sortOrder = Int.MAX_VALUE,
                    ),
                    onSaved,
                )
            }
        }
    }
}
