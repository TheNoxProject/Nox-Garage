package com.noxproject.noxgarage.ui.screens.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.noxproject.noxgarage.alarm.Alarms
import com.noxproject.noxgarage.alarm.Ring
import com.noxproject.noxgarage.alarm.TEST_CODE
import com.noxproject.noxgarage.security.Pin
import com.noxproject.noxgarage.ui.GarageState
import com.noxproject.noxgarage.ui.GarageViewModel
import com.noxproject.noxgarage.ui.components.Field
import com.noxproject.noxgarage.ui.components.HudCard
import com.noxproject.noxgarage.ui.components.Screen
import com.noxproject.noxgarage.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Runs [then] once the app may show notifications, asking first where Android requires it. */
@Composable
fun rememberNotificationGate(): (then: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var refused by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.invoke() else refused = true
        pending = null
    }
    if (refused) AlertDialog(
        onDismissRequest = { refused = false },
        title = { Text("Alarms need notifications") },
        text = { Text("Allow notifications for Nox Garage in Android settings, then switch the alarm on again.") },
        confirmButton = { TextButton(onClick = { refused = false; openNotificationSettings(context) }) { Text("Open settings") } },
        dismissButton = { TextButton(onClick = { refused = false }) { Text("Not now") } },
    )
    return { then ->
        val enabled = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        when {
            enabled -> then()
            Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED -> {
                pending = then
                request.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> refused = true
        }
    }
}

private fun openNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
}

@Composable
fun AlarmsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val gate = rememberNotificationGate()
    var status by remember { mutableStateOf("") }
    Screen("Alarms", onBack) {
        Text("Switch an alarm on under a due date on a vehicle's page. It rings at 9 am on the due date, and on the warning days chosen under Units & reminders.")
        Text("Distance limits can't ring an alarm, because the app only knows the odometer when you enter it.", color = Muted)
        OutlinedButton(onClick = {
            gate {
                Alarms.set(context, Ring(TEST_CODE, System.currentTimeMillis() + 10_000, "Test alarm", "Alarms are working"))
                status = "Rings in 10 seconds. Lock the phone to try it."
            }
        }) { Text("Test alarm") }
        if (status.isNotEmpty()) Text(status, color = Muted)
        OutlinedButton(onClick = { openNotificationSettings(context) }) { Text("Notification settings") }
        if (Build.VERSION.SDK_INT >= 34) {
            val allowed = context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            if (!allowed) OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                    )
                }
            }) { Text("Allow full-screen alarms") }
        }
        Text("Some phones stop apps to save battery. If the test works but a real alarm doesn't, set Nox Garage's battery use to unrestricted.", color = Muted)
    }
}

@Composable
fun LockSettingsScreen(vm: GarageViewModel, state: GarageState, onBack: () -> Unit) {
    val settings = state.settings
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen("App lock", onBack) {
        if (settings.pinHash == null) {
            Text("Off. Set a PIN of 4 to 8 digits to turn it on.")
            Text("There is no PIN recovery. If you forget it, you must reinstall and restore a backup.", color = Muted)
            Field(pin, { pin = it.filter(Char::isDigit).take(8) }, "New PIN", number = true)
            Field(again, { again = it.filter(Char::isDigit).take(8) }, "Repeat PIN", number = true)
            OutlinedButton(enabled = pin.length >= 4 && pin == again, onClick = {
                val chosen = pin
                scope.launch {
                    val salt = Pin.newSalt()
                    val hash = withContext(Dispatchers.Default) { Pin.hash(chosen, salt) }
                    vm.setLock(salt, hash)
                    pin = ""; again = ""
                }
            }) { Text("Turn on") }
        } else {
            Text("On. The app asks for the PIN when opened, and after a minute away.")
            if (Build.VERSION.SDK_INT >= 28) Row(
                Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically,
            ) {
                Text("Fingerprint or face")
                Switch(settings.biometric, { vm.setBiometric(it) })
            }
            OutlinedButton(onClick = { vm.setLock(null, null) }) { Text("Turn off") }
        }
    }
}

@Composable
fun BackupScreen(vm: GarageViewModel, onBack: () -> Unit, onReplaced: () -> Unit) {
    var status by rememberSaveable { mutableStateOf("") }
    var source by remember { mutableStateOf<Uri?>(null) }
    var wipeStep by rememberSaveable { mutableStateOf(0) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            status = "Saving…"
            vm.exportBackup(uri) { status = it?.let { e -> "Couldn't save. $e" } ?: "Backup saved." }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source = it }

    Screen("Backup & restore", onBack) {
        Text("A backup is one ZIP file with your vehicles, records and photos.")
        Text("It is not encrypted and includes your glovebox numbers, so keep it somewhere private.", color = Muted)
        HudCard(onClick = { save.launch("NoxGarage-${LocalDate.now()}.zip") }) { Text("Save a backup") }
        HudCard(onClick = { open.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Restore a backup") }
        HudCard(onClick = { wipeStep = 1 }) { Text("Wipe all data") }
        if (status.isNotEmpty()) Text(status, color = Muted)
    }

    source?.let { uri ->
        AlertDialog(
            onDismissRequest = { source = null },
            title = { Text("Replace everything?") },
            text = { Text("All current vehicles and records are replaced by the backup.") },
            confirmButton = {
                TextButton(onClick = {
                    source = null
                    status = "Restoring…"
                    vm.restoreBackup(uri) { error ->
                        status = error?.let { "Couldn't restore. $it" } ?: "Restored."
                        if (error == null) onReplaced()
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { source = null }) { Text("Cancel") } },
        )
    }
    if (wipeStep > 0) AlertDialog(
        onDismissRequest = { wipeStep = 0 },
        title = { Text(if (wipeStep == 1) "Wipe all data?" else "Are you sure?") },
        text = { Text(if (wipeStep == 1) "Every vehicle, record and photo is deleted." else "This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = {
                if (wipeStep == 1) wipeStep = 2 else { wipeStep = 0; vm.wipe { onReplaced() } }
            }) { Text(if (wipeStep == 1) "Continue" else "Wipe") }
        },
        dismissButton = { TextButton(onClick = { wipeStep = 0 }) { Text("Cancel") } },
    )
}
