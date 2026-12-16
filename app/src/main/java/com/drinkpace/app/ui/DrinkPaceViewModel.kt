package com.drinkpace.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.glance.appwidget.updateAll
import com.drinkpace.app.DrinkPaceApplication
import com.drinkpace.app.domain.HydrationConfig
import com.drinkpace.app.domain.HydrationState
import com.drinkpace.app.notifications.ReminderScheduler
import com.drinkpace.app.widget.DrinkPaceWidget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime

/** UI-facing MVVM boundary; Compose observes state and sends user intent through this class. */
class DrinkPaceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DrinkPaceApplication
    private val repository = app.container.hydrationRepository

    val state = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HydrationState()
    )

    init {
        viewModelScope.launch {
            repository.refreshDayBoundary()
            synchronizeSurfaces()
        }
    }

    fun saveSetup(goalMl: Int, wake: LocalTime, bedtime: LocalTime) = change {
        repository.saveSetup(goalMl, wake, bedtime)
    }

    fun setGoal(goalMl: Int) = change { repository.setGoal(goalMl) }
    fun setWakeHours(wake: LocalTime, bedtime: LocalTime) = change { repository.setWakeHours(wake, bedtime) }
    fun setDormMode(enabled: Boolean) = change { repository.setDormMode(enabled) }
    fun setIntervals(normal: Int, dorm: Int) = change { repository.setIntervals(normal, dorm) }
    fun addWater(amountMl: Int) = change { repository.addWater(amountMl) }
    fun undoWater() = change { repository.undoWater(HydrationConfig.UNDO_ML) }

    private fun change(action: suspend () -> Unit) {
        viewModelScope.launch {
            action()
            synchronizeSurfaces()
        }
    }

    private suspend fun synchronizeSurfaces() {
        val context = getApplication<Application>()
        ReminderScheduler.synchronize(context)
        DrinkPaceWidget().updateAll(context)
    }
}
