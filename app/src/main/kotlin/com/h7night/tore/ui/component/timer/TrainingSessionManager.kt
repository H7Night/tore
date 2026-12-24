/*
 * Copyright (C) 2025 LooKeR & Contributors
 * Copyright (C) 2026 H7Night <h7night@gmail.com>
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.h7night.tore.ui.component.timer

import com.h7night.tore.data.health.HealthConnectManager
import com.h7night.tore.data.repository.SessionRepo
import com.h7night.tore.data.repository.SettingsRepo
import com.h7night.tore.domain.health.toHealthExerciseSession
import com.h7night.tore.domain.model.shouldKeepSession
import com.h7night.tore.domain.model.today
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.datetime.LocalDate

sealed interface TrainingSessionState {
    data object Idle : TrainingSessionState
    data class Active(val sessionId: Int, val date: LocalDate) : TrainingSessionState
}

@Singleton
class TrainingSessionManager @Inject constructor(
    private val sessionRepo: SessionRepo,
    private val timerManager: TimerManager,
    private val settingsRepo: SettingsRepo,
    private val healthConnectManager: HealthConnectManager,
    @com.h7night.tore.di.ApplicationScope private val scope: CoroutineScope,
) {

    private val _sessionState = MutableStateFlow<TrainingSessionState>(TrainingSessionState.Idle)
    val sessionState: StateFlow<TrainingSessionState> = _sessionState.asStateFlow()

    fun startTraining() {
        if (_sessionState.value is TrainingSessionState.Active) return
        scope.launch {
            val date = today()
            val sessionId = sessionRepo.getSessionIdOrCreate(date)
            // 首次"开始训练"即记录开始时刻;已存在(继续训练)则保留原值。
            sessionRepo.ensureSessionStarted(sessionId, Clock.System.now().toEpochMilliseconds())
            _sessionState.value = TrainingSessionState.Active(sessionId, date)
            // Continue from existing duration if any
            val existingSession = sessionRepo.streamByDate(date).first()
            val existingDuration = existingSession?.durationSeconds ?: 0L
            if (existingDuration > 0) {
                timerManager.startWithDuration(existingDuration)
            } else {
                timerManager.start()
            }
        }
    }

    fun endTraining() {
        scope.launch {
            val active = _sessionState.value as? TrainingSessionState.Active ?: return@launch
            val elapsed = timerManager.elapsedSeconds.value
            timerManager.stop()
            try {
                if (elapsed > 0) {
                    sessionRepo.updateSessionDuration(active.sessionId, elapsed)
                }
                val sets = sessionRepo.getSets(active.sessionId)
                if (shouldKeepSession(sets.size, elapsed)) {
                    sessionRepo.updateSessionEnded(active.sessionId, Clock.System.now().toEpochMilliseconds())
                    syncSessionToHealth(active.date)
                } else {
                    sessionRepo.deleteSessionById(active.sessionId)
                }
            } finally {
                _sessionState.value = TrainingSessionState.Idle
            }
        }
    }

    /**
     * Aborts a blank workout: discards the set-less session, zeroes the timer and
     * returns to idle. The reset button is only offered while no set was recorded,
     * so this never throws away logged sets.
     */
    fun endAndReset() {
        scope.launch {
            val sessionId = (_sessionState.value as? TrainingSessionState.Active)?.sessionId

            timerManager.stop()

            if (sessionId != null) {
                val sets = sessionRepo.getSets(sessionId)
                if (sets.isEmpty()) {
                    sessionRepo.deleteSessionById(sessionId)
                }
            }

            _sessionState.value = TrainingSessionState.Idle
        }
    }

    /** Best-effort write of a just-ended session to Health Connect. Never throws. */
    private suspend fun syncSessionToHealth(date: LocalDate) {
        if (!settingsRepo.get { healthConnectEnabled }.first()) return
        val session = sessionRepo.streamByDate(date).first() ?: return
        val names = session.performExercises.map { it.name }
        session.toHealthExerciseSession(names)?.let { healthConnectManager.write(it) }
    }
}
