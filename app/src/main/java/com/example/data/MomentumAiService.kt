package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "MomentumAiService"
private const val MODEL_NAME = "gemini-3.5-flash-lite"
private const val AI_TIMEOUT_MS = 60_000L

class MomentumAiService {

    private val breakdownSchema = Schema.obj(
        properties = mapOf(
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Actionable, concise step description starting with a verb"),
                        "estimatedMinutes" to Schema.integer(description = "Realistic effort in minutes between 10 and 90"),
                        "xpValue" to Schema.integer(description = "XP reward between 15 and 50 proportional to effort")
                    )
                ),
                description = "5 to 7 sequential, manageable steps to accomplish the goal"
            )
        )
    )

    private val dailySuggestionsSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short, concrete daily action the user can do today"),
                        "rationale" to Schema.string(description = "One-sentence explanation of why this fits their interests or goals"),
                        "interest" to Schema.string(description = "Matching interest category from the user's interests"),
                        "estimatedMinutes" to Schema.integer(description = "Estimated time in minutes between 10 and 45"),
                        "xpValue" to Schema.integer(description = "XP reward between 15 and 45")
                    )
                ),
                description = "3 to 4 personalized daily suggestions"
            )
        )
    )

    private val breakdownModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = breakdownSchema
            }
        )
    }

    private val dailySuggestionsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = dailySuggestionsSchema
            }
        )
    }

    suspend fun breakDownGoal(
        goalTitle: String,
        interest: String,
        notes: String
    ): Result<List<GoalStep>> {
        return try {
            val prompt = buildString {
                appendLine("You are an expert productivity coach inside the Momentum goal planning app.")
                appendLine("Break down the following complex user goal into 5 to 7 clear, concrete, manageable steps in logical order.")
                appendLine("Each step should be completable in a focused session (10-90 minutes) with a fair XP value (15-50).")
                appendLine("Goal Title: $goalTitle")
                appendLine("Interest Area: $interest")
                if (notes.isNotBlank()) {
                    appendLine("Additional Context: $notes")
                }
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                breakdownModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("AI returned an empty breakdown response."))

            val json = JSONObject(jsonText)
            val array = json.getJSONArray("steps")
            val steps = (0 until array.length()).mapNotNull { idx ->
                val obj = array.getJSONObject(idx)
                val title = obj.optString("title").trim()
                if (title.isBlank()) null
                else GoalStep(
                    stepId = UUID.randomUUID().toString().take(12),
                    title = title.take(140),
                    estimatedMinutes = obj.optLong("estimatedMinutes", 20L).coerceIn(5L, 120L),
                    xpValue = obj.optLong("xpValue", 25L).coerceIn(15L, 50L),
                    completed = false
                )
            }

            if (steps.isEmpty()) {
                Result.failure(IllegalStateException("AI could not generate steps for this goal. Try adding more detail."))
            } else {
                Result.success(steps)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Goal breakdown timed out", e)
            Result.failure(IllegalStateException("AI breakdown timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Goal breakdown failed", e)
            Result.failure(e)
        }
    }

    suspend fun subBreakDownStep(
        goalTitle: String,
        stepTitle: String,
        interest: String
    ): Result<List<GoalStep>> {
        return try {
            val prompt = buildString {
                appendLine("You are an expert productivity coach.")
                appendLine("The user wants to split one complex task step into 3 or 4 smaller, ultra-manageable micro-steps (5-30 minutes each, 15-30 XP each).")
                appendLine("Parent Goal: $goalTitle ($interest)")
                appendLine("Complex Step to Split: $stepTitle")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                breakdownModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("AI returned an empty micro-step response."))

            val json = JSONObject(jsonText)
            val array = json.getJSONArray("steps")
            val steps = (0 until array.length()).mapNotNull { idx ->
                val obj = array.getJSONObject(idx)
                val title = obj.optString("title").trim()
                if (title.isBlank()) null
                else GoalStep(
                    stepId = UUID.randomUUID().toString().take(12),
                    title = title.take(140),
                    estimatedMinutes = obj.optLong("estimatedMinutes", 15L).coerceIn(5L, 60L),
                    xpValue = obj.optLong("xpValue", 20L).coerceIn(15L, 35L),
                    completed = false
                )
            }.take(5)

            if (steps.isEmpty()) {
                Result.failure(IllegalStateException("AI returned no micro-steps. Please try again."))
            } else {
                Result.success(steps)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Step sub-breakdown timed out", e)
            Result.failure(IllegalStateException("AI step split timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Step sub-breakdown failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateDailySuggestions(
        interests: List<String>,
        activeGoalTitles: List<String>,
        currentStreak: Long
    ): Result<List<DailySuggestion>> {
        return try {
            val prompt = buildString {
                appendLine("You are a concise, thoughtful daily planning assistant inside Momentum.")
                appendLine("Generate 3 personalized, actionable daily suggestions tailored to the user's interests and active goals.")
                appendLine("Keep titles punchy (under 70 characters) and rationales crisp (1 short sentence).")
                appendLine("User Interests: ${interests.joinToString(", ").ifBlank { "Personal Growth, Productivity" }}")
                if (activeGoalTitles.isNotEmpty()) {
                    appendLine("Active Goals: ${activeGoalTitles.take(6).joinToString("; ")}")
                } else {
                    appendLine("Active Goals: None yet — suggest inspiring starter actions.")
                }
                appendLine("Current Daily Streak: $currentStreak days")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                dailySuggestionsModel.generateContent(prompt)
            }
            val jsonText = response.text
                ?: return Result.failure(IllegalStateException("AI returned empty daily suggestions."))

            val json = JSONObject(jsonText)
            val array = json.getJSONArray("suggestions")
            val suggestions = (0 until array.length()).mapNotNull { idx ->
                val obj = array.getJSONObject(idx)
                val title = obj.optString("title").trim()
                if (title.isBlank()) null
                else DailySuggestion(
                    suggestionId = UUID.randomUUID().toString().take(12),
                    title = title.take(140),
                    rationale = obj.optString("rationale").trim().take(240),
                    interest = obj.optString("interest").trim()
                        .ifBlank { interests.firstOrNull() ?: "Focus" }
                        .take(50),
                    estimatedMinutes = obj.optLong("estimatedMinutes", 20L).coerceIn(5L, 90L),
                    xpValue = obj.optLong("xpValue", 25L).coerceIn(15L, 50L),
                    accepted = false,
                    dismissed = false
                )
            }.take(4)

            if (suggestions.isEmpty()) {
                Result.failure(IllegalStateException("Could not build daily suggestions right now."))
            } else {
                Result.success(suggestions)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Daily suggestions timed out", e)
            Result.failure(IllegalStateException("Daily suggestions timed out after 60 seconds. Tap refresh to try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Daily suggestions failed", e)
            Result.failure(e)
        }
    }
}
