package com.drinkpace.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.drinkpace.app.MainActivity
import com.drinkpace.app.R
import com.drinkpace.app.domain.HydrationState

object ReminderNotifications {
    const val CHANNEL_ID = "hydration_reminders"
    const val NOTIFICATION_ID = 4100

    fun show(context: Context, state: HydrationState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Water reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Gentle reminders during your waking hours"
            }
        )
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val addAction = actionPendingIntent(context, ReminderActionReceiver.ACTION_ADD_200, 4101)
        val snoozeAction = actionPendingIntent(context, ReminderActionReceiver.ACTION_SNOOZE, 4102)
        val block = state.currentBlock()
        val title = if (state.dormMode) "DrinkPace · Dorm Mode" else "DrinkPace reminder"
        val body = if (block == null) "A small sip break can fit into your day." else
            "${block.label}: ${state.intakeFor(block)} / ${state.goalFor(block)} ml logged."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "+200 ml", addAction)
            .addAction(0, "Snooze 15m", snoozeAction)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun actionPendingIntent(context: Context, action: String, requestCode: Int) = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
