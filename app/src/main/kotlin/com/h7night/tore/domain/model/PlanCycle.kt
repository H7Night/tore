package com.h7night.tore.domain.model

/** 训练周期按原定训练日推进；临时选择其他训练日只影响当天记录。 */
object PlanCycle {
    fun nextDayIndex(scheduledDayIndex: Int, dayCount: Int): Int =
        if (dayCount <= 0) 1 else (scheduledDayIndex % dayCount) + 1

    fun skipElapsedRestDays(
        currentDayIndex: Int,
        dayCount: Int,
        trainingDays: kotlin.collections.Set<Int>,
        elapsedDays: Int,
    ): Int {
        if (dayCount <= 0) return 1
        var day = currentDayIndex.coerceIn(1, dayCount)
        if (trainingDays.isEmpty()) return day
        repeat(elapsedDays.coerceIn(0, dayCount)) {
            if (day in trainingDays) return day
            day = nextDayIndex(day, dayCount)
        }
        return day
    }
}
