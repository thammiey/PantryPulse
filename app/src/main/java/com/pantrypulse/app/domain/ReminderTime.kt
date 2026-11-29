package com.pantrypulse.app.domain

import java.time.ZonedDateTime

/** Pure time maths for medicine reminders, kept separate so it can be unit tested. */
object ReminderTime {
    /** The next moment it is [minuteOfDay] (0..1439) on the clock, strictly after [now]. */
    fun next(now: ZonedDateTime, minuteOfDay: Int): ZonedDateTime {
        val today = now.toLocalDate().atStartOfDay(now.zone).plusMinutes(minuteOfDay.toLong())
        return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(minuteOfDay.toLong())
    }

    /** "8:00 am", "6:30 pm". */
    fun label(minuteOfDay: Int): String {
        val h = minuteOfDay / 60
        val m = minuteOfDay % 60
        return "${if (h % 12 == 0) 12 else h % 12}:${m.toString().padStart(2, '0')} ${if (h < 12) "am" else "pm"}"
    }
}
