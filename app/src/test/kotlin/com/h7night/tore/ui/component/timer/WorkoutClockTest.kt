package com.h7night.tore.ui.component.timer

import kotlin.test.Test
import kotlin.test.assertEquals

class WorkoutClockTest {
    @Test
    fun `elapsed time includes a suspended ticker and excludes pauses`() {
        var now = 1_000L
        val clock = WorkoutClock { now }

        clock.start(60)
        now += 125_400
        assertEquals(185L, clock.elapsedSeconds())

        clock.pause()
        now += 30_000
        assertEquals(185L, clock.elapsedSeconds())

        clock.start()
        now += 600
        assertEquals(186L, clock.elapsedSeconds())

        clock.set(0)
        assertEquals(0L, clock.elapsedSeconds())
    }
}
