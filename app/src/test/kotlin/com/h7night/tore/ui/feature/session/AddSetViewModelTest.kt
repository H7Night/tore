package com.h7night.tore.ui.feature.session

import com.h7night.tore.data.repository.ExerciseRepo
import com.h7night.tore.data.repository.SessionRepo
import com.h7night.tore.domain.model.Exercise
import com.h7night.tore.domain.model.CountType
import com.h7night.tore.domain.model.Set
import com.h7night.tore.testutil.FakeExerciseRepo
import com.h7night.tore.testutil.FakeSessionRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class AddSetViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val date = LocalDate(2026, 11, 1)
    @BeforeTest fun setup() = Dispatchers.setMain(dispatcher)
    @AfterTest fun teardown() = Dispatchers.resetMain()

    private fun model(exercise: Exercise, history: () -> Set?): AddSetViewModel {
        val repo = object : SessionRepo by FakeSessionRepo() {
            override suspend fun latestSet(exerciseId: Int, date: LocalDate): Set? {
                assertEquals(1, exerciseId)
                assertEquals(this@AddSetViewModelTest.date, date)
                return history()
            }
        }
        val exercises = object : ExerciseRepo by FakeExerciseRepo() {
            override suspend fun get(id: Int) = exercise
        }
        return AddSetViewModel(repo, exercises, 1, date)
    }

    @Test fun `reload brings in latest weight and reps but keeps batch count independent`() = runTest(dispatcher) {
        val exercise = Exercise(name = "Bench", id = 1)
        var history = Set(8, 42.5f, exercise)
        val vm = model(exercise) { history }
        vm.loadDefaults()
        assertTrue(vm.isLoading)
        advanceUntilIdle()
        assertEquals("8", vm.reps.text.toString())
        assertEquals("42.5", vm.weights.text.toString())
        assertEquals("2", vm.setsCount.text.toString())
        history = Set(6, 45f, exercise)
        vm.loadDefaults()
        advanceUntilIdle()
        assertEquals("45.0", vm.weights.text.toString())
        assertEquals("6", vm.reps.text.toString())
    }

    @Test fun `bodyweight toggle preserves additional load and never toggles implicitly`() = runTest(dispatcher) {
        val vm = model(Exercise(name = "Pull up", id = 1, isBodyweight = true)) { null }
        vm.loadDefaults()
        advanceUntilIdle()
        assertTrue(vm.isBodyweightMode)
        assertEquals("0", vm.weights.text.toString())
        vm.setWeighted()
        assertEquals(20f, vm.weights.text.toString().toFloat())
        vm.addWeight(-0.5f)
        vm.setBodyweight()
        vm.setBodyweight()
        assertTrue(vm.isBodyweightMode)
        assertEquals("0", vm.weights.text.toString())
        vm.setWeighted()
        assertEquals(19.5f, vm.weights.text.toString().toFloat())
    }

    @Test fun `weighted bodyweight history is restored`() = runTest(dispatcher) {
        val exercise = Exercise(name = "Pull up", id = 1, isBodyweight = true)
        val vm = model(exercise) { Set(7, 12.5f, exercise) }
        vm.loadDefaults()
        advanceUntilIdle()
        assertFalse(vm.isBodyweightMode)
        assertEquals("12.5", vm.weights.text.toString())
    }

    @Test fun `cardio restores duration but never historical weight`() = runTest(dispatcher) {
        val exercise = Exercise(name = "Run", id = 1, countType = CountType.MINUTES)
        val vm = model(exercise) { Set(35, 20f, exercise) }
        vm.loadDefaults()
        advanceUntilIdle()
        assertEquals("35", vm.reps.text.toString())
        assertEquals(0f, vm.weights.text.toString().toFloat())
    }
    @Test fun `load failure is explicit and does not offer stale defaults`() = runTest(dispatcher) {
        val vm = model(Exercise(name = "Pull up", id = 1, isBodyweight = true)) {
            error("database unavailable")
        }
        vm.loadDefaults()
        advanceUntilIdle()
        assertTrue(vm.hasLoadError)
        assertFalse(vm.isLoading)
    }
}
