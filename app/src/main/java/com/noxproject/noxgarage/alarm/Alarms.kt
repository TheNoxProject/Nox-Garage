package com.noxproject.noxgarage.alarm

import com.noxproject.noxgarage.i18n.tr
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.noxproject.noxgarage.MainActivity
import com.noxproject.noxgarage.NoxApp
import com.noxproject.noxgarage.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId

private const val CHANNEL = "nox_alarms"
const val TEST_CODE = 1

object Alarms {
    private fun manager(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun intent(context: Context, code: Int) =
        Intent(context, AlarmReceiver::class.java).setAction("com.noxproject.noxgarage.RING").putExtra("code", code)

    private fun pending(context: Context, code: Int, intent: Intent) = PendingIntent.getBroadcast(
        context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun canBeExact(context: Context) = Build.VERSION.SDK_INT < 31 || manager(context).canScheduleExactAlarms()

    fun set(context: Context, ring: Ring) {
        val fire = pending(context, ring.code, intent(context, ring.code).putExtra("title", ring.title).putExtra("text", ring.text))
        if (canBeExact(context)) {
            val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            manager(context).setAlarmClock(AlarmManager.AlarmClockInfo(ring.at, show), fire)
        } else {
            manager(context).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ring.at, fire)
        }
    }

    /** Replaces everything scheduled before with [rings]. */
    fun replace(context: Context, rings: List<Ring>) {
        val store = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val old = store.getStringSet("codes", emptySet()).orEmpty().map { it.toInt() }
        val wanted = rings.map { it.code }.toSet()
        old.filterNot { it in wanted }.forEach { manager(context).cancel(pending(context, it, intent(context, it))) }
        rings.forEach { set(context, it) }
        store.edit().putStringSet("codes", wanted.map { it.toString() }.toSet()).apply()
    }

    /** Reads what has its alarm switched on and schedules it. */
    suspend fun sync(context: Context) {
        val app = context.applicationContext as NoxApp
        replace(app, app.repository.rings(System.currentTimeMillis(), ZoneId.systemDefault()))
    }

    fun ring(context: Context, code: Int, title: String, text: String) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("Reminder alarms", "याद दिलाने वाले अलार्म"), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(sound, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 600)
            }
        )
        val screen = Intent(context, AlarmActivity::class.java)
            .putExtra("code", code).putExtra("title", title).putExtra("text", text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val open = PendingIntent.getActivity(context, code, screen, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getBroadcast(
            context, code, Intent(context, StopReceiver::class.java).putExtra("code", code), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title).setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(Notification.Action.Builder(null, tr("Stop", "बंद करें"), stop).build())
            .setTimeoutAfter(5 * 60_000L)
            .build()
        // Keeps ringing until it is stopped or opened.
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        notifications.notify(code, notification)
    }

    fun stop(context: Context, code: Int) = context.getSystemService(NotificationManager::class.java).cancel(code)
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alarms.ring(
            context, intent.getIntExtra("code", TEST_CODE),
            intent.getStringExtra("title") ?: "Nox Garage", intent.getStringExtra("text") ?: tr("Reminder", "याद दिलाना"),
        )
    }
}

class StopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Alarms.stop(context, intent.getIntExtra("code", TEST_CODE))
}

/** Alarms are lost on restart and drift when the time zone changes. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Alarms.sync(context) } finally { result.finish() }
        }
    }
}
