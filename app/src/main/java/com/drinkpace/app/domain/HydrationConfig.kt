package com.drinkpace.app.domain

import java.time.LocalTime

/** Tunable product defaults and the boundaries used by pacing and reminders. */
object HydrationConfig {
    const val DEFAULT_GOAL_ML = 2_500
    const val MIN_GOAL_ML = 500
    const val MAX_GOAL_ML = 10_000
    const val QUICK_LOG_ML = 200
    const val LARGE_LOG_ML = 500
    const val UNDO_ML = 200
    const val DEFAULT_NORMAL_INTERVAL_MINUTES = 105
    const val DEFAULT_DORM_INTERVAL_MINUTES = 40
    const val MIN_NORMAL_INTERVAL_MINUTES = 90
    const val MAX_NORMAL_INTERVAL_MINUTES = 120
    const val MIN_DORM_INTERVAL_MINUTES = 30
    const val MAX_DORM_INTERVAL_MINUTES = 60
    const val RETAIN_LOG_DAYS = 90L

    val NOON_BOUNDARY: LocalTime = LocalTime.NOON
    val AFTERNOON_BOUNDARY: LocalTime = LocalTime.of(17, 0)
}
