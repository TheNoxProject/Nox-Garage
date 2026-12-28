package com.noxproject.noxgarage.ui.screens.care

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.FileProvider
import com.noxproject.noxgarage.data.db.GloveboxEntity
import com.noxproject.noxgarage.data.db.VehicleEntity
import com.noxproject.noxgarage.data.pdf.PdfWriter
import com.noxproject.noxgarage.domain.pdf.Dossier
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.LocalUnits
import com.noxproject.noxgarage.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Makes the resale PDF and hands it to the share sheet. */
@Composable
fun DossierCard(state: GarageState, vehicle: VehicleEntity, box: GloveboxEntity) {
    val context = LocalContext.current
    val units = LocalUnits.current
    val scope = rememberCoroutineScope()
    var numbers by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    HudCard {
        Text("Resale summary (PDF)", fontWeight = FontWeight.Bold)
        Text("Details, service history and upgrades to show a buyer.", color = Muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(numbers, { numbers = it })
            Text("Include RC, chassis and engine numbers")
        }
        OutlinedButton(onClick = {
            status = "Preparing…"
            scope.launch {
                status = try {
                    val file = withContext(Dispatchers.IO) {
                        val lines = Dossier.build(
                            vehicle, state.logsFor(vehicle.id),
                            state.care.services.filter { it.vehicleId == vehicle.id },
                            state.care.mods.filter { it.vehicleId == vehicle.id },
                            state.care.compliance.filter { it.vehicleId == vehicle.id },
                            box.takeIf { numbers }, units, LocalDate.now().toEpochDay(),
                        )
                        PdfWriter.write(context, vehicle.name, lines, vehicle.mediaPath)
                    }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
                        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = ClipData.newRawUri(null, uri)
                    context.startActivity(Intent.createChooser(send, "Share summary"))
                    ""
                } catch (e: Exception) {
                    "Couldn't make the PDF. ${e.message.orEmpty()}"
                }
            }
        }) { Text("Create and share") }
        if (status.isNotEmpty()) Text(status, color = Muted)
    }
}
