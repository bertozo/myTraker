package com.mytraker.app.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mytraker.app.App
import com.mytraker.app.MainActivity
import com.mytraker.app.R
import com.mytraker.app.data.Habit
import com.mytraker.app.data.HabitType
import com.mytraker.app.domain.HabitData
import com.mytraker.app.domain.formatElapsed
import com.mytraker.app.domain.formatValue
import com.mytraker.app.domain.progressText
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/** Next time of day [minute] strictly after [now]. */
fun nextReminder(minute: Int, now: ZonedDateTime): ZonedDateTime {
    val time = LocalTime.of(minute / 60, minute % 60)
    val today = now.toLocalDate().atTime(time).atZone(now.zone)
    return if (today > now) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
}

object Reminders {
    private const val CHANNEL = "reminders"
    const val FIRE = "com.mytraker.app.FIRE"
    const val LOG = "com.mytraker.app.LOG"
    const val ID = "habitId"

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Habit reminders", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun intent(context: Context, action: String, id: Long) = PendingIntent.getBroadcast(
        context, id.toInt(), Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(context: Context, habit: Habit) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val fire = intent(context, FIRE, habit.id)
        val minute = habit.reminderMinute
        if (minute == null || habit.archived) return alarms.cancel(fire)
        val at = nextReminder(minute, ZonedDateTime.now()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        } else {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
    }

    fun cancel(context: Context, id: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(intent(context, FIRE, id))
        dismiss(context, id)
    }

    fun dismiss(context: Context, id: Long) =
        context.getSystemService(NotificationManager::class.java).cancel(id.toInt())

    fun notify(context: Context, data: HabitData, app: App) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        val h = data.habit
        val today = LocalDate.now()
        val weekStart = app.settings.prefs.value.weekStart
        val quit = h.type == HabitType.QUIT
        if (!quit && data.isDone(today, weekStart)) return
        val text = if (quit) "${formatElapsed(data.cleanMillis(System.currentTimeMillis()), false)} so far. Keep going!"
        else h.progressText(data.periodValue(today, weekStart))
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(h.color)
            .setContentTitle(h.name)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        if (!quit) n.addAction(0, if (h.step >= h.target) "Done" else "Add ${h.formatValue(h.step)}", intent(context, LOG, h.id))
        context.getSystemService(NotificationManager::class.java).notify(h.id.toInt(), n.build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val id = intent.getLongExtra(Reminders.ID, 0)
        val pending = goAsync()
        app.scope.launch {
            try {
                when (intent.action) {
                    Reminders.FIRE -> app.repo.load(id)?.takeIf { !it.habit.archived }?.let {
                        Reminders.schedule(app, it.habit)
                        Reminders.notify(app, it, app)
                    }
                    Reminders.LOG -> {
                        app.repo.load(id)?.let { app.repo.add(id, LocalDate.now(), it.habit.step) }
                        Reminders.dismiss(app, id)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Alarms are lost on reboot and shift when the clock changes. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val pending = goAsync()
        app.scope.launch {
            try { app.repo.rescheduleAll() } finally { pending.finish() }
        }
    }
}
