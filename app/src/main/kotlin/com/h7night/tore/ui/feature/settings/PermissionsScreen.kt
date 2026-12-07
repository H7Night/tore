package com.h7night.tore.ui.feature.settings

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.h7night.tore.R
import com.h7night.tore.ui.component.BackButton
import com.h7night.tore.ui.component.SettingsGroup
import com.h7night.tore.ui.component.SettingsRow
import com.h7night.tore.ui.component.timer.openAppPermissionSettings
import com.h7night.tore.ui.component.timer.openWorkoutNotificationSettings
import com.h7night.tore.ui.component.timer.rememberWorkoutNotifications
import com.h7night.tore.ui.theme.KenkoIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PermissionsScreen(
    onBackPress: () -> Unit,
    onBackupClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val notification = rememberWorkoutNotifications()
    var unrestricted by remember { mutableStateOf(context.isBatteryUnrestricted()) }
    var hasBackupFolderAccess by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context, settings.backupUri) {
        unrestricted = context.isBatteryUnrestricted()
        val folder = settings.backupUri?.toUri()
        hasBackupFolderAccess = context.contentResolver.persistedUriPermissions.any {
            it.uri == folder && it.isReadPermission && it.isWritePermission
        }
        onPauseOrDispose {}
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.label_permissions)) },
                navigationIcon = { BackButton(onClick = onBackPress) },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsGroup(title = stringResource(R.string.label_timer_channel)) {
                item {
                    SettingsRow(
                        icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                        title = stringResource(R.string.label_workout_notifications),
                        subtitle = stringResource(R.string.label_notification_rationale),
                        value = permissionStatus(notification.enabled),
                        onClick = {
                            context.openWorkoutNotificationSettings(
                                channel = notification.appEnabled && !notification.channelEnabled,
                            )
                        },
                    )
                }
                item {
                    SettingsRow(
                        icon = { Icon(painter = KenkoIcons.Info, contentDescription = null) },
                        title = stringResource(R.string.label_battery_optimization),
                        subtitle = stringResource(R.string.label_battery_optimization_help),
                        value = stringResource(if (unrestricted) R.string.label_battery_unrestricted else R.string.label_battery_managed),
                        onClick = context::openAppPermissionSettings,
                    )
                }
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.label_timer_foreground)) },
                        supportingContent = { Text(stringResource(R.string.label_permission_automatic)) },
                    )
                }
            }
            SettingsGroup(title = stringResource(R.string.label_backup)) {
                item {
                    SettingsRow(
                        icon = { Icon(painter = KenkoIcons.Save, contentDescription = null) },
                        title = stringResource(R.string.label_backup_location),
                        subtitle = stringResource(R.string.label_backup_permission_help),
                        value = permissionStatus(hasBackupFolderAccess),
                        onClick = onBackupClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun permissionStatus(granted: Boolean): String =
    stringResource(if (granted) R.string.label_permission_granted else R.string.label_permission_missing)

private fun Context.isBatteryUnrestricted(): Boolean =
    getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
