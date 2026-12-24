package com.h7night.tore.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlanCycleTest {

    @Test
    fun advancesToNextDay() {
        assertEquals(2, PlanCycle.nextDayIndex(1, 7))
    }

    @Test
    fun wrapsAroundAtCycleEnd() {
        assertEquals(1, PlanCycle.nextDayIndex(7, 7))
    }

    @Test
    fun supportsCustomCycleLength() {
        assertEquals(2, PlanCycle.nextDayIndex(1, 3))
        assertEquals(1, PlanCycle.nextDayIndex(3, 3))
    }

    @Test
    fun temporaryTrainingDayDoesNotSkipScheduledDay() {
        // 原定 A，今天临时练 C，明天仍应为 B。
        assertEquals(2, PlanCycle.nextDayIndex(1, 4))
    }

    @Test
    fun guardsAgainstNonPositiveDayCount() {
        // dayCount <= 0 时避免 % 0 崩溃,退回 Day1
        assertEquals(1, PlanCycle.nextDayIndex(1, 0))
        assertEquals(1, PlanCycle.nextDayIndex(1, -1))
    }

    @Test
    fun skipsRestDayOnlyAfterItsCalendarDateHasPassed() {
        val trainingDays = setOf(1, 3)
        assertEquals(2, PlanCycle.skipElapsedRestDays(2, 3, trainingDays, elapsedDays = 0))
        assertEquals(3, PlanCycle.skipElapsedRestDays(2, 3, trainingDays, elapsedDays = 1))
        assertEquals(3, PlanCycle.skipElapsedRestDays(2, 3, trainingDays, elapsedDays = 8))
    }

    @Test
    fun skipsConsecutiveRestDaysAcrossCycleBoundary() {
        val trainingDays = setOf(2, 3)
        assertEquals(1, PlanCycle.skipElapsedRestDays(4, 4, trainingDays, elapsedDays = 1))
        assertEquals(2, PlanCycle.skipElapsedRestDays(4, 4, trainingDays, elapsedDays = 2))
    }

    @Test
    fun preservesPositionInPlanWithNoTrainingDays() {
        assertEquals(2, PlanCycle.skipElapsedRestDays(2, 3, emptySet(), elapsedDays = 8))
    }
}
