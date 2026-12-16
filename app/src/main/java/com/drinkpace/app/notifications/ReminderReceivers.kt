package com.drinkpace.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import com.drinkpace.app.appContainer
import com.drinkpace.app.domain.HydrationConfig
import com.drinkpace.app.widget.DrinkPaceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                val repo = appContainer(app).hydrationRepository
                val state = repo.state.first()
                val block = state.currentBlock()
                if (state.isWithinWakeHours() && block != null && state.intakeFor(block) < state.goalFor(block)) {
                    ReminderNotifications.show(app, state)
                }
                ReminderScheduler.scheduleNext(app, state)
            } finally {
                pending.finish()
            }
        }
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                val repo = appContainer(app).hydrationRepository
                when (intent?.action) {
                    ACTION_ADD_200 -> {
                        repo.addWater(HydrationConfig.QUICK_LOG_ML)
                        ReminderScheduler.synchronize(app)
                    }
                    ACTION_SNOOZE -> ReminderScheduler.scheduleSnooze(app)
                }
                DrinkPaceWidget().updateAll(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ADD_200 = "com.drinkpace.app.action.ADD_200"
        const val ACTION_SNOOZE = "com.drinkpace.app.action.SNOOZE"
    }
}

class DayRolloverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext
                appContainer(app).hydrationRepository.refreshDayBoundary()
                DrinkPaceWidget().updateAll(app)
                ReminderScheduler.synchronize(app)
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ReminderScheduler.synchronize(context.applicationContext)
                DrinkPaceWidget().updateAll(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
