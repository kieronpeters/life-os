package com.lifeos.hub.domain

/** One prescribed movement in today's training day. */
data class PlannedExercise(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: String,
    val equipment: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
    val cues: String = "",
) {
    val prescription: String
        get() = "$sets sets × $repsMin–$repsMax"
}

/** Today's programme day joined with the exercise library. */
data class TodayWorkout(
    val dayId: Long,
    val name: String,
    val focus: String,
    val weekday: Int,
    val planned: List<PlannedExercise>,
) {
    val exerciseCount: Int get() = planned.size
    val setCount: Int get() = planned.sumOf { it.sets }
}
