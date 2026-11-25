package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiBreakdownUiState {
    data object Idle : AiBreakdownUiState
    data object Loading : AiBreakdownUiState
    data class Success(val steps: List<GoalStep>) : AiBreakdownUiState
    data class Error(val message: String) : AiBreakdownUiState
}

enum class GoalStatus {
    ACTIVE,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String?): GoalStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val interests: List<String> = emptyList(),
    val totalXp: Long = 0L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val lastActiveDate: String = "",
    val completedStepsCount: Long = 0L,
    val completedGoalsCount: Long = 0L,
    val darkMode: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val level: Int
        get() = ((totalXp / 250L) + 1L).toInt()

    val xpInCurrentLevel: Long
        get() = totalXp % 250L

    val levelProgress: Float
        get() = (xpInCurrentLevel.toFloat() / 250f).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class GoalStep(
    val stepId: String = UUID.randomUUID().toString().take(12),
    val title: String = "",
    val estimatedMinutes: Long = 15L,
    val xpValue: Long = 20L,
    val completed: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "stepId" to stepId,
        "title" to title.trim().take(140),
        "estimatedMinutes" to estimatedMinutes.coerceIn(5L, 240L),
        "xpValue" to xpValue.coerceIn(10L, 100L),
        "completed" to completed
    )

    companion object {
        fun fromMap(map: Map<*, *>): GoalStep = GoalStep(
            stepId = (map["stepId"] as? String).orEmpty().ifBlank { UUID.randomUUID().toString().take(12) },
            title = (map["title"] as? String).orEmpty(),
            estimatedMinutes = (map["estimatedMinutes"] as? Number)?.toLong() ?: 15L,
            xpValue = (map["xpValue"] as? Number)?.toLong() ?: 20L,
            completed = (map["completed"] as? Boolean) ?: false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class GoalPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val interest: String = "",
    val targetDate: String? = null,
    val steps: List<GoalStep> = emptyList(),
    val completedSteps: Long = 0L,
    val totalSteps: Long = 0L,
    val status: String = GoalStatus.ACTIVE.name,
    val goalBonusAwarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val goalStatus: GoalStatus
        get() = GoalStatus.fromRaw(status)

    val progressFraction: Float
        get() = if (totalSteps <= 0L) 0f else (completedSteps.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class DailySuggestion(
    val suggestionId: String = UUID.randomUUID().toString().take(12),
    val title: String = "",
    val rationale: String = "",
    val interest: String = "",
    val estimatedMinutes: Long = 15L,
    val xpValue: Long = 25L,
    val accepted: Boolean = false,
    val dismissed: Boolean = false
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "suggestionId" to suggestionId,
        "title" to title.trim().take(140),
        "rationale" to rationale.trim().take(240),
        "interest" to interest.trim().take(50),
        "estimatedMinutes" to estimatedMinutes.coerceIn(5L, 120L),
        "xpValue" to xpValue.coerceIn(10L, 60L),
        "accepted" to accepted,
        "dismissed" to dismissed
    )
}

@Keep
@IgnoreExtraProperties
data class DailySuggestionBatch(
    val userId: String = "",
    val dateKey: String = "",
    val suggestions: List<DailySuggestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val primaryInterest: String = "",
    val totalXp: Long = 0L,
    val currentStreak: Long = 0L,
    val completedStepsCount: Long = 0L,
    val completedGoalsCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StepCompletionReward(
    val stepXpDelta: Long,
    val streakBonusXp: Long,
    val goalCompletionBonusXp: Long,
    val newStreak: Long,
    val stepCompleted: Boolean
) {
    val totalXpDelta: Long
        get() = stepXpDelta + streakBonusXp + goalCompletionBonusXp
}

object InterestCatalog {
    val presets: List<String> = listOf(
        "Coding",
        "Fitness",
        "Design",
        "Reading",
        "Languages",
        "Finance",
        "Writing",
        "Music",
        "Mindfulness",
        "Career",
        "Cooking",
        "Photography"
    )
}
