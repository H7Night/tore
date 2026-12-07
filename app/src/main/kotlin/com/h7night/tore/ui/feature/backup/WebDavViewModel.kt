package com.h7night.tore.ui.feature.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h7night.tore.data.backup.InvalidWebDavBackupException
import com.h7night.tore.data.backup.WebDavBackup
import com.h7night.tore.data.backup.WebDavDestination
import com.h7night.tore.data.backup.WebDavHttpException
import com.h7night.tore.ui.component.timer.TrainingSessionManager
import com.h7night.tore.ui.component.timer.TrainingSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class WebDavStatus {
    Idle, Uploading, Restoring, Uploaded, RestartRequired, InvalidConnection, InvalidBackup,
    ActiveWorkout, AccessDenied, BackupNotFound, ServerError, TransferFailed, InstallFailed,
}

@HiltViewModel
internal class WebDavViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val backup: WebDavBackup,
    private val training: TrainingSessionManager,
) : ViewModel() {

    private val connection = context.getSharedPreferences("webdav_connection", Context.MODE_PRIVATE)
    val savedAddress = connection.getString("address", "").orEmpty()
    val savedUsername = connection.getString("username", "").orEmpty()
    val trainingState = training.sessionState

    private val _status = MutableStateFlow(
        when {
            backup.startupRestoreFailed -> WebDavStatus.InstallFailed
            backup.isRestorePending -> WebDavStatus.RestartRequired
            else -> WebDavStatus.Idle
        },
    )
    val status = _status.asStateFlow()
    private val _httpStatus = MutableStateFlow<Int?>(null)
    val httpStatus = _httpStatus.asStateFlow()

    fun transfer(address: String, username: String, password: String, restore: Boolean) {
        if (_status.value in setOf(WebDavStatus.Uploading, WebDavStatus.Restoring, WebDavStatus.RestartRequired)) return
        if (restore && trainingState.value is TrainingSessionState.Active) {
            _status.value = WebDavStatus.ActiveWorkout
            return
        }
        val destination = try {
            WebDavDestination(address, username, password)
        } catch (_: IllegalArgumentException) {
            _status.value = WebDavStatus.InvalidConnection
            return
        }

        _status.value = if (restore) WebDavStatus.Restoring else WebDavStatus.Uploading
        viewModelScope.launch {
            try {
                if (restore) backup.prepareRestore(destination) else backup.upload(destination)
                connection.edit()
                    .putString("address", address.trim())
                    .putString("username", username)
                    .apply()
                _status.value = if (restore) WebDavStatus.RestartRequired else WebDavStatus.Uploaded
            } catch (e: CancellationException) {
                throw e
            } catch (_: InvalidWebDavBackupException) {
                _status.value = WebDavStatus.InvalidBackup
            } catch (e: WebDavHttpException) {
                _httpStatus.value = e.status
                _status.value = when (e.status) {
                    401, 403 -> WebDavStatus.AccessDenied
                    404 -> WebDavStatus.BackupNotFound
                    else -> WebDavStatus.ServerError
                }
            } catch (_: Exception) {
                _status.value = WebDavStatus.TransferFailed
            }
        }
    }
}
