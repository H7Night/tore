package com.h7night.tore.ui.feature.backup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.h7night.tore.R
import com.h7night.tore.ui.component.BackButton
import com.h7night.tore.ui.component.ConfirmDialog
import com.h7night.tore.ui.component.timer.TrainingSessionState
import kotlin.system.exitProcess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WebDavScreen(
    onBackPress: () -> Unit,
    viewModel: WebDavViewModel = hiltViewModel(),
) {
    val savedConnection by viewModel.connection.collectAsStateWithLifecycle()
    val initialConnection = savedConnection ?: return
    var address by rememberSaveable { mutableStateOf(initialConnection.address) }
    var username by rememberSaveable { mutableStateOf(initialConnection.username) }
    var password by remember { mutableStateOf(initialConnection.password) }
    var confirmSave by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    var confirmUpload by rememberSaveable { mutableStateOf(false) }
    val status by viewModel.status.collectAsStateWithLifecycle()
    val httpStatus by viewModel.httpStatus.collectAsStateWithLifecycle()
    val training by viewModel.trainingState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val busy = status == WebDavStatus.Saving || status == WebDavStatus.Uploading || status == WebDavStatus.Restoring
    val restartRequired = status == WebDavStatus.RestartRequired
    val navigationBlocked = busy || restartRequired
    val canTransfer = !navigationBlocked && address.isNotBlank()
    val cleartext = address.trim().startsWith("http://", ignoreCase = true)
    val cleartextNotice = if (cleartext) "\n\n" + stringResource(R.string.label_webdav_http_warning) else ""

    BackHandler(enabled = navigationBlocked) {}

    if (confirmSave) {
        ConfirmDialog(
            title = stringResource(R.string.label_webdav_save),
            message = stringResource(R.string.label_webdav_http_warning),
            confirmText = stringResource(R.string.label_webdav_save),
            onConfirm = {
                confirmSave = false
                viewModel.save(address, username, password)
            },
            onDismiss = { confirmSave = false },
        )
    }
    if (confirmUpload) {
        ConfirmDialog(
            title = stringResource(R.string.label_webdav_upload),
            message = stringResource(R.string.label_webdav_upload_warning) + cleartextNotice,
            confirmText = stringResource(R.string.label_webdav_upload),
            onConfirm = {
                confirmUpload = false
                viewModel.transfer(address, username, password, restore = false)
            },
            onDismiss = { confirmUpload = false },
        )
    }
    if (confirmRestore) {
        ConfirmDialog(
            title = stringResource(R.string.label_webdav_restore),
            message = stringResource(R.string.label_webdav_restore_warning) + cleartextNotice,
            confirmText = stringResource(R.string.label_restore),
            onConfirm = {
                confirmRestore = false
                viewModel.transfer(address, username, password, restore = true)
            },
            onDismiss = { confirmRestore = false },
        )
    }
    if (restartRequired) {
        AlertDialog(
            title = { Text(stringResource(R.string.label_webdav_restore_ready)) },
            text = { Text(stringResource(R.string.label_webdav_reopen)) },
            onDismissRequest = {},
            confirmButton = {
                Button(onClick = {
                    activity?.finishAndRemoveTask()
                    exitProcess(0)
                }) { Text(stringResource(R.string.label_close)) }
            },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.label_webdav)) },
                navigationIcon = { if (!navigationBlocked) BackButton(onClick = onBackPress) },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).imePadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !navigationBlocked,
                singleLine = true,
                label = { Text(stringResource(R.string.label_webdav_address)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !navigationBlocked,
                singleLine = true,
                label = { Text(stringResource(R.string.label_webdav_username)) },
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !navigationBlocked,
                singleLine = true,
                label = { Text(stringResource(R.string.label_webdav_password)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Text(
                stringResource(R.string.label_webdav_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = {
                    if (cleartext) confirmSave = true else viewModel.save(address, username, password)
                },
                enabled = canTransfer,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.label_webdav_save)) }
            Button(
                onClick = { confirmUpload = true },
                enabled = canTransfer,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.label_webdav_upload)) }
            OutlinedButton(
                onClick = { confirmRestore = true },
                enabled = canTransfer && training !is TrainingSessionState.Active,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.label_webdav_restore)) }
            val message = when {
                status == WebDavStatus.ServerError ->
                    stringResource(R.string.error_webdav_server, httpStatus ?: 0)
                status == WebDavStatus.Idle && training is TrainingSessionState.Active ->
                    stringResource(R.string.error_webdav_active_workout)
                else -> status.messageResource()?.let { stringResource(it) }
            }
            if (message != null) {
                Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

private fun WebDavStatus.messageResource(): Int? = when (this) {
    WebDavStatus.Saving -> R.string.label_webdav_checking
    WebDavStatus.Saved -> R.string.label_webdav_saved
    WebDavStatus.SavedUnverified -> R.string.label_webdav_saved_unverified
    WebDavStatus.SaveFailed -> R.string.error_webdav_save
    WebDavStatus.LoadFailed -> R.string.error_webdav_load
    WebDavStatus.Uploading -> R.string.label_backup_in_progress
    WebDavStatus.Restoring -> R.string.label_restore_in_progress
    WebDavStatus.Uploaded -> R.string.label_webdav_uploaded
    WebDavStatus.InvalidConnection -> R.string.error_webdav_connection
    WebDavStatus.InvalidBackup -> R.string.error_webdav_invalid_backup
    WebDavStatus.ActiveWorkout -> R.string.error_webdav_active_workout
    WebDavStatus.AccessDenied -> R.string.error_webdav_access
    WebDavStatus.BackupNotFound -> R.string.error_webdav_missing
    WebDavStatus.TransferFailed -> R.string.error_webdav_transfer
    WebDavStatus.InstallFailed -> R.string.error_webdav_install
    WebDavStatus.Idle, WebDavStatus.ServerError, WebDavStatus.RestartRequired -> null
}
