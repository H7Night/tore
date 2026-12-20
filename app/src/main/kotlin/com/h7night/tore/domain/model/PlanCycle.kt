package com.h7night.tore.domain.model

/** 训练周期按原定训练日推进；临时选择其他训练日只影响当天记录。 */
object PlanCycle {
    fun nextDayIndex(scheduledDayIndex: Int, dayCount: Int): Int =
        if (dayCount <= 0) 1 else (scheduledDayIndex % dayCount) + 1
}
