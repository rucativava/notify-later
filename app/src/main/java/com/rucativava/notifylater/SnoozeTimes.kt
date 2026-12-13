package com.rucativava.notifylater

import android.app.Activity
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

object SnoozeTimes {

    fun options(): List<Pair<String, ZonedDateTime>> {
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        fun at(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(now.zone)
        val tonight = at(today, 19).let { if (it.isAfter(now)) it else it.plusDays(1) }
        return listOf(
            "+3h" to now.plusHours(3),
            "Tonight" to tonight,
            "Tomorrow" to at(today.plusDays(1), 9),
            "Monday" to at(today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)), 9),
        )
    }

    fun snooze(ctx: Context, key: String, at: ZonedDateTime) {
        val ms = Duration.between(ZonedDateTime.now(), at).toMillis()
        if (ms <= 0) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val copy = nm.activeNotifications.firstOrNull { it.tag == key }?.notification
        if (copy == null) {
            // An original that was never replaced by a copy: let Android snooze it.
            SnoozeListener.instance?.snoozeNotification(key, ms)
        } else {
            // The original is gone; an alarm brings the copy back.
            val back = Intent(ctx, ReturnReceiver::class.java)
                .putExtra("key", key)
                .putExtra("title", copy.extras.getCharSequence(Notification.EXTRA_TITLE))
                .putExtra("text", copy.extras.getCharSequence(Notification.EXTRA_TEXT))
                .putExtra("open", copy.contentIntent)
            ctx.getSystemService(AlarmManager::class.java).setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(),
                PendingIntent.getBroadcast(ctx, key.hashCode(), back,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        }
        nm.cancel(key, 0)
        Toast.makeText(ctx, "Until " + at.format(DateTimeFormatter.ofPattern("EEE dd/MM HH:mm")), Toast.LENGTH_SHORT).show()
    }

    fun pick(activity: Activity, key: String, done: () -> Unit) {
        val now = LocalDateTime.now()
        DatePickerDialog(activity, { _, y, m, d ->
            TimePickerDialog(activity, { _, h, min ->
                snooze(activity, key, LocalDateTime.of(y, m + 1, d, h, min).atZone(ZoneId.systemDefault()))
                done()
            }, 9, 0, true).show()
        }, now.year, now.monthValue - 1, now.dayOfMonth).show()
    }
}
