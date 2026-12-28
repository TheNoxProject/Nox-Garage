package com.noxproject.noxgarage.ui.screens.settings

import com.noxproject.noxgarage.i18n.tr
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
        title = { Text(tr("Alarms need notifications (phone alerts)", "अलार्म के लिए नोटिफ़िकेशन चाहिए")) },
        text = { Text(tr("Allow notifications for Nox Garage in Android settings, then switch the alarm on again.", "फ़ोन की सेटिंग में Nox Garage के नोटिफ़िकेशन चालू करें, फिर अलार्म दोबारा चालू करें।")) },
        confirmButton = { TextButton(onClick = { refused = false; openNotificationSettings(context) }) { Text(tr("Open settings", "सेटिंग खोलें")) } },
        dismissButton = { TextButton(onClick = { refused = false }) { Text(tr("Not now", "अभी नहीं")) } },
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
    Screen(tr("Alarms", "अलार्म"), onBack) {
        Text(tr("Switch an alarm on under a date on a vehicle's page. It rings at 9 am on that date, and on the earlier days chosen under Units and reminders.", "गाड़ी के पेज पर किसी तारीख के नीचे अलार्म चालू करें। वह आखिरी तारीख को और “नाप और याद दिलाना” में चुने दिनों पर सुबह 9 बजे बजेगा।"))
        Text(tr("A km limit can't ring an alarm, because the app knows the km meter (odometer) only when you write it.", "km की सीमा पर अलार्म नहीं बज सकता, क्योंकि ऐप को km मीटर (ओडोमीटर) तभी पता चलता है जब आप लिखते हैं।"), color = Muted)
        OutlinedButton(onClick = {
            gate {
                Alarms.set(context, Ring(TEST_CODE, System.currentTimeMillis() + 10_000, tr("Test alarm", "अलार्म जाँचें"), tr("Alarms are working", "अलार्म काम कर रहा है")))
                status = tr("Rings in 10 seconds. Lock the phone to try it.", "10 सेकंड में बजेगा। जाँचने के लिए फ़ोन लॉक करें।")
            }
        }) { Text(tr("Test alarm", "अलार्म जाँचें")) }
        if (status.isNotEmpty()) Text(status, color = Muted)
        OutlinedButton(onClick = { openNotificationSettings(context) }) { Text(tr("Notification settings", "नोटिफ़िकेशन सेटिंग")) }
        if (Build.VERSION.SDK_INT >= 34) {
            val allowed = context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            if (!allowed) OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                    )
                }
            }) { Text(tr("Allow full-screen alarms", "पूरी स्क्रीन वाले अलार्म की अनुमति दें")) }
        }
        Text(tr("Some phones stop apps to save battery. If the test works but a real alarm doesn't, set Nox Garage's battery use to unrestricted.", "कुछ फ़ोन बैटरी बचाने के लिए ऐप बंद कर देते हैं। अगर जाँच वाला अलार्म बजे पर असली न बजे, तो Nox Garage के लिए बैटरी की पाबंदी (restriction) हटा दें।"), color = Muted)
    }
}

