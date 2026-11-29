package com.pantrypulse.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pantrypulse.app.MainActivity
import com.pantrypulse.app.PantryPulseApp
import com.pantrypulse.app.R
import com.pantrypulse.app.data.repo.MedicineReminder
import com.pantrypulse.app.domain.ReminderTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Schedules the daily "time to take your medicine" alarms and shows their notifications. */
object MedicineReminders {
    const val CHANNEL_ID = "medicine_reminders"
    const val ACTION_ALARM = "com.pantrypulse.app.MEDICINE_ALARM"
    const val ACTION_SNOOZE = "com.pantrypulse.app.MEDICINE_SNOOZE"
    const val ACTION_TAKEN = "com.pantrypulse.app.MEDICINE_TAKEN"
    private const val ACTION_SNOOZE_DONE = "com.pantrypulse.app.MEDICINE_SNOOZE_DONE"
    private const val EXTRA_ID = "reminder_id"
    private const val EXTRA_NAME = "reminder_name"
    private const val EXTRA_MINUTE = "reminder_minute"
    private const val SNOOZE_MINUTES = 10L

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Medicine reminders", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Reminds you to take your medicines on time" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Android 12+ only lets apps fire exact alarms once the person allows it. Without it reminders can be a few minutes late. */
    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun rescheduleAll(context: Context, before: List<MedicineReminder>, after: List<MedicineReminder>) {
        createChannel(context)
        before.forEach { r -> r.minutes.forEach { cancel(context, r.id, it) } }
        after.forEach { r -> r.minutes.forEach { schedule(context, r.id, r.name, it) } }
    }

    private fun intentFor(context: Context, id: String, name: String, minute: Int, action: String = ACTION_ALARM) =
        Intent(context, MedicineReminderReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("pantrypulse://reminder/$id/$minute") // makes every alarm's PendingIntent unique
            putExtra(EXTRA_ID, id); putExtra(EXTRA_NAME, name); putExtra(EXTRA_MINUTE, minute)
        }

    private fun pending(context: Context, intent: Intent, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT) =
        PendingIntent.getBroadcast(context, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)

    private fun cancel(context: Context, id: String, minute: Int) {
        val existing = PendingIntent.getBroadcast(
            context, 0, intentFor(context, id, "", minute), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) context.getSystemService(AlarmManager::class.java).cancel(existing)
    }

    private fun schedule(context: Context, id: String, name: String, minute: Int, from: ZonedDateTime = ZonedDateTime.now()) {
        val at = ReminderTime.next(from, minute).toInstant().toEpochMilli()
        arm(context, at, pending(context, intentFor(context, id, name, minute)))
    }

    private fun arm(context: Context, atMillis: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (canScheduleExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    internal fun onAlarm(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val name = intent.getStringExtra(EXTRA_NAME) ?: return
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1).takeIf { it >= 0 } ?: return
        when (intent.action) {
            ACTION_ALARM -> {
                show(context, id, name, minute)
                // Tomorrow's dose. Starting from two minutes ahead guarantees "next" lands on tomorrow even if the alarm fired a moment early.
                schedule(context, id, name, minute, ZonedDateTime.now().plusMinutes(2))
            }
            ACTION_SNOOZE -> {
                NotificationManagerCompat.from(context).cancel(notificationId(id, minute))
                val again = intentFor(context, id, name, minute, ACTION_SNOOZE_DONE)
                    .apply { data = Uri.parse("pantrypulse://reminder/$id/$minute/snooze") }
                arm(context, System.currentTimeMillis() + SNOOZE_MINUTES * 60_000, pending(context, again))
            }
            ACTION_SNOOZE_DONE -> show(context, id, name, minute)
            ACTION_TAKEN -> NotificationManagerCompat.from(context).cancel(notificationId(id, minute))
        }
    }

    private fun notificationId(id: String, minute: Int) = (id + minute).hashCode()

    private fun show(context: Context, id: String, name: String, minute: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val taken = pending(context, intentFor(context, id, name, minute, ACTION_TAKEN))
        val snooze = pending(context, intentFor(context, id, name, minute, ACTION_SNOOZE))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF1F7A57.toInt())
            .setContentTitle("Time to take $name")
            .setContentText("Scheduled for ${ReminderTime.label(minute)}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Taken", taken)
            .addAction(0, "Snooze 10 min", snooze)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId(id, minute), notification) }
    }
}

/** Fires when a reminder's alarm goes off (and for Snooze / Taken taps). */
class MedicineReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = MedicineReminders.onAlarm(context, intent)
}

/** Alarms are lost on reboot and app updates, so re-arm them. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val container = (context.applicationContext as PantryPulseApp).container
        CoroutineScope(Dispatchers.IO).launch {
            try { container.reminders.rescheduleAll() } finally { pendingResult.finish() }
        }
    }
}
