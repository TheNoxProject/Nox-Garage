package com.noxproject.noxgarage.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Readout
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.components.fmt
import com.noxproject.noxgarage.ui.theme.Muted
import java.io.File
import java.util.Calendar

@Composable
fun HomeScreen(state: GarageState, onOpen: (Long) -> Unit, onSettings: () -> Unit) {
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val activeIds = state.active.map { it.id }.toSet()
    val spend = state.logs.filter { it.vehicleId in activeIds && it.date >= monthStart }.sumOf { it.amount }

    Screen("Nox Garage", null) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Readout("This month's fuel", "₹${spend.fmt(0)}")
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") }
        }
        state.active.forEach { vehicle ->
            val accent = Color(vehicle.accentColor)
            HudCard(border = accent.copy(alpha = 0.55f), onClick = { onOpen(vehicle.id) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (vehicle.mediaPath != null) {
                        AsyncImage(
                            File(vehicle.mediaPath), null, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Column {
                        Text(vehicle.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(vehicle.model, color = Muted)
                        Text("${vehicle.odometer} km", color = accent, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        if (state.active.isEmpty()) Text("All vehicles are archived. Restore one in Settings.", color = Muted)
    }
}
