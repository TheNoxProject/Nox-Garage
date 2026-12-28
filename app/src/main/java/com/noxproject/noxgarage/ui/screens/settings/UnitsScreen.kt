package com.noxproject.noxgarage.ui.screens.settings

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
    Screen("Units & reminders", onBack) {
        Text("Distance", fontWeight = FontWeight.Bold)
        Chips(listOf(false to "Kilometres", true to "Miles"), units.miles) { vm.setUnits(units.copy(miles = it)) }
        Text("Fuel volume", fontWeight = FontWeight.Bold)
        Chips(listOf(false to "Litres", true to "US gallons"), units.gallons) { vm.setUnits(units.copy(gallons = it)) }
        Text("Currency", fontWeight = FontWeight.Bold)
        Chips(listOf("₹", "$", "€", "£").map { it to it }, units.currency) { vm.setUnits(units.copy(currency = it)) }
        Text("Changing the symbol does not convert amounts. City fuel prices are always in rupees.", color = Muted)
        Text("Warn me ahead of a due date", fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            listOf(60, 30, 15, 7, 3, 1).forEach { days ->
                FilterChip(days in lead, { vm.setLeadDays(if (days in lead) lead - days else lead + days) },
                    { Text(if (days == 1) "1 day" else "$days days") })
            }
        }
        Text("Alarms ring on these days and on the due date. A card turns amber from the earliest one.", color = Muted)
    }
}

@Composable
private fun <T> Chips(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> FilterChip(value == selected, { onPick(value) }, { Text(label) }) }
    }
}
