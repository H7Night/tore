package com.h7night.tore.domain.model

/** 训练周期推进规则:基于实际训练日序号(1..dayCount)推进到下一个序号,越界回绕。 */
object PlanCycle {
    fun nextDayIndex(actualDayIndex: Int, dayCount: Int): Int =
        if (dayCount <= 0) 1 else (actualDayIndex % dayCount) + 1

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
