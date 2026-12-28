package com.noxproject.noxgarage.ui.screens.settings

import com.noxproject.noxgarage.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.theme.Muted

@Composable
fun UnitsScreen(vm: GarageViewModel, state: GarageState, onBack: () -> Unit) {
    val units = state.settings.units
    val lead = state.settings.leadDays
    Screen(tr("Units and reminders", "नाप (units) और याद दिलाना"), onBack) {
        Text(tr("Distance", "दूरी"), fontWeight = FontWeight.Bold)
        Chips(listOf(false to tr("Kilometres", "किलोमीटर"), true to tr("Miles", "मील")), units.miles) { vm.setUnits(units.copy(miles = it)) }
        Text(tr("Fuel measure", "तेल की नाप"), fontWeight = FontWeight.Bold)
        Chips(listOf(false to tr("Litres", "लीटर"), true to tr("US gallons", "US गैलन")), units.gallons) { vm.setUnits(units.copy(gallons = it)) }
        Text(tr("Currency (money sign)", "पैसे का निशान (currency)"), fontWeight = FontWeight.Bold)
        Chips(listOf("₹", "$", "€", "£").map { it to it }, units.currency) { vm.setUnits(units.copy(currency = it)) }
        Text(tr("Changing the symbol does not convert amounts. City fuel prices are always in rupees.", "निशान बदलने से रकम नहीं बदलती। शहर के तेल के भाव हमेशा रुपये में होते हैं।"), color = Muted)
        Text(tr("Remind me before a last date", "तारीख से पहले याद दिलाएँ"), fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            listOf(60, 30, 15, 7, 3, 1).forEach { days ->
                FilterChip(days in lead, { vm.setLeadDays(if (days in lead) lead - days else lead + days) },
                    { Text(if (days == 1) tr("1 day", "1 दिन") else tr("$days days", "${days} दिन")) })
            }
        }
        Text(tr("Alarms ring on these days and on the last date. A card turns yellow from the earliest one.", "अलार्म इन दिनों पर और आखिरी तारीख को बजेगा। सबसे पहले वाले दिन से कार्ड पीला हो जाता है।"), color = Muted)
    }
}

@Composable
private fun <T> Chips(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> FilterChip(value == selected, { onPick(value) }, { Text(label) }) }
    }
}
