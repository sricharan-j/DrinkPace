package com.drinkpace.app.ui

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drinkpace.app.domain.HydrationConfig
import com.drinkpace.app.domain.HydrationState
import com.drinkpace.app.domain.TimeBlock
import com.drinkpace.app.notifications.ReminderScheduler
import com.drinkpace.app.widget.DrinkPaceWidget
import com.drinkpace.app.widget.DrinkPaceWidgetReceiver
import java.time.LocalTime

private val Cyan = Color(0xFF00E5FF)
private val Muted = Color(0xFFB0B0B0)
private val Panel = Color(0xFF121212)

@Composable
fun DrinkPaceApp(viewModel: DrinkPaceViewModel) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, "Allow notifications to receive water reminders.", Toast.LENGTH_SHORT).show()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
        if (!state.configured) {
            SetupScreen(
                onSave = { goal, wake, bedtime -> viewModel.saveSetup(goal, wake, bedtime) }
            )
        } else {
            DashboardScreen(
                state = state,
                onAddWater = viewModel::addWater,
                onUndo = viewModel::undoWater,
                onGoalChanged = viewModel::setGoal,
                onModeChanged = viewModel::setDormMode,
                onHoursChanged = viewModel::setWakeHours,
                onIntervalsChanged = viewModel::setIntervals,
                onNotifications = {
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else Toast.makeText(context, "Notifications are enabled for DrinkPace.", Toast.LENGTH_SHORT).show()
                },
                onExactAlarm = { openExactAlarmSettings(context) },
                onPinWidget = { pinWidget(context) }
            )
        }
    }
}

@Composable
private fun SetupScreen(onSave: (Int, LocalTime, LocalTime) -> Unit) {
    var goalText by rememberSaveable { mutableStateOf(HydrationConfig.DEFAULT_GOAL_ML.toString()) }
    var wakeHour by rememberSaveable { mutableStateOf(7) }
    var bedHour by rememberSaveable { mutableStateOf(22) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("DrinkPace", color = Cyan, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text("Build a steady\nhydration rhythm.", color = Color.White, fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text("Set a daily target and waking hours. You can change these any time.", color = Muted, fontSize = 15.sp)
        Spacer(Modifier.height(28.dp))
        SectionCard {
            Text("Daily water goal", color = Color.White, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = goalText,
                onValueChange = { goalText = it.filter(Char::isDigit).take(5) },
                modifier = Modifier.fillMaxWidth(),
                suffix = { Text("ml", color = Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Spacer(Modifier.height(20.dp))
            Text("Waking hours", color = Color.White, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeDropdown("Wake", wakeHour, (5..11).toList(), Modifier.weight(1f)) { wakeHour = it }
                TimeDropdown("Bed", bedHour, (19..23).toList(), Modifier.weight(1f)) { bedHour = it }
            }
        }
        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = Color(0xFFFF8080), fontSize = 13.sp) }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                val goal = goalText.toIntOrNull()
                if (goal == null || goal !in HydrationConfig.MIN_GOAL_ML..HydrationConfig.MAX_GOAL_ML) {
                    error = "Choose a goal from 500 to 10,000 ml."
                } else if (bedHour <= wakeHour) {
                    error = "Bedtime must be after wake-up."
                } else onSave(goal, LocalTime.of(wakeHour, 0), LocalTime.of(bedHour, 0))
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color(0xFF001014))
        ) { Text("Set up DrinkPace", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(12.dp))
        Text("Your reminders are adjustable and can be paused at any time.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun DashboardScreen(
    state: HydrationState,
    onAddWater: (Int) -> Unit,
    onUndo: () -> Unit,
    onGoalChanged: (Int) -> Unit,
    onModeChanged: (Boolean) -> Unit,
    onHoursChanged: (LocalTime, LocalTime) -> Unit,
    onIntervalsChanged: (Int, Int) -> Unit,
    onNotifications: () -> Unit,
    onExactAlarm: () -> Unit,
    onPinWidget: () -> Unit
) {
    val context = LocalContext.current
    var goalText by remember(state.dailyGoalMl) { mutableStateOf(state.dailyGoalMl.toString()) }
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DRINKPACE", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Your daily rhythm", color = Muted, fontSize = 13.sp)
            }
            TextButton(onClick = onPinWidget) { Text("Pin widget", color = Cyan) }
        }

        SectionCard {
            Text("TODAY", color = Muted, fontSize = 12.sp, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(6.dp))
            Text("${state.todayIntakeMl} ml", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
            Text("of ${state.dailyGoalMl} ml goal", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            ProgressBar(state.todayIntakeMl, state.dailyGoalMl, 9.dp)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryAction("+200 ml", Modifier.weight(1f)) { onAddWater(HydrationConfig.QUICK_LOG_ML) }
                PrimaryAction("+500 ml", Modifier.weight(1f)) { onAddWater(HydrationConfig.LARGE_LOG_ML) }
                OutlinedButton(onClick = onUndo, modifier = Modifier.weight(0.8f)) { Text("Undo", color = Muted) }
            }
        }

        SectionCard {
            Text("TIME BLOCKS", color = Muted, fontSize = 12.sp, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(12.dp))
            TimeBlock.entries.forEach { block ->
                val taken = state.intakeFor(block)
                val target = state.goalFor(block)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(block.label, modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Medium)
                    Text("$taken / $target ml", color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(7.dp))
                ProgressBar(taken, target, 7.dp)
                Spacer(Modifier.height(12.dp))
            }
        }

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dorm Mode", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (state.dormMode) "Reminders every ${state.dormIntervalMinutes} min" else "Reminders every ${state.normalIntervalMinutes} min", color = Muted, fontSize = 13.sp)
                }
                Switch(checked = state.dormMode, onCheckedChange = onModeChanged)
            }
            Spacer(Modifier.height(10.dp))
            Text("Dorm Mode uses a shorter interval while your current time block is below its goal.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }

        SectionCard {
            Text("DAILY SETTINGS", color = Muted, fontSize = 12.sp, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(12.dp))
            Text("Daily goal", color = Color.White, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit).take(5) },
                    modifier = Modifier.weight(1f),
                    suffix = { Text("ml", color = Muted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Button(onClick = { goalText.toIntOrNull()?.let(onGoalChanged) }, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color.Black)) { Text("Save") }
            }
            Spacer(Modifier.height(12.dp))
            Text("Waking hours", color = Color.White, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeDropdown("Wake", state.wakeTime.hour, (5..11).toList(), Modifier.weight(1f)) { hour ->
                    onHoursChanged(LocalTime.of(hour, 0), state.bedtime)
                }
                TimeDropdown("Bed", state.bedtime.hour, (19..23).toList(), Modifier.weight(1f)) { hour ->
                    onHoursChanged(state.wakeTime, LocalTime.of(hour, 0))
                }
            }
            Spacer(Modifier.height(18.dp))
            IntervalSlider("Normal mode", state.normalIntervalMinutes, 90..120, Modifier.fillMaxWidth()) { normal -> onIntervalsChanged(normal, state.dormIntervalMinutes) }
            Spacer(Modifier.height(12.dp))
            IntervalSlider("Dorm Mode", state.dormIntervalMinutes, 30..60, Modifier.fillMaxWidth()) { dorm -> onIntervalsChanged(state.normalIntervalMinutes, dorm) }
        }

        SectionCard {
            Text("REMINDERS & WIDGET", color = Muted, fontSize = 12.sp, letterSpacing = 1.1.sp)
            Spacer(Modifier.height(8.dp))
            SettingRow("Notifications", "Action buttons are included in each reminder") { onNotifications() }
            SettingRow("Exact alarm access", exactAlarmSummary(context)) { onExactAlarm() }
            SettingRow("Home screen widget", "Quick log, undo, progress, and Dorm Mode") { onPinWidget() }
        }
        Text("DrinkPace is a tracking and reminder tool. Adjust your goal to fit your own needs.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun SectionCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun ProgressBar(value: Int, total: Int, height: androidx.compose.ui.unit.Dp) {
    val fraction = if (total <= 0) 0f else (value.toFloat() / total).coerceIn(0f, 1f)
    Box(modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(Color(0xFF262626))) {
        Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50)).background(Cyan))
    }
}

