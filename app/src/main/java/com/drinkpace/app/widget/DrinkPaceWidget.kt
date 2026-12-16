package com.drinkpace.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.background
import com.drinkpace.app.appContainer
import com.drinkpace.app.domain.HydrationConfig
import com.drinkpace.app.domain.HydrationState
import com.drinkpace.app.domain.TimeBlock
import com.drinkpace.app.notifications.ReminderScheduler
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.Color

private val Black = ColorProvider(Color(0xFF000000))
private val Surface = ColorProvider(Color(0xFF121212))
private val Cyan = ColorProvider(Color(0xFF00E5FF))
private val White = ColorProvider(Color(0xFFFFFFFF))
private val Muted = ColorProvider(Color(0xFFB0B0B0))
private val EmptyBar = ColorProvider(Color(0xFF424242))
private val WaterAmountKey = ActionParameters.Key<Int>("milliliters")

class DrinkPaceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = appContainer(context).hydrationRepository.state.first()
        provideContent { WidgetContent(state) }
    }
}

class DrinkPaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DrinkPaceWidget()
}

@Composable
private fun WidgetContent(state: HydrationState) {
    Column(
        modifier = GlanceModifier.fillMaxSize().background(Black).padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("DRINKPACE", style = TextStyle(color = Cyan, fontSize = 13.sp))
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                if (state.dormMode) "DORM ON" else "DORM OFF",
                modifier = GlanceModifier.background(Surface).clickable(actionRunCallback<ToggleDormAction>()).padding(horizontal = 9.dp, vertical = 5.dp),
                style = TextStyle(color = if (state.dormMode) Cyan else Muted, fontSize = 11.sp)
            )
        }
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text("${state.todayIntakeMl} / ${state.dailyGoalMl} ml", style = TextStyle(color = White, fontSize = 18.sp))
        Spacer(modifier = GlanceModifier.height(7.dp))
        TimeBlock.entries.forEach { block -> BlockProgress(state, block) }
        Spacer(modifier = GlanceModifier.defaultWeight())
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            WidgetAction("+200 ml", 200)
            Spacer(modifier = GlanceModifier.width(6.dp))
            WidgetAction("+500 ml", 500)
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                "Undo",
                modifier = GlanceModifier.background(Surface).clickable(actionRunCallback<UndoWaterAction>()).padding(horizontal = 10.dp, vertical = 7.dp),
                style = TextStyle(color = Muted, fontSize = 12.sp)
            )
        }
    }
}

@Composable
private fun BlockProgress(state: HydrationState, block: TimeBlock) {
    val consumed = state.intakeFor(block)
    val goal = state.goalFor(block)
    val filled = if (goal <= 0) 0 else ((consumed.toFloat() / goal) * 10).toInt().coerceIn(0, 10)
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(block.label, modifier = GlanceModifier.width(62.dp), style = TextStyle(color = Muted, fontSize = 10.sp))
        Text("█".repeat(filled), style = TextStyle(color = Cyan, fontSize = 11.sp))
        Text("░".repeat(10 - filled), style = TextStyle(color = EmptyBar, fontSize = 11.sp))
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text("$consumed/$goal", style = TextStyle(color = Muted, fontSize = 10.sp))
    }
    Spacer(modifier = GlanceModifier.height(2.dp))
}

@Composable
private fun WidgetAction(label: String, amount: Int) {
    Text(
        label,
        modifier = GlanceModifier.background(Cyan).clickable(
            actionRunCallback<LogWaterAction>(actionParametersOf(WaterAmountKey to amount))
        ).padding(horizontal = 11.dp, vertical = 7.dp),
        style = TextStyle(color = Black, fontSize = 12.sp)
    )
}

class LogWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val amount = parameters[WaterAmountKey] ?: HydrationConfig.QUICK_LOG_ML
        appContainer(context).hydrationRepository.addWater(amount)
        DrinkPaceWidget().updateAll(context)
        ReminderScheduler.synchronize(context)
    }
}

class UndoWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        appContainer(context).hydrationRepository.undoWater()
        DrinkPaceWidget().updateAll(context)
        ReminderScheduler.synchronize(context)
    }
}

class ToggleDormAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repository = appContainer(context).hydrationRepository
        val state = repository.state.first()
        repository.setDormMode(!state.dormMode)
        DrinkPaceWidget().updateAll(context)
        ReminderScheduler.synchronize(context)
    }
}
