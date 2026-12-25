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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.h7night.tore.R
import com.h7night.tore.domain.model.Exercise
import com.h7night.tore.domain.model.TrainingExercise
import com.h7night.tore.ui.component.DeletableSetItem
import com.h7night.tore.ui.component.DeleteIconButton
import com.h7night.tore.ui.component.SetDeleteDialog
import com.h7night.tore.ui.component.StickyHeader
import com.h7night.tore.ui.component.TooltipIconButton
import com.h7night.tore.ui.component.timer.TimerCard
import com.h7night.tore.ui.component.timer.TimerService
import com.h7night.tore.ui.component.timer.TimerState
import com.h7night.tore.ui.component.timer.TrainingSessionState
import com.h7night.tore.ui.component.timer.openWorkoutNotificationSettings
import com.h7night.tore.ui.component.timer.rememberWorkoutNotifications
import com.h7night.tore.ui.feature.session.AddSetSheet
import com.h7night.tore.ui.feature.session.ExerciseSearchDialog
import com.h7night.tore.ui.extension.normalizeInt
import com.h7night.tore.ui.theme.KenkoIcons
import com.h7night.tore.ui.theme.numbers
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Home(
    viewModel: HomeViewModel,
    onProfileClick: () -> Unit,
    onSelectPlanClick: () -> Unit,
    onExploreSessionsClick: () -> Unit,
    onStartSessionClick: () -> Unit,
    onCurrentPlanClick: (Int) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val date by viewModel.currentDate.collectAsStateWithLifecycle()
    val sessionSets by viewModel.sessionSets.collectAsStateWithLifecycle()
    val extraExerciseIds by viewModel.extraExerciseIds.collectAsStateWithLifecycle()
    val activeTimerSeconds by viewModel.timerManager.elapsedSeconds.collectAsStateWithLifecycle()
    val timerSeconds = if (state.timerState == TimerState.IDLE) {
        state.recordedDurationSeconds
    } else {
        activeTimerSeconds
    }
    val allExercises by viewModel.allExercises.collectAsStateWithLifecycle()
    val planDaysWithExercises by viewModel.planDaysWithExercises.collectAsStateWithLifecycle()
    val weeklySummary by viewModel.weeklySummary.collectAsStateWithLifecycle()
    val notification = rememberWorkoutNotifications()
    val context = LocalContext.current
    var showNotificationPrompt by remember { mutableStateOf(false) }

    if (showNotificationPrompt) {
        AlertDialog(
            onDismissRequest = { showNotificationPrompt = false },
            title = { Text(stringResource(R.string.label_workout_notifications)) },
            text = { Text(stringResource(R.string.label_notification_rationale)) },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationPrompt = false
                    context.openWorkoutNotificationSettings(
                        channel = notification.appEnabled && !notification.channelEnabled,
                    )
                }) { Text(stringResource(R.string.label_open_notification_settings)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNotificationPrompt = false
                    viewModel.startWorkout()
                }) { Text(stringResource(R.string.label_continue_workout)) }
            },
        )
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDate() }

    var showEndConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var addSetExercise by remember { mutableStateOf<Exercise?>(null) }
    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var showTrainingDayPicker by remember { mutableStateOf(false) }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.label_reset_timer_title)) },
            text = { Text(stringResource(R.string.label_reset_timer_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetTimer()
                        showResetConfirm = false
                    },
                ) {
                    Text(stringResource(R.string.label_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.label_cancel))
                }
            },
        )
    }

    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(stringResource(R.string.label_end_workout)) },
            text = { Text(stringResource(R.string.label_end_workout_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.endWorkout()
                        showEndConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.label_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirm = false }) {
                    Text(stringResource(R.string.label_cancel))
                }
            },
        )
    }

    addSetExercise?.let { exercise ->
        AddSetSheet(
            exercise = exercise,
            date = state.date,
            onDismiss = { addSetExercise = null },
        )
    }

    if (showAddExerciseDialog) {
        ExerciseSearchDialog(
            exercises = allExercises,
            onExercisesSelected = { exercises ->
                showAddExerciseDialog = false
                viewModel.addExercises(exercises)
            },
            onCreateNew = { _ ->
                showAddExerciseDialog = false
                onStartSessionClick()
            },
            onDismiss = { showAddExerciseDialog = false },
        )
    }

    val currentPlanId = state.currentPlanId
    if (showTrainingDayPicker && currentPlanId != null) {
        TrainingDayPickerDialog(
            planId = currentPlanId,
            dayCount = state.dayCount,
            currentDay = state.dayIndex,
            dayTitles = state.dayTitles,
            daysWithExercises = planDaysWithExercises,
            onSave = viewModel::selectTrainingDay,
            onDismiss = { showTrainingDayPicker = false },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TodayHeader(date = date, modifier = Modifier.weight(1f))
                    TooltipIconButton(
                        tooltip = stringResource(R.string.label_profile),
                        onClick = onProfileClick,
                    ) {
                        Icon(
                            painter = KenkoIcons.Person,
                            contentDescription = stringResource(R.string.label_profile),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                TimerCard(
                    timerState = state.timerState,
                    elapsedSeconds = timerSeconds,
                    hasAccumulatedTime = state.timerState == TimerState.IDLE && timerSeconds > 0,
                    hasSets = state.isSessionStarted,
                    showStart = !state.isTodayEmpty,
                    onStart = {
                        if (notification.enabled) viewModel.startWorkout()
                        else showNotificationPrompt = true
                    },
                    onPause = viewModel::pauseWorkout,
                    onResume = viewModel::resumeWorkout,
                    onEnd = { showEndConfirm = true },
                    onReset = { showResetConfirm = true },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )

                when (state.trainingState) {
                    is TrainingSessionState.Idle -> {
                        PlanInfoCard(
                            isPlanSelected = state.isPlanSelected,
                            planName = state.planName,
                            dayTitle = state.dayTitle,
                            dayIndex = state.dayIndex,
                            dayCount = state.dayCount,
                            isRestDay = state.isRestDay,
                            todayExercises = state.todayExercises,
                            onSelectPlanClick = onSelectPlanClick,
                            onPlanDetails = state.currentPlanId?.let { id -> { onCurrentPlanClick(id) } },
                            onSwitchTrainingDay = { showTrainingDayPicker = true },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        WeeklySummaryCard(
                            summary = weeklySummary,
                            onRecordsClick = onExploreSessionsClick,
                        )
                    }
                    is TrainingSessionState.Active -> {
                        state.dayIndex?.let { day ->
                            Text(
                                text = state.dayTitle?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.label_day_n, day),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        TrainingActionBar(
                            onAddExercise = { showAddExerciseDialog = true },
                            onChangePlan = { showTrainingDayPicker = true },
                            canChangePlan = state.currentPlanId != null,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        InlineTrainingContent(
                            exerciseSets = sessionSets,
                            extraExerciseIds = extraExerciseIds,
                            onAddSet = { exercise -> addSetExercise = exercise },
                            onRemoveSet = viewModel::removeSet,
                            onRemoveExercise = viewModel::removeExtraExercise,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingActionBar(
    onAddExercise: () -> Unit,
    onChangePlan: () -> Unit,
    canChangePlan: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onAddExercise,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.label_add_exercise), style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
            onClick = onChangePlan,
            enabled = canChangePlan,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.label_change_plan), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun InlineTrainingContent(
    exerciseSets: List<TrainingExercise>,
    extraExerciseIds: List<Int>,
    onAddSet: (Exercise) -> Unit,
    onRemoveSet: (Int) -> Unit,
    onRemoveExercise: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
) {
    val collapsedExercises = remember { mutableStateListOf<Int>() }
    var setToDelete by remember { mutableStateOf<Int?>(null) }

    setToDelete?.let { id ->
        SetDeleteDialog(
            onConfirm = { onRemoveSet(id) },
            onDismiss = { setToDelete = null },
        )
    }

    Column(modifier = modifier.padding(horizontal = 12.dp)) {
        exerciseSets.forEach { row ->
            val exercise = row.exercise
            val sets = row.sets
            val isCollapsed = exercise.id in collapsedExercises
            StickyHeader(
                name = exercise.name,
                sequence = row.sequence?.toString(),
                setCount = sets.size,
                isCollapsed = isCollapsed,
                onCollapseToggle = {
                    if (isCollapsed) {
                        exercise.id?.let { collapsedExercises.remove(it) }
                    } else {
                        exercise.id?.let { collapsedExercises.add(it) }
                    }
                },
                actions = {
                    if (exercise.id in extraExerciseIds) {
                        DeleteIconButton(onClick = { onRemoveExercise(exercise) })
                    }
                    OutlinedButton(
                        onClick = { onAddSet(exercise) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.label_add), style = MaterialTheme.typography.labelSmall)
                    }
                },
            )
            if (!isCollapsed) {
                sets.forEachIndexed { index, set ->
                    DeletableSetItem(
                        set = set,
                        onDelete = { set.id?.let { setToDelete = it } },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        title = {
                            Text(
                                text = normalizeInt(index + 1),
                                style = MaterialTheme.typography.displayMedium.numbers(),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklySummaryCard(
    summary: HomeWeekSummary,
    onRecordsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.label_stat_week),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRecordsClick) {
                    Text(stringResource(R.string.label_records))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Column {
                    Text(
                        text = stringResource(R.string.label_week_sessions),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = summary.sessions.toString(),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.label_duration_summary),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = TimerService.formatTime(summary.durationSeconds),
                        style = MaterialTheme.typography.titleLarge.numbers(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(date: LocalDate, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val dateLabel = remember(date, locale) {
        java.time.LocalDate.of(date.year, date.month.ordinal + 1, date.dayOfMonth)
            .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(locale))
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.label_today_training), style = MaterialTheme.typography.titleLarge)
        Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlanInfoCard(
    isPlanSelected: Boolean,
    planName: String?,
    dayTitle: String?,
    dayIndex: Int?,
    dayCount: Int,
    isRestDay: Boolean,
    todayExercises: List<Exercise>,
    onSelectPlanClick: () -> Unit,
    onPlanDetails: (() -> Unit)?,
    onSwitchTrainingDay: () -> Unit,
) {
    if (!isPlanSelected) {
        SelectPlanPrompt(onSelectPlanClick = onSelectPlanClick)
        return
    }
    if (dayIndex == null) return

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!planName.isNullOrBlank()) {
                Text(planName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = if (isRestDay) stringResource(R.string.label_today_rest)
                    else dayTitle?.takeIf { it.isNotBlank() } ?: stringResource(R.string.label_day_n, dayIndex),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.label_day_progress, dayIndex, dayCount),
                style = MaterialTheme.typography.bodySmall.numbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (todayExercises.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    todayExercises.forEach { exercise ->
                        Text(exercise.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSwitchTrainingDay) {
                    Text(stringResource(R.string.label_switch_training_day))
                }
                if (onPlanDetails != null) {
                    TextButton(onClick = onPlanDetails) { Text(stringResource(R.string.label_edit_plan)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainingDayPickerDialog(
    planId: Int,
    dayCount: Int,
    currentDay: Int?,
    dayTitles: Map<Int, String>,
    daysWithExercises: Set<Int>,
    onSave: (Int, Int, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(planId, currentDay) { mutableStateOf(currentDay) }
    var saving by remember(planId) { mutableStateOf(false) }
    var failed by remember(planId) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.label_switch_training_day), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.label_modify_plan_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items((1..dayCount).toList(), key = { it }) { day ->
                    val title = dayTitles[day]?.takeIf { it.isNotBlank() }
                    val dayLabel = stringResource(R.string.label_day_n, day)
                    val isRestDay = day !in daysWithExercises
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(
                                selected = selected == day,
                                enabled = !saving,
                                role = Role.RadioButton,
                                onClick = { selected = day; failed = false },
                            )
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected == day, onClick = null, enabled = !saving)
                        Column(Modifier.weight(1f)) {
                            Text(title ?: dayLabel, style = MaterialTheme.typography.titleMedium)
                            if (title != null || isRestDay) {
                                Text(
                                    if (isRestDay) stringResource(R.string.label_training_day_rest) else dayLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (failed) {
                Text(
                    stringResource(R.string.error_training_day_change),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                enabled = selected != null && selected != currentDay && !saving,
                onClick = {
                    selected?.let { day ->
                        saving = true
                        onSave(planId, day) { saved ->
                            saving = false
                            failed = !saved
                            if (saved) onDismiss()
                        }
                    }
                },
            ) {
                Text(stringResource(if (saving) R.string.label_training_day_saving else R.string.label_confirm))
            }
        }
    }
}

@Composable
private fun SelectPlanPrompt(
    onSelectPlanClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.label_selecting_a_plan),
            style = MaterialTheme.typography.titleLarge.copy(
                lineBreak = LineBreak.Heading,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onSelectPlanClick,
            contentPadding = PaddingValues(
                vertical = 12.dp,
                horizontal = 24.dp,
            ),
        ) {
            Text(text = stringResource(R.string.label_select_plan_one), style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = KenkoIcons.ArrowOutward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}