@Composable
private fun PrimaryAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier, colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color(0xFF001014))) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TimeDropdown(label: String, value: Int, values: List<Int>, modifier: Modifier = Modifier, onSelected: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        Text(label, color = Muted, fontSize = 12.sp)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(String.format("%02d:00", value), color = Color.White)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                values.forEach { hour ->
                    DropdownMenuItem(text = { Text(String.format("%02d:00", hour)) }, onClick = { expanded = false; onSelected(hour) })
                }
            }
        }
    }
}

@Composable
private fun IntervalSlider(label: String, value: Int, range: IntRange, modifier: Modifier, onSave: (Int) -> Unit) {
    var slider by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Medium)
            Text("${slider.toInt()} min", color = Cyan, fontSize = 13.sp)
        }
        Slider(
            value = slider,
            onValueChange = { slider = it },
            onValueChangeFinished = { onSave(slider.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = 5
        )
    }
}

@Composable
private fun SettingRow(title: String, detail: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(title, color = Color.White, fontSize = 14.sp)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}

private fun exactAlarmSummary(context: Context): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "Reminder timing is available"
    val alarm = context.getSystemService(AlarmManager::class.java)
    return if (alarm?.canScheduleExactAlarms() == true) "Enabled · precise reminder timing" else "Optional · Android may use flexible timing"
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    } else Toast.makeText(context, "Exact alarm access is not needed on this Android version.", Toast.LENGTH_SHORT).show()
}

private fun pinWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(ComponentName(context, DrinkPaceWidgetReceiver::class.java), null, null)
    } else {
        Toast.makeText(context, "Open your launcher’s widget picker and choose DrinkPace.", Toast.LENGTH_LONG).show()
    }
}
