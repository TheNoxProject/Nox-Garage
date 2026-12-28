package com.noxproject.noxgarage.security

import com.noxproject.noxgarage.i18n.tr
import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.theme.Muted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The system fingerprint or face sheet; tr("Use PIN (secret number)", "PIN (गुप्त नंबर) डालें") simply closes it. */
private fun askBiometric(context: Context, cancel: CancellationSignal, onOk: () -> Unit) {
    if (Build.VERSION.SDK_INT < 28) return
    val executor = context.mainExecutor
    BiometricPrompt.Builder(context)
        .setTitle(tr("Unlock Nox Garage", "Nox Garage खोलें"))
        .setNegativeButton(tr("Use PIN (secret number)", "PIN (गुप्त नंबर) डालें"), executor) { _, _ -> }
        .build()
        .authenticate(cancel, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onOk()
        })
}

@Composable
fun LockScreen(salt: String, hash: String, biometric: Boolean, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(0) }
    var waitUntil by remember { mutableStateOf(0L) }
    var checking by remember { mutableStateOf(false) }
    val cancel = remember { CancellationSignal() }

    DisposableEffect(Unit) {
        if (biometric) askBiometric(context, cancel, onUnlock)
        onDispose { cancel.cancel() }
    }

    fun check() {
        if (SystemClock.elapsedRealtime() < waitUntil) { message = tr("Too many tries. Wait 30 seconds.", "बहुत बार गलत हुआ। 30 सेकंड रुकें।"); return }
        checking = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { Pin.matches(pin, salt, hash) }
            checking = false
            if (ok) onUnlock() else {
                pin = ""
                message = tr("Wrong PIN", "गलत PIN")
                if (++wrong >= 5) { wrong = 0; waitUntil = SystemClock.elapsedRealtime() + 30_000 }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text("NOX GARAGE", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        OutlinedTextField(
            pin, { pin = it.filter(Char::isDigit).take(8) }, label = { Text(tr("PIN (secret number)", "PIN (गुप्त नंबर)")) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        )
        if (message.isNotEmpty()) Text(message, color = Muted)
        BigButton(tr("Unlock", "खोलें"), enabled = pin.length >= 4 && !checking) { check() }
        if (biometric && Build.VERSION.SDK_INT >= 28) {
            TextButton(onClick = { askBiometric(context, CancellationSignal(), onUnlock) }) { Text(tr("Use fingerprint or face", "उंगली या चेहरे से खोलें")) }
        }
    }
}