@Composable
fun LockSettingsScreen(vm: GarageViewModel, state: GarageState, onBack: () -> Unit) {
    val settings = state.settings
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Screen(tr("App lock", "ऐप लॉक"), onBack) {
        if (settings.pinHash == null) {
            Text(tr("Off. Set a PIN (secret number) of 4 to 8 digits to turn it on.", "बंद है। चालू करने के लिए 4 से 8 अंकों का PIN (गुप्त नंबर) बनाएँ।"))
            Text(tr("A forgotten PIN can't be recovered. You must reinstall the app and restore a backup (spare copy).", "भूला हुआ PIN वापस नहीं मिलता। भूलने पर ऐप दोबारा इंस्टॉल करके बैकअप (डेटा की कॉपी) वापस लाना होगा।"), color = Muted)
            Field(pin, { pin = it.filter(Char::isDigit).take(8) }, tr("New PIN", "नया PIN"), number = true)
            Field(again, { again = it.filter(Char::isDigit).take(8) }, tr("Repeat PIN", "PIN दोबारा लिखें"), number = true)
            OutlinedButton(enabled = pin.length >= 4 && pin == again, onClick = {
                val chosen = pin
                scope.launch {
                    val salt = Pin.newSalt()
                    val hash = withContext(Dispatchers.Default) { Pin.hash(chosen, salt) }
                    vm.setLock(salt, hash)
                    pin = ""; again = ""
                }
            }) { Text(tr("Turn on", "चालू करें")) }
        } else {
            Text(tr("On. The app asks for the PIN when opened, and after a minute away.", "चालू है। ऐप खोलने पर और एक मिनट बाद लौटने पर PIN माँगेगा।"))
            if (Build.VERSION.SDK_INT >= 28) Row(
                Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically,
            ) {
                Text(tr("Fingerprint or face", "उंगली या चेहरा"))
                Switch(settings.biometric, { vm.setBiometric(it) })
            }
            OutlinedButton(onClick = { vm.setLock(null, null) }) { Text(tr("Turn off", "बंद करें")) }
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
            status = tr("Saving…", "सेव हो रहा है…")
            vm.exportBackup(uri) { status = it?.let { e -> tr("Couldn't save. $e", "सेव नहीं हो सका। ${e}") } ?: tr("Backup saved.", "बैकअप सेव हो गया।") }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source = it }

    Screen(tr("Backup and restore", "बैकअप और वापस लाना"), onBack) {
        Text(tr("A backup (spare copy) is one ZIP (bundled) file with your vehicles, records and photos.", "बैकअप (डेटा की कॉपी) एक ZIP (कई चीज़ों की एक बंडल) फ़ाइल है, जिसमें गाड़ियाँ, रिकॉर्ड और फ़ोटो होते हैं।"))
        Text(tr("It is not encrypted (locked) and includes your vehicle numbers, so keep it somewhere private.", "इस पर कोई ताला (encryption) नहीं है और इसमें गाड़ी के नंबर भी होते हैं, इसलिए इसे सुरक्षित जगह रखें।"), color = Muted)
        HudCard(onClick = { save.launch("NoxGarage-${LocalDate.now()}.zip") }) { Text(tr("Save a backup", "बैकअप सेव करें")) }
        HudCard(onClick = { open.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text(tr("Restore a backup", "बैकअप वापस लाएँ")) }
        HudCard(onClick = { wipeStep = 1 }) { Text(tr("Wipe all data", "सारा डेटा मिटाएँ")) }
        if (status.isNotEmpty()) Text(status, color = Muted)
    }

    source?.let { uri ->
        AlertDialog(
            onDismissRequest = { source = null },
            title = { Text(tr("Replace everything?", "सब कुछ बदल दें?")) },
            text = { Text(tr("All current vehicles and records are replaced by the backup.", "अभी की सारी गाड़ियाँ और रिकॉर्ड हटकर बैकअप वाले आ जाएँगे।")) },
            confirmButton = {
                TextButton(onClick = {
                    source = null
                    status = tr("Restoring…", "वापस ला रहे हैं…")
                    vm.restoreBackup(uri) { error ->
                        status = error?.let { tr("Couldn't restore. $it", "वापस नहीं ला सके। ${it}") } ?: tr("Restored.", "वापस आ गया।")
                        if (error == null) onReplaced()
                    }
                }) { Text(tr("Restore", "वापस लाएँ")) }
            },
            dismissButton = { TextButton(onClick = { source = null }) { Text(tr("Cancel", "रहने दें")) } },
        )
    }
    if (wipeStep > 0) AlertDialog(
        onDismissRequest = { wipeStep = 0 },
        title = { Text(if (wipeStep == 1) tr("Wipe all data?", "सारा डेटा मिटाएँ?") else tr("Are you sure?", "पक्का?")) },
        text = { Text(if (wipeStep == 1) tr("Every vehicle, record and photo is deleted.", "हर गाड़ी, रिकॉर्ड और फ़ोटो मिट जाएगी।") else tr("This cannot be undone.", "यह वापस नहीं होगा।")) },
        confirmButton = {
            TextButton(onClick = {
                if (wipeStep == 1) wipeStep = 2 else { wipeStep = 0; vm.wipe { onReplaced() } }
            }) { Text(if (wipeStep == 1) tr("Continue", "आगे बढ़ें") else tr("Wipe", "मिटाएँ")) }
        },
        dismissButton = { TextButton(onClick = { wipeStep = 0 }) { Text(tr("Cancel", "रहने दें")) } },
    )
}
