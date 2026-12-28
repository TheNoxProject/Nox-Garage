package com.noxproject.noxgarage.alarm

import com.noxproject.noxgarage.i18n.tr
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.ui.components.BigButton
import com.noxproject.noxgarage.ui.theme.NoxTheme

/** Full screen over the lock screen while a reminder rings. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        val code = intent.getIntExtra("code", TEST_CODE)
        val title = intent.getStringExtra("title") ?: "Nox Garage"
        val text = intent.getStringExtra("text") ?: tr("Reminder", "याद दिलाना")
        setContent {
            NoxTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        Text(title, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                        Text(text, fontSize = 20.sp)
                        BigButton(tr("Stop alarm", "अलार्म बंद करें")) { Alarms.stop(this@AlarmActivity, code); finish() }
                    }
                }
            }
        }
    }
}
