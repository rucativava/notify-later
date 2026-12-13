package com.rucativava.notifylater

import android.app.Activity
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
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
        SnoozeListener.instance?.snoozeNotification(key, ms)
        ctx.getSystemService(NotificationManager::class.java).cancel(key, 0)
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
