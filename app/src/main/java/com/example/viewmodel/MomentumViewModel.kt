package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiBreakdownUiState
import com.example.data.DailySuggestion
import com.example.data.GoalPlan
import com.example.data.GoalStep
import com.example.data.sanitizeInterests
import com.example.data.LeaderboardEntry
import com.example.data.MomentumAiService
import com.example.data.MomentumRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class MomentumViewModel(
    private val repository: MomentumRepository,
    private val aiService: MomentumAiService,
    private val currentUserId: String
) : ViewModel() {

    val todayKey: String = repository.todayDateKey()

    // Two-tier Flow error handling unwrapping CancellationException -> FirebaseFirestoreException
    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load profile")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val goalsState: StateFlow<UiState<List<GoalPlan>>> =
        repository.observeGoals(currentUserId)
            .map<List<GoalPlan>, UiState<List<GoalPlan>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load goals")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val dailySuggestionsState: StateFlow<UiState<List<DailySuggestion>>> =
        repository.observeDailySuggestions(currentUserId, todayKey)
            .map<List<DailySuggestion>, UiState<List<DailySuggestion>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load daily suggestions")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load leaderboard")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _aiBreakdownState = MutableStateFlow<AiBreakdownUiState>(AiBreakdownUiState.Idle)
    val aiBreakdownState: StateFlow<AiBreakdownUiState> = _aiBreakdownState.asStateFlow()

    private val _aiSuggestionsLoading = MutableStateFlow(false)
    val aiSuggestionsLoading: StateFlow<Boolean> = _aiSuggestionsLoading.asStateFlow()

    private val _aiSuggestionsError = MutableStateFlow<String?>(null)
    val aiSuggestionsError: StateFlow<String?> = _aiSuggestionsError.asStateFlow()

    private val _subBreakdownStepId = MutableStateFlow<String?>(null)
    val subBreakdownStepId: StateFlow<String?> = _subBreakdownStepId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var autoRequestedTodaySuggestions = false

    init {
        viewModelScope.launch {
            while (true) {
                repository.expireMissedStreak().onFailure { error ->
                    emitToast(error.localizedMessage ?: "Could not refresh your daily streak.")
                }

                val now = Calendar.getInstance()
                val nextMidnight = (now.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                delay((nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L))
            }
        }
    }

    private fun unwrapFlowError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        return UiState.Error(root.message ?: fallback)
    }

    fun completeOnboarding(
        displayName: String,
        photoUrl: String?,
        interests: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        val cleanInterests = sanitizeInterests(interests)
        if (cleanInterests.isEmpty()) {
            emitToast("Select at least one interest to personalize Momentum.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val existing = (profileState.value as? UiState.Success)?.data
            val result = repository.saveOnboardingProfile(
                displayName = displayName,
                photoUrl = photoUrl,
                interests = cleanInterests,
                existingProfile = existing
            )
            _isSaving.value = false
            result.onSuccess {
                onSuccess()
                refreshDailySuggestions(interestsOverride = cleanInterests)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to save profile.")
            }
        }
    }

    fun updateInterests(interests: List<String>) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (interests.isEmpty()) {
            emitToast("Keep at least one interest selected.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateInterests(interests, profile)
            _isSaving.value = false
            result.onSuccess {
                emitToast("Interests updated. Refresh suggestions to reflect changes.")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not update interests.")
            }
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkMode(enabled).onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update theme preference.")
            }
        }
    }

    fun requestGoalBreakdown(goalTitle: String, interest: String, notes: String) {
        if (goalTitle.isBlank()) {
            _aiBreakdownState.value = AiBreakdownUiState.Error("Enter a goal title first.")
            return
        }
        viewModelScope.launch {
            _aiBreakdownState.value = AiBreakdownUiState.Loading
            val result = aiService.breakDownGoal(goalTitle.trim(), interest, notes.trim())
            result.onSuccess { steps ->
                _aiBreakdownState.value = AiBreakdownUiState.Success(steps)
            }.onFailure { err ->
                _aiBreakdownState.value = AiBreakdownUiState.Error(
                    err.localizedMessage ?: "AI breakdown failed. Please retry."
                )
            }
        }
    }

    fun clearAiBreakdownState() {
        _aiBreakdownState.value = AiBreakdownUiState.Idle
    }

    fun createGoal(
        title: String,
        description: String,
        interest: String,
        targetDate: String?,
        steps: List<GoalStep>,
        onCreated: (String) -> Unit = {}
    ) {
        if (title.isBlank()) {
            emitToast("Please enter a goal title.")
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createGoal(
                title = title,
                description = description,
                interest = interest,
                targetDate = targetDate,
                steps = steps
            )
            _isSaving.value = false
            result.onSuccess { goalId ->
                _aiBreakdownState.value = AiBreakdownUiState.Idle
                emitToast("Plan created with ${steps.size} steps.")
                onCreated(goalId)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to create plan.")
            }
        }
    }

    fun updateGoalSteps(goal: GoalPlan, updatedSteps: List<GoalStep>) {
        viewModelScope.launch {
            repository.updateGoalSteps(goal, updatedSteps).onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update steps.")
            }
        }
    }

    fun splitStepWithAi(goal: GoalPlan, step: GoalStep) {
        viewModelScope.launch {
            _subBreakdownStepId.value = step.stepId
            val aiResult = aiService.subBreakDownStep(
                goalTitle = goal.title,
                stepTitle = step.title,
                interest = goal.interest
            )
            aiResult.onSuccess { microSteps ->
                val idx = goal.steps.indexOfFirst { it.stepId == step.stepId }
                if (idx >= 0) {
                    val replaced = goal.steps.toMutableList().apply {
                        removeAt(idx)
                        addAll(idx, microSteps)
                    }
                    repository.updateGoalSteps(goal, replaced).onSuccess {
                        emitToast("Split into ${microSteps.size} manageable micro-steps.")
                    }.onFailure { err ->
                        emitToast(err.localizedMessage ?: "Could not save micro-steps.")
                    }
                }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "AI could not split this step.")
            }
            _subBreakdownStepId.value = null
        }
    }

    fun deleteGoal(goalId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteGoal(goalId).onSuccess {
                emitToast("Goal removed.")
                onDeleted()
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to delete goal.")
            }
        }
    }

    fun toggleStep(goal: GoalPlan, stepId: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.toggleStepCompletion(profile, goal, stepId).onSuccess { reward ->
                val msg = buildString {
                    if (reward.stepCompleted) {
                        append("+${reward.stepXpDelta} XP")
                        if (reward.streakBonusXp > 0) {
                            append(" · ${reward.newStreak}d Streak +${reward.streakBonusXp} XP")
                        }
                        if (reward.goalCompletionBonusXp > 0) {
                            append(" · Goal Complete +${reward.goalCompletionBonusXp} XP")
                        }
                    } else {
                        append("Step unchecked (${reward.stepXpDelta} XP)")
                    }
                }
                emitToast(msg)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update step.")
            }
        }
    }

    fun ensureDailySuggestionsLoaded(profile: UserProfile, existingSuggestions: List<DailySuggestion>) {
        if (autoRequestedTodaySuggestions || _aiSuggestionsLoading.value) return
        if (existingSuggestions.isNotEmpty()) {
            autoRequestedTodaySuggestions = true
            return
        }
        if (profile.interests.isNotEmpty()) {
            autoRequestedTodaySuggestions = true
            refreshDailySuggestions()
        }
    }

    fun refreshDailySuggestions(interestsOverride: List<String>? = null) {
        val profile = (profileState.value as? UiState.Success)?.data
        val interests = interestsOverride ?: profile?.interests.orEmpty()
        if (interests.isEmpty()) return

        val activeGoals = ((goalsState.value as? UiState.Success)?.data ?: emptyList())
            .filter { it.goalStatus.name == "ACTIVE" }
            .map { it.title }
        val streak = profile?.currentStreak ?: 0L

        viewModelScope.launch {
            _aiSuggestionsLoading.value = true
            _aiSuggestionsError.value = null
            val aiResult = aiService.generateDailySuggestions(
                interests = interests,
                activeGoalTitles = activeGoals,
                currentStreak = streak
            )
            aiResult.onSuccess { generated ->
                repository.saveDailySuggestions(todayKey, generated).onFailure { err ->
                    _aiSuggestionsError.value = err.localizedMessage ?: "Could not cache daily suggestions."
                }
            }.onFailure { err ->
                _aiSuggestionsError.value = err.localizedMessage ?: "Unable to generate daily suggestions."
            }
            _aiSuggestionsLoading.value = false
        }
    }

    fun acceptSuggestionAsGoal(suggestion: DailySuggestion) {
        viewModelScope.launch {
            val initialStep = GoalStep(
                title = suggestion.title,
                estimatedMinutes = suggestion.estimatedMinutes,
                xpValue = suggestion.xpValue,
                completed = false
            )
            val created = repository.createGoal(
                title = suggestion.title,
                description = suggestion.rationale,
                interest = suggestion.interest,
                targetDate = todayKey,
                steps = listOf(initialStep)
            )
            created.onSuccess {
                markSuggestionState(suggestion.suggestionId, accepted = true, dismissed = false)
                emitToast("Added to your active goals.")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not add suggestion.")
            }
        }
    }

    fun attachSuggestionToGoal(suggestion: DailySuggestion, goal: GoalPlan) {
        viewModelScope.launch {
            val newStep = GoalStep(
                title = suggestion.title,
                estimatedMinutes = suggestion.estimatedMinutes,
                xpValue = suggestion.xpValue,
                completed = false
            )
            val updated = repository.updateGoalSteps(goal, goal.steps + newStep)
            updated.onSuccess {
                markSuggestionState(suggestion.suggestionId, accepted = true, dismissed = false)
                emitToast("Added step to \"${goal.title}\".")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Could not attach step.")
            }
        }
    }

    fun dismissSuggestion(suggestionId: String) {
        viewModelScope.launch {
            markSuggestionState(suggestionId, accepted = false, dismissed = true)
        }
    }

    private suspend fun markSuggestionState(
        suggestionId: String,
        accepted: Boolean,
        dismissed: Boolean
    ) {
        val current = (dailySuggestionsState.value as? UiState.Success)?.data ?: return
        val updated = current.map { item ->
            if (item.suggestionId == suggestionId) {
                item.copy(accepted = accepted, dismissed = dismissed)
            } else item
        }
        repository.saveDailySuggestions(todayKey, updated)
    }

    private fun emitToast(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private companion object {
        const val TAG = "MomentumVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
