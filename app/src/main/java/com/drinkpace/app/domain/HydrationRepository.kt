package com.drinkpace.app.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalTime

/** Single source of truth shared by the app, widget, and reminder actions. */
interface HydrationRepository {
    val state: Flow<HydrationState>
    suspend fun saveSetup(goalMl: Int, wake: LocalTime, bedtime: LocalTime)
    suspend fun setGoal(goalMl: Int)
    suspend fun setWakeHours(wake: LocalTime, bedtime: LocalTime)
    suspend fun setDormMode(enabled: Boolean)
    suspend fun setIntervals(normalMinutes: Int, dormMinutes: Int)
    suspend fun addWater(amountMl: Int)
    suspend fun undoWater(amountMl: Int = HydrationConfig.UNDO_ML)
    suspend fun refreshDayBoundary()
}
