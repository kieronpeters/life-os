package com.lifeos.hub.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.WorkoutSessionEntity
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.DayActivity
import com.lifeos.hub.domain.FitnessMath
import com.lifeos.hub.domain.TodayWorkout
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class FitnessState(
    val loading: Boolean = true,
    val todayWorkout: TodayWorkout? = null,
    val weekActivity: List<DayActivity> = emptyList(),
    val weekSessions: Int = 0,
    val weeklyTarget: Int = 5,
    val weekVolumeKg: Double = 0.0,
    val weekLabel: String = "",
    val recentSessions: List<WorkoutSessionEntity> = emptyList(),
    val activeSessionId: Long? = null,
    val loggedSets: Map<String, Int> = emptyMap(),
    val activeVolumeKg: Double = 0.0,
    val activeSetCount: Int = 0,
    val lastMessage: String? = null,
)

class FitnessViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(FitnessState())
    val state: StateFlow<FitnessState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val clock = container.clock
            val today: LocalDate = Dates.localDate(clock.instant(), clock.zone)
            val weekStart = Dates.startOfWeek(today)
            val sessions = container.fitness.weekSessions(weekStart)
            val finishedSessions = sessions.filter { it.finishedAt != null }
            val activity = FitnessMath.weekActivity(
                sessions = finishedSessions,
                weekStart = weekStart,
                today = today,
                plannedWeekdays = container.fitness.plannedWeekdays().first(),
                zone = clock.zone,
            )
            val workout = container.fitness.todayWorkout(today)
            val active = container.fitness.activeSessionForToday()
            val logged = active?.let { container.fitness.loggedSetCounts(it.id) } ?: emptyMap()
            val volume = active?.let { session ->
                container.fitness.loggedSets(session.id).sumOf { it.weightKg * it.reps }
            } ?: 0.0
            _state.value = FitnessState(
                loading = false,
                todayWorkout = workout,
                weekActivity = activity,
                weekSessions = finishedSessions.size,
                weeklyTarget = container.settings.settings.value.weeklyWorkoutTarget,
                weekVolumeKg = activity.sumOf { it.volumeKg },
                weekLabel = FitnessMath.weekLabel(weekStart),
                recentSessions = container.fitness.recentSessions.first(),
                activeSessionId = active?.id,
                loggedSets = logged,
                activeVolumeKg = volume,
                activeSetCount = logged.values.sum(),
                lastMessage = _state.value.lastMessage,
            )
        }
    }

    fun startWorkout(): Boolean {
        val workout = _state.value.todayWorkout ?: return false
        viewModelScope.launch {
            val existing = container.fitness.activeSessionForToday()
            if (existing == null) {
                container.fitness.startSession(workout)
                _state.value = _state.value.copy(lastMessage = "Workout started")
            }
            refresh()
        }
        return true
    }

    fun logSet(exerciseId: String, exerciseName: String, weightText: String, repsText: String): Boolean {
        val weight = weightText.replace(',', '.').trim().toDoubleOrNull() ?: 0.0
        val reps = repsText.trim().toIntOrNull() ?: 0
        if (reps <= 0) return false
        viewModelScope.launch {
            val sessionId = _state.value.activeSessionId ?: run {
                val workout = _state.value.todayWorkout ?: return@launch
                container.fitness.activeSessionForToday()?.id ?: container.fitness.startSession(workout)
            }
            val logged = container.fitness.loggedSetCounts(sessionId)[exerciseId] ?: 0
            container.fitness.logSet(
                sessionId = sessionId,
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                setIndex = logged,
                weightKg = weight,
                reps = reps,
            )
            _state.value = _state.value.copy(
                lastMessage = "Set logged · $exerciseName",
            )
            refresh()
        }
        return true
    }

    /** Default prescription for the next set, used to prefill the sheet. */
    fun defaultPrescription(exerciseId: String): Pair<String, String> {
        val planned = _state.value.todayWorkout?.planned?.firstOrNull { it.exerciseId == exerciseId }
        val reps = planned?.repsMin ?: 8
        val weight = when (planned?.equipment) {
            "barbell" -> "60"
            "dumbbell" -> "20"
            "cable" -> "25"
            "machine" -> "40"
            "bodyweight" -> "0"
            else -> "20"
        }
        return weight to reps.toString()
    }

    fun finishWorkout(): Boolean {
        val sessionId = _state.value.activeSessionId ?: return false
        viewModelScope.launch {
            container.fitness.finishSession(sessionId)
            _state.value = _state.value.copy(lastMessage = "Workout saved")
            refresh()
        }
        return true
    }

    fun clearMessage() {
        _state.value = _state.value.copy(lastMessage = null)
    }
}
