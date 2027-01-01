package com.noxproject.noxgarage.ui.screens.spend

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.domain.spend.Spend
import com.noxproject.noxgarage.domain.spend.SpendType
import com.noxproject.noxgarage.i18n.Lang
import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.expenses
import com.noxproject.noxgarage.ui.theme.Muted
import com.noxproject.noxgarage.ui.theme.readable
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private const val ALL = "all"

private fun typeName(type: SpendType) = when (type) {
    SpendType.FUEL -> tr("Fuel", "तेल")
    SpendType.SERVICE -> tr("Service and papers", "सर्विस और कागज़")
    SpendType.CHANGE -> tr("Changes and parts", "बदलाव और पुर्ज़े")
}

/** What was spent, on which vehicle, on what and when. */
@Composable
fun SpendScreen(state: GarageState, onBack: () -> Unit) {
    val units = LocalUnits.current
    val current = YearMonth.now()
    var month by rememberSaveable { mutableStateOf(current.toString()) }
    var vehicleId by rememberSaveable { mutableLongStateOf(0L) }
    val all = state.expenses()
    val picked = if (month == ALL) null else YearMonth.parse(month)
    val ofMonth = Spend.filter(all, picked)
    val shown = Spend.filter(all, picked, vehicleId)
    val names = state.vehicles.associate { it.id to it.name }
    val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Lang.locale)
    val dayName = DateTimeFormatter.ofPattern("d MMMM yyyy", Lang.locale)

    Screen(tr("Spending", "खर्च"), onBack) {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Spend.months(all, current).forEach {
                FilterChip(month == it.toString(), { month = it.toString() }, { Text(monthName.format(it)) })
            }
            FilterChip(month == ALL, { month = ALL }, { Text(tr("All time", "शुरू से अब तक")) })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            FilterChip(vehicleId == 0L, { vehicleId = 0 }, { Text(tr("All vehicles", "सभी गाड़ियाँ")) })
            state.vehicles.forEach { FilterChip(vehicleId == it.id, { vehicleId = it.id }, { Text(it.name) }) }
        }

        Text(units.money(Spend.total(shown)), fontSize = 32.sp, fontWeight = FontWeight.Black)

        // Two vehicles to a row, so they can be compared side by side.
        state.vehicles.filter { vehicleId == 0L || it.id == vehicleId }.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                pair.forEach { vehicle ->
                    val mine = ofMonth.filter { it.vehicleId == vehicle.id }
                    HudCard(
                        Modifier.weight(1f).fillMaxHeight(),
                        border = Color(vehicle.accentColor).readable().copy(alpha = 0.6f),
                        onClick = { vehicleId = if (vehicleId == vehicle.id) 0 else vehicle.id },
                    ) {
                        Text(vehicle.name, fontWeight = FontWeight.Bold)
                        Text(units.money(Spend.total(mine)), fontSize = 20.sp, fontWeight = FontWeight.Black)
                        SpendType.entries.forEach {
                            Text(typeName(it), color = Muted, fontSize = 11.sp)
                            Text(units.money(Spend.total(mine, it)), fontSize = 14.sp)
                        }
                    }
                }
                if (pair.size == 1 && vehicleId == 0L && state.vehicles.size > 1) Spacer(Modifier.weight(1f))
            }
        }

        if (shown.isEmpty()) Text(
            tr("Nothing spent here. Pick another month above.", "यहाँ कोई खर्च नहीं। ऊपर दूसरा महीना चुनें।"), color = Muted,
        )
        shown.groupBy { it.day }.forEach { (day, entries) ->
            Text(dayName.format(day), color = Muted, fontSize = 13.sp)
            entries.forEach { entry ->
                HudCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(names[entry.vehicleId].orEmpty(), fontWeight = FontWeight.Bold)
                            Text(entry.what, color = Muted, fontSize = 13.sp)
                        }
                        Text(units.money(entry.amount), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
