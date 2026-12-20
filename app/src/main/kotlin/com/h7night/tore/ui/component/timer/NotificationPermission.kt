package com.h7night.tore.ui.component.timer

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect

internal data class WorkoutNotifications(val appEnabled: Boolean, val channelEnabled: Boolean) {
    val enabled: Boolean get() = appEnabled && channelEnabled
}

@Composable
internal fun rememberWorkoutNotifications(): WorkoutNotifications {
    val context = LocalContext.current
    var status by remember(context) { mutableStateOf(context.workoutNotifications()) }
    LifecycleResumeEffect(context) {
        status = context.workoutNotifications()
        onPauseOrDispose {}
    }
    return status
}

private fun Context.workoutNotifications(): WorkoutNotifications {
    val manager = getSystemService(NotificationManager::class.java)
    return WorkoutNotifications(
        appEnabled = manager.areNotificationsEnabled(),
        channelEnabled = manager.getNotificationChannel(TimerService.CHANNEL_ID)?.importance !=
            NotificationManager.IMPORTANCE_NONE,
    )
}

internal fun Context.openWorkoutNotificationSettings(channel: Boolean) {
    val intent = Intent(
        if (channel) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS,
    ).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    if (channel) intent.putExtra(Settings.EXTRA_CHANNEL_ID, TimerService.CHANNEL_ID)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openAppPermissionSettings()
    }
}

internal fun Context.openAppPermissionSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
}
