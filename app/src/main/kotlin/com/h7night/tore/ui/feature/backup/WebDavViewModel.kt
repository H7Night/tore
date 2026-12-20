package com.h7night.tore.ui.feature.backup

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h7night.tore.data.backup.InvalidWebDavBackupException
import com.h7night.tore.data.backup.WebDavBackup
import com.h7night.tore.data.backup.WebDavClient
import com.h7night.tore.data.backup.WebDavConnection
import com.h7night.tore.data.backup.WebDavConnectionStore
import com.h7night.tore.data.backup.WebDavDestination
import com.h7night.tore.data.backup.WebDavHttpException
import com.h7night.tore.di.IoDispatcher
import com.h7night.tore.ui.component.timer.TrainingSessionManager
import com.h7night.tore.ui.component.timer.TrainingSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class WebDavStatus {
    Idle, Uploading, Restoring, Uploaded, RestartRequired, InvalidConnection, InvalidBackup,
    ActiveWorkout, AccessDenied, BackupNotFound, ServerError, TransferFailed, InstallFailed,
    Saving, Saved, SavedUnverified, SaveFailed, LoadFailed,
}

@HiltViewModel
internal class WebDavViewModel @Inject constructor(
    private val connectionStore: WebDavConnectionStore,
    @param:IoDispatcher private val io: CoroutineDispatcher,
    private val backup: WebDavBackup,
    private val webDavClient: WebDavClient,
    private val training: TrainingSessionManager,
) : ViewModel() {

    private val _connection = MutableStateFlow<WebDavConnection?>(null)
    val connection = _connection.asStateFlow()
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

    init {
        viewModelScope.launch {
            _connection.value = try {
                withContext(io) { connectionStore.load() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_status.value == WebDavStatus.Idle) _status.value = WebDavStatus.LoadFailed
                WebDavConnection()
            }
        }
    }

    fun save(address: String, username: String, password: String) {
        if (operationInProgress()) return
        val destination = validatedDestination(address, username, password) ?: return
        _status.value = WebDavStatus.Saving
        viewModelScope.launch {
            try {
                withContext(io) { connectionStore.save(address, username, password) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _status.value = WebDavStatus.SaveFailed
                return@launch
            }
            _status.value = try {
                withContext(io) { webDavClient.verify(destination) }
                WebDavStatus.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val response = if (e is WebDavHttpException) "HTTP ${e.status}" else e.javaClass.simpleName
                Log.w("WebDavConnection", "Directory verification failed: $response")
                WebDavStatus.SavedUnverified
            }
        }
    }

    private fun operationInProgress(): Boolean = when (_status.value) {
        WebDavStatus.Saving, WebDavStatus.Uploading, WebDavStatus.Restoring, WebDavStatus.RestartRequired -> true
        else -> false
    }

    private fun validatedDestination(address: String, username: String, password: String): WebDavDestination? =
        try {
            WebDavDestination(address, username, password)
        } catch (_: IllegalArgumentException) {
            _status.value = WebDavStatus.InvalidConnection
            null
        }

    fun transfer(address: String, username: String, password: String, restore: Boolean) {
        if (operationInProgress()) return
        if (restore && trainingState.value is TrainingSessionState.Active) {
            _status.value = WebDavStatus.ActiveWorkout
            return
        }
        val destination = validatedDestination(address, username, password) ?: return

        _status.value = if (restore) WebDavStatus.Restoring else WebDavStatus.Uploading
        viewModelScope.launch {
            try {
                if (restore) backup.prepareRestore(destination) else backup.upload(destination)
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
