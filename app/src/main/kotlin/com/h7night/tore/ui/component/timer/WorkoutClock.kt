package com.h7night.tore.ui.component.timer

/** Measures workout time independently of how often the UI can refresh. */
internal class WorkoutClock(private val nowMillis: () -> Long) {
    private var accumulatedMillis = 0L
    private var startedAtMillis: Long? = null

    fun start(initialSeconds: Long? = null) {
        initialSeconds?.let(::set)
        startedAtMillis = nowMillis()
    }

    fun pause() {
        accumulatedMillis = elapsedMillis()
        startedAtMillis = null
    }

    fun set(seconds: Long) {
        accumulatedMillis = seconds * 1_000
        if (startedAtMillis != null) startedAtMillis = nowMillis()
    }

    fun elapsedSeconds(): Long = elapsedMillis() / 1_000

    private fun elapsedMillis(): Long =
        accumulatedMillis + (startedAtMillis?.let { nowMillis() - it } ?: 0L)
}
