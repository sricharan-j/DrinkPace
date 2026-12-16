package com.drinkpace.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.drinkpace.app.appContainer
import com.drinkpace.app.domain.HydrationState
import com.drinkpace.app.domain.TimeBlock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/** Schedules one reminder at a time and recalculates after each event or setting change. */
object ReminderScheduler {
    private const val REMINDER_REQUEST = 7001
    private const val ROLLOVER_REQUEST = 7002
    private const val SNOOZE_MINUTES = 15L

    suspend fun synchronize(context: Context) {
        val state = appContainer(context).hydrationRepository.state.first()
        scheduleNext(context, state)
        scheduleDayRollover(context)
    }

    fun scheduleNext(context: Context, state: HydrationState) {
        if (!state.configured) {
            cancel(context, REMINDER_REQUEST, ReminderAlarmReceiver::class.java)
            return
        }
        val whenMillis = nextReminderMillis(state) ?: return
        schedule(context, ReminderAlarmReceiver::class.java, REMINDER_REQUEST, ACTION_REMINDER, whenMillis)
    }

    fun scheduleSnooze(context: Context) {
        val at = System.currentTimeMillis() + SNOOZE_MINUTES * 60_000
        schedule(context, ReminderAlarmReceiver::class.java, REMINDER_REQUEST, ACTION_REMINDER, at)
    }

    fun scheduleDayRollover(context: Context) {
        val now = LocalDateTime.now()
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        schedule(context, DayRolloverReceiver::class.java, ROLLOVER_REQUEST, ACTION_ROLLOVER, nextMidnight)
    }

    private fun nextReminderMillis(state: HydrationState): Long? {
        val now = LocalDateTime.now()
        val interval = state.activeIntervalMinutes.toLong()
        for (block in TimeBlock.entries) {
            val start = state.blockStart(block)
            val end = state.blockEnd(block)
            if (end <= start || state.intakeFor(block) >= state.goalFor(block)) continue
            val startToday = now.toLocalDate().atTime(start)
            val endToday = now.toLocalDate().atTime(end)
            if (!endToday.isAfter(now)) continue
            val base = if (startToday.isAfter(now)) startToday else now
            val candidate = base.plusMinutes(interval)
            if (candidate.isBefore(endToday)) return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }

        // All remaining blocks today are complete or too short. Restart after tomorrow's wake-up.
        val tomorrowWake = now.toLocalDate().plusDays(1).atTime(state.wakeTime).plusMinutes(interval)
        return tomorrowWake.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun schedule(context: Context, receiver: Class<*>, requestCode: Int, action: String, atMillis: Long) {
        val intent = Intent(context, receiver).setAction(action)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } else {
            // Android 12+ can revoke exact-alarm access. Keep reminders working in inexact mode.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
    }

    private fun cancel(context: Context, requestCode: Int, receiver: Class<*>) {
        val intent = Intent(context, receiver).setAction(ACTION_REMINDER)
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pending)
    }

    const val ACTION_REMINDER = "com.drinkpace.app.action.REMINDER"
    const val ACTION_ROLLOVER = "com.drinkpace.app.action.DAY_ROLLOVER"
}

