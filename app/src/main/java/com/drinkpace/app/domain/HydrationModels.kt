package com.drinkpace.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

data class DrinkLog(val id: String, val amountMl: Int, val loggedAtMillis: Long)

enum class TimeBlock(val label: String) {
    MORNING("Morning"), NOON("Noon"), EVENING("Evening")
}

data class HydrationState(
    val configured: Boolean = false,
    val dailyGoalMl: Int = HydrationConfig.DEFAULT_GOAL_ML,
    val wakeTime: LocalTime = LocalTime.of(7, 0),
    val bedtime: LocalTime = LocalTime.of(22, 0),
    val dormMode: Boolean = false,
    val normalIntervalMinutes: Int = HydrationConfig.DEFAULT_NORMAL_INTERVAL_MINUTES,
    val dormIntervalMinutes: Int = HydrationConfig.DEFAULT_DORM_INTERVAL_MINUTES,
    val logs: List<DrinkLog> = emptyList()
) {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val today: LocalDate get() = LocalDate.now(zone)
    val todayLogs: List<DrinkLog>
        get() = logs.filter { Instant.ofEpochMilli(it.loggedAtMillis).atZone(zone).toLocalDate() == today }
    val todayIntakeMl: Int get() = todayLogs.sumOf { it.amountMl }
    val activeIntervalMinutes: Int get() = if (dormMode) dormIntervalMinutes else normalIntervalMinutes

    fun intakeFor(block: TimeBlock): Int = todayLogs
        .filter { blockFor(Instant.ofEpochMilli(it.loggedAtMillis).atZone(zone).toLocalTime()) == block }
        .sumOf { it.amountMl }

    fun goalFor(block: TimeBlock): Int {
        val durations = TimeBlock.entries.associateWith { durationMinutes(it) }
        val total = durations.values.sum().coerceAtLeast(1)
        return (dailyGoalMl * durations.getValue(block).toDouble() / total).roundToInt()
    }

    fun currentBlock(now: LocalTime = LocalTime.now()): TimeBlock? =
        TimeBlock.entries.firstOrNull { now >= blockStart(it) && now < blockEnd(it) }

    fun isWithinWakeHours(now: LocalTime = LocalTime.now()): Boolean = now >= wakeTime && now < bedtime

    fun blockFor(time: LocalTime): TimeBlock? = TimeBlock.entries.firstOrNull {
        time >= blockStart(it) && time < blockEnd(it)
    }

    fun blockStart(block: TimeBlock): LocalTime = when (block) {
        TimeBlock.MORNING -> wakeTime
        TimeBlock.NOON -> maxOf(wakeTime, HydrationConfig.NOON_BOUNDARY)
        TimeBlock.EVENING -> maxOf(wakeTime, HydrationConfig.AFTERNOON_BOUNDARY)
    }

    fun blockEnd(block: TimeBlock): LocalTime = when (block) {
        TimeBlock.MORNING -> minOf(bedtime, HydrationConfig.NOON_BOUNDARY)
        TimeBlock.NOON -> minOf(bedtime, HydrationConfig.AFTERNOON_BOUNDARY)
        TimeBlock.EVENING -> bedtime
    }

    private fun durationMinutes(block: TimeBlock): Long {
        val start = blockStart(block)
        val end = blockEnd(block)
        return if (end > start) Duration.between(start, end).toMinutes() else 0L
    }
}
