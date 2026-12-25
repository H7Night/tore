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

package com.h7night.tore.ui.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.h7night.tore.data.repository.ExerciseRepo
import com.h7night.tore.data.repository.PlanRepo
import com.h7night.tore.data.repository.SessionRepo
import com.h7night.tore.domain.model.Exercise
import com.h7night.tore.domain.model.TrainingExercise
import com.h7night.tore.domain.model.orderTrainingExercises
import com.h7night.tore.domain.model.today
import com.h7night.tore.domain.model.titlesMap
import com.h7night.tore.ui.base.KenkoViewModel
import com.h7night.tore.ui.component.timer.TimerManager
import com.h7night.tore.ui.component.timer.TimerState
import com.h7night.tore.ui.component.timer.TrainingSessionManager
import com.h7night.tore.ui.component.timer.TrainingSessionState
import com.h7night.tore.utils.asStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel @Inject constructor(
    private val planRepo: PlanRepo,
    private val sessionRepo: SessionRepo,
    private val exerciseRepo: ExerciseRepo,
    val timerManager: TimerManager,
    val trainingSessionManager: TrainingSessionManager,
) : KenkoViewModel() {

    private val observedDate = MutableStateFlow(today())
    val currentDate: StateFlow<LocalDate> = observedDate
    private val workoutDates = combine(currentDate, trainingSessionManager.sessionState) { date, state ->
        (state as? TrainingSessionState.Active)?.date ?: date
    }.distinctUntilChanged()
    private val planStream = workoutDates.flatMapLatest(planRepo::currentOn)
    private val sessionStream = workoutDates.flatMapLatest(sessionRepo::streamByDate)
    private val sessionsStream = sessionRepo.stream

    /** This week's completed records, counted from Monday through today. */
    val weeklySummary: StateFlow<HomeWeekSummary> = combine(sessionsStream, currentDate) { sessions, date ->
        val monday = date.minus(date.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
        val weekSessions = sessions.filter { session ->
            session.date in monday..date &&
                (session.sets.isNotEmpty() || (session.durationSeconds ?: 0L) > 0L)
        }
        HomeWeekSummary(
            sessions = weekSessions.size,
            durationSeconds = weekSessions.sumOf { it.durationSeconds ?: 0L },
        )
    }.asStateFlow(HomeWeekSummary(), started = SharingStarted.Eagerly)

    private val planItemStream = combine(
        sessionStream,
        planStream,
        planRepo.planItems
    ) { session, plan, planItems ->
        val day = session?.dayIndexOverride ?: plan?.currentDayIndex
        planItems.filter { it.planId == plan?.id && it.dayIndex == day }
    }

    init {
        viewModelScope.launch {
            while (true) {
                refreshDate()
                delay(30_000)
            }
        }
    }

    fun refreshDate() {
        observedDate.value = today()
    }

    private fun workoutDate(): LocalDate =
        (trainingSessionManager.sessionState.value as? TrainingSessionState.Active)?.date ?: today()

    val planName: StateFlow<String?> = planStream.map { it?.name }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allExercises: StateFlow<List<Exercise>> = exerciseRepo.stream
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 本次训练显式添加的动作(计划外、或暂无组也要显示的"空动作")。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val extraExercises: Flow<List<Exercise>> = sessionStream.flatMapLatest { session ->
        val id = session?.id
        if (id == null) {
            flowOf(emptyList())
        } else {
            combine(sessionRepo.streamSessionExerciseIds(id), allExercises) { ids, all ->
                ids.mapNotNull { eid -> all.find { it.id == eid } }
            }
        }
    }

    /** 供 UI 判断哪些动作是"手动添加的",以便显示移除入口。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    val extraExerciseIds: StateFlow<List<Int>> = sessionStream.flatMapLatest { session ->
        val id = session?.id
        if (id == null) flowOf(emptyList()) else sessionRepo.streamSessionExerciseIds(id)
    }.asStateFlow(emptyList(), started = SharingStarted.Eagerly)

    val planDaysWithExercises: StateFlow<Set<Int>> =
        combine(planStream, planRepo.planItems) { plan, items ->
            items.filter { it.planId == plan?.id }.map { it.dayIndex }.toSet()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val previousSessionDate: StateFlow<LocalDate?> = combine(
        planStream,
        sessionStream,
        workoutDates,
    ) { plan, session, date ->
        val day = session?.dayIndexOverride ?: plan?.currentDayIndex
        if (day == null) null else sessionRepo.previousSessionDate(date, plan?.id, day)
    }.flatMapLatest { it ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val planExercises: StateFlow<List<com.h7night.tore.domain.model.PlanItem>> = planItemStream
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sessionSets: StateFlow<List<TrainingExercise>> =
        combine(sessionStream, planItemStream, extraExercises) { session, planItems, extra ->
            orderTrainingExercises(
                planned = (planItems.map { it.exercise } + extra).distinctBy { it.id },
                sets = session?.sets ?: emptyList(),
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val state: StateFlow<HomeUiData> = combine(
        planStream,
        sessionStream,
        sessionsStream,
        planItemStream,
        timerManager.state,
        trainingSessionManager.sessionState,
        workoutDates,
    ) { array: Array<*> ->
        val currentPlan = array[0] as? com.h7night.tore.domain.model.Plan
        val currentSession = array[1] as? com.h7night.tore.domain.model.Session
        @Suppress("UNCHECKED_CAST")
        val sessions = array[2] as List<com.h7night.tore.domain.model.Session>
        @Suppress("UNCHECKED_CAST")
        val planItems = array[3] as List<com.h7night.tore.domain.model.PlanItem>
        val timerState = array[4] as TimerState
        val trainingState = array[5] as TrainingSessionState
        val date = array[6] as LocalDate

        val isFirstSession = sessions.size <= 1 && sessions.firstOrNull()?.date == date
        val dayIndex = currentSession?.dayIndexOverride ?: currentPlan?.currentDayIndex
        val dayCount = currentPlan?.dayCount ?: 7
        val dayTitle = dayIndex?.let { currentPlan?.titlesMap?.get(it) }
        val isRestDay = dayIndex != null && planItems.isEmpty()
        HomeUiData(
            isPlanSelected = currentPlan != null,
            isSessionStarted = currentSession != null && currentSession.sets.isNotEmpty(),
            isTodayEmpty = planItems.isEmpty(),
            isFirstSession = isFirstSession,
            currentPlanId = currentPlan?.id,
            sessionDates = sessions.map { it.date }.toSet(),
            timerState = timerState,
            trainingState = trainingState,
            date = date,
            recordedDurationSeconds = currentSession?.takeIf { it.date == date }?.durationSeconds ?: 0L,
            planName = currentPlan?.name,
            dayIndex = dayIndex,
            dayCount = dayCount,
            isRestDay = isRestDay,
            dayTitle = dayTitle,
            todayExercises = planItems.map { it.exercise },
            dayTitles = currentPlan?.titlesMap.orEmpty(),
        )
    }.asStateFlow(
        HomeUiData(
            isPlanSelected = true,
            isSessionStarted = false,
            isTodayEmpty = false,
            isFirstSession = false,
            currentPlanId = null,
            sessionDates = emptySet(),
            timerState = TimerState.IDLE,
            trainingState = TrainingSessionState.Idle,
            planName = null,
            todayExercises = emptyList(),
        ),
        started = SharingStarted.Eagerly,
    )

    fun startWorkout() {
        trainingSessionManager.startTraining()
    }

    fun pauseWorkout() {
        timerManager.pause()
    }

    fun resumeWorkout() {
        timerManager.resume()
    }

    fun resetTimer() {
        trainingSessionManager.endAndReset()
    }

    fun endWorkout() {
        val date = workoutDate()
        trainingSessionManager.endTraining()
        launchCatching {
            val plan = planRepo.currentOn(date).first() ?: return@launchCatching
            val session = sessionRepo.streamByDate(date).first()
            if (session?.sets?.isNotEmpty() == true) {
                val day = session.dayIndexOverride ?: plan.currentDayIndex
                sessionRepo.updateDayIndex(date, day)
                planRepo.advanceDay(requireNotNull(plan.id), plan.currentDayIndex)
            }
        }
    }

    fun selectTrainingDay(planId: Int, dayIndex: Int, onComplete: (Boolean) -> Unit) {
        val date = workoutDate()
        viewModelScope.launch {
            val saved = try {
                val plan = planRepo.currentOn(date).first()
                if (plan?.id == planId && dayIndex in 1..plan.dayCount) {
                    sessionRepo.updateDayIndex(date, dayIndex)
                    true
                } else {
                    false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            onComplete(saved)
        }
    }

    fun clearTodaySets() {
        launchCatching {
            sessionRepo.clearSets(workoutDate())
        }
    }

    fun removeSet(setId: Int) {
        launchCatching {
            sessionRepo.removeSet(setId)
        }
    }

    /** 多选添加动作(计划外/空动作也算入本次训练)。 */
    fun addExercises(exercises: List<Exercise>) {
        launchCatching {
            val sessionId = sessionRepo.getSessionIdOrCreate(workoutDate())
            exercises.forEach { exercise ->
                exercise.id?.let { sessionRepo.addSessionExercise(sessionId, it) }
            }
        }
    }

    /** 移除手动添加的动作。 */
    fun removeExtraExercise(exercise: Exercise) {
        launchCatching {
            val exerciseId = exercise.id ?: return@launchCatching
            val sessionId = sessionRepo.streamByDate(workoutDate()).first()?.id ?: return@launchCatching
            sessionRepo.removeSessionExercise(sessionId, exerciseId)
        }
    }
}

@Immutable
data class HomeWeekSummary(
    val sessions: Int = 0,
    val durationSeconds: Long = 0L,
)

@Immutable
data class HomeUiData(
    val isPlanSelected: Boolean,
    val isSessionStarted: Boolean,
    val isTodayEmpty: Boolean,
    val isFirstSession: Boolean,
    val currentPlanId: Int?,
    val sessionDates: Set<LocalDate>,
    val date: LocalDate = today(),
    val recordedDurationSeconds: Long = 0L,
    val timerState: TimerState = TimerState.IDLE,
    val trainingState: TrainingSessionState = TrainingSessionState.Idle,
    val planName: String? = null,
    val dayIndex: Int? = null,
    val dayCount: Int = 7,
    val dayTitles: Map<Int, String> = emptyMap(),
    val isRestDay: Boolean = false,
    val dayTitle: String? = null,
    val todayExercises: List<com.h7night.tore.domain.model.Exercise> = emptyList(),
)
