package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MomentumRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun todayDateKey(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date())
    }

    private fun yesterdayDateKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(cal.time)
    }

    // --- Real-time Observation Flows ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logListenerError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeGoals(userId: String): Flow<List<GoalPlan>> = flow {
        val path = "users/$userId/goals"
        emitAll(
            db.collection("users").document(userId).collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GoalPlan::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logListenerError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeDailySuggestions(userId: String, dateKey: String): Flow<List<DailySuggestion>> = flow {
        val path = "users/$userId/dailySuggestions/$dateKey"
        emitAll(
            db.collection("users").document(userId)
                .collection("dailySuggestions").document(dateKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) emptyList()
                    else snapshot.toObject(
                        DailySuggestionBatch::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.suggestions ?: emptyList()
                }
                .catch { error ->
                    logListenerError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereGreaterThanOrEqualTo("totalXp", 0)
                .orderBy("totalXp", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logListenerError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logListenerError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- Mutations (Always return Result<T>) ---

    suspend fun saveOnboardingProfile(
        displayName: String,
        photoUrl: String?,
        interests: List<String>,
        existingProfile: UserProfile?
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().ifBlank { "Momentum Member" }.take(60)
            val cleanInterests = sanitizeInterests(interests)
            val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            val primaryInterest = cleanInterests.firstOrNull().orEmpty()

            val userRef = db.collection("users").document(uid)
            val leaderboardRef = db.collection("leaderboard").document(uid)
            val batch = db.batch()

            if (existingProfile == null) {
                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "photoUrl" to cleanPhoto,
                    "interests" to cleanInterests,
                    "totalXp" to 0L,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "lastActiveDate" to "",
                    "completedStepsCount" to 0L,
                    "completedGoalsCount" to 0L,
                    "darkMode" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(userRef, userPayload)
            } else {
                val updatePayload = mapOf(
                    "displayName" to cleanName,
                    "photoUrl" to cleanPhoto,
                    "interests" to cleanInterests,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.update(userRef, updatePayload)
            }

            val lbPayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "photoUrl" to cleanPhoto,
                "primaryInterest" to primaryInterest,
                "totalXp" to (existingProfile?.totalXp ?: 0L),
                "currentStreak" to (existingProfile?.currentStreak ?: 0L),
                "completedStepsCount" to (existingProfile?.completedStepsCount ?: 0L),
                "completedGoalsCount" to (existingProfile?.completedGoalsCount ?: 0L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(leaderboardRef, lbPayload, SetOptions.merge())

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInterests(
        interests: List<String>,
        profile: UserProfile
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            val cleanInterests = sanitizeInterests(interests)
            val primaryInterest = cleanInterests.firstOrNull().orEmpty()

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "interests" to cleanInterests,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                batch.update(
                    lbRef,
                    mapOf(
                        "primaryInterest" to primaryInterest,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Momentum Member" }.take(60),
                    "photoUrl" to profile.photoUrl?.takeIf { it.isNotBlank() }?.take(500),
                    "primaryInterest" to primaryInterest,
                    "totalXp" to profile.totalXp.coerceAtLeast(0L),
                    "currentStreak" to profile.currentStreak.coerceAtLeast(0L),
                    "completedStepsCount" to profile.completedStepsCount.coerceAtLeast(0L),
                    "completedGoalsCount" to profile.completedGoalsCount.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(lbRef, lbPayload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDarkMode(darkMode: Boolean): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "darkMode" to darkMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun expireMissedStreak(): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val leaderboardRef = db.collection("leaderboard").document(uid)
            val today = todayDateKey()
            val yesterday = yesterdayDateKey()

            db.runTransaction { transaction ->
                val profile = transaction.get(userRef)
                    .toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("User profile no longer exists.")
                val leaderboardSnapshot = transaction.get(leaderboardRef)
                val activeStreak = currentStreakForDate(
                    currentStreak = profile.currentStreak,
                    lastActiveDate = profile.lastActiveDate,
                    today = today,
                    yesterday = yesterday
                )

                if (activeStreak != profile.currentStreak) {
                    transaction.update(
                        userRef,
                        mapOf(
                            "currentStreak" to activeStreak,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (leaderboardSnapshot.exists()) {
                        transaction.update(
                            leaderboardRef,
                            mapOf(
                                "currentStreak" to activeStreak,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGoal(
        title: String,
        description: String,
        interest: String,
        targetDate: String?,
        steps: List<GoalStep>
    ): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/goals"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Goal title cannot be empty." }
            val cleanInterest = interest.trim().ifBlank { "Personal" }.take(50)
            val cleanSteps = steps.filter { it.title.isNotBlank() }.take(40)
            val completedCount = cleanSteps.count { it.completed }.toLong()
            val totalCount = cleanSteps.size.toLong()
            val status = if (totalCount > 0 && completedCount == totalCount) {
                GoalStatus.COMPLETED.name
            } else {
                GoalStatus.ACTIVE.name
            }

            val docRef = db.collection("users").document(uid).collection("goals").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to description.trim().take(500),
                "interest" to cleanInterest,
                "targetDate" to targetDate?.trim()?.takeIf { it.isNotEmpty() }?.take(20),
                "steps" to cleanSteps.map { it.toFirestoreMap() },
                "completedSteps" to completedCount,
                "totalSteps" to totalCount,
                "status" to status,
                "goalBonusAwarded" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGoalSteps(
        goal: GoalPlan,
        updatedSteps: List<GoalStep>
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/goals/${goal.id}"
        return try {
            val uid = requireUserId()
            require(goal.id.isNotBlank()) { "Goal ID must not be blank." }
            val cleanSteps = updatedSteps.filter { it.title.isNotBlank() }.take(40)
            val completedCount = cleanSteps.count { it.completed }.toLong()
            val totalCount = cleanSteps.size.toLong()
            val status = if (totalCount > 0 && completedCount == totalCount) {
                GoalStatus.COMPLETED.name
            } else {
                GoalStatus.ACTIVE.name
            }

            val userRef = db.collection("users").document(uid)
            val goalRef = userRef.collection("goals").document(goal.id)
            val leaderboardRef = db.collection("leaderboard").document(uid)

            db.runTransaction { transaction ->
                val storedGoal = transaction.get(goalRef)
                    .toObject(GoalPlan::class.java)
                    ?: throw IllegalStateException("Goal no longer exists.")
                val profile = transaction.get(userRef)
                    .toObject(UserProfile::class.java)
                    ?: throw IllegalStateException("User profile no longer exists.")
                val leaderboardSnapshot = transaction.get(leaderboardRef)
                val delta = completedStepDelta(storedGoal.steps, cleanSteps)
                val totalXp = (profile.totalXp + delta.xp).coerceAtLeast(0L)
                val completedStepsCount =
                    (profile.completedStepsCount + delta.count).coerceAtLeast(0L)

                transaction.update(
                    goalRef,
                    mapOf(
                        "steps" to cleanSteps.map { it.toFirestoreMap() },
                        "completedSteps" to completedCount,
                        "totalSteps" to totalCount,
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(
                    userRef,
                    mapOf(
                        "totalXp" to totalXp,
                        "completedStepsCount" to completedStepsCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (leaderboardSnapshot.exists()) {
                    transaction.update(
                        leaderboardRef,
                        mapOf(
                            "totalXp" to totalXp,
                            "completedStepsCount" to completedStepsCount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/goals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Goal ID must not be blank." }
            db.collection("users").document(uid)
                .collection("goals").document(goalId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically toggles a subtask, computes step XP + daily streak bonus + goal completion bonus,
     * and updates GoalPlan, UserProfile, and LeaderboardEntry together.
     */
    suspend fun toggleStepCompletion(
        profile: UserProfile,
        goal: GoalPlan,
        stepId: String
    ): Result<StepCompletionReward> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/goals/${goal.id}"
        return try {
            val uid = requireUserId()
            require(goal.id.isNotBlank()) { "Goal ID must not be blank." }
            val targetIndex = goal.steps.indexOfFirst { it.stepId == stepId }
            require(targetIndex >= 0) { "Step not found in goal." }

            val targetStep = goal.steps[targetIndex]
            val nowCompleted = !targetStep.completed
            val updatedSteps = goal.steps.mapIndexed { idx, step ->
                if (idx == targetIndex) step.copy(completed = nowCompleted) else step
            }

            val completedCount = updatedSteps.count { it.completed }.toLong()
            val totalCount = updatedSteps.size.toLong()
            val goalNowComplete = totalCount > 0 && completedCount == totalCount
            val goalWasComplete = goal.goalStatus == GoalStatus.COMPLETED
            val newStatus = if (goalNowComplete) GoalStatus.COMPLETED.name else GoalStatus.ACTIVE.name

            val stepXpDelta = if (nowCompleted) targetStep.xpValue else -targetStep.xpValue
            var streakBonusXp = 0L
            var newStreak = profile.currentStreak
            var newLongestStreak = profile.longestStreak
            var newLastActiveDate = profile.lastActiveDate

            val today = todayDateKey()
            val yesterday = yesterdayDateKey()

            if (nowCompleted && profile.lastActiveDate != today) {
                newStreak = if (profile.lastActiveDate == yesterday) {
                    profile.currentStreak + 1L
                } else {
                    1L
                }
                if (newStreak > newLongestStreak) {
                    newLongestStreak = newStreak
                }
                newLastActiveDate = today
                streakBonusXp = (newStreak * 10L).coerceAtMost(100L)
            }

            var goalBonusXp = 0L
            var goalBonusAwarded = goal.goalBonusAwarded
            if (goalNowComplete && !goal.goalBonusAwarded) {
                goalBonusXp = 100L
                goalBonusAwarded = true
            }

            val totalDelta = stepXpDelta + streakBonusXp + goalBonusXp
            val newTotalXp = (profile.totalXp + totalDelta).coerceIn(0L, 10_000_000L)
            val stepCountDelta = if (nowCompleted) 1L else -1L
            val newCompletedStepsCount = (profile.completedStepsCount + stepCountDelta).coerceAtLeast(0L)
            val goalCountDelta = when {
                goalNowComplete && !goalWasComplete -> 1L
                !goalNowComplete && goalWasComplete -> -1L
                else -> 0L
            }
            val newCompletedGoalsCount = (profile.completedGoalsCount + goalCountDelta).coerceAtLeast(0L)

            val goalRef = db.collection("users").document(uid).collection("goals").document(goal.id)
            val userRef = db.collection("users").document(uid)
            val lbRef = db.collection("leaderboard").document(uid)
            val lbExists = lbRef.get().await().exists()

            val batch = db.batch()
            batch.update(
                goalRef,
                mapOf(
                    "steps" to updatedSteps.map { it.toFirestoreMap() },
                    "completedSteps" to completedCount,
                    "totalSteps" to totalCount,
                    "status" to newStatus,
                    "goalBonusAwarded" to goalBonusAwarded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "totalXp" to newTotalXp,
                    "currentStreak" to newStreak,
                    "longestStreak" to newLongestStreak,
                    "lastActiveDate" to newLastActiveDate,
                    "completedStepsCount" to newCompletedStepsCount,
                    "completedGoalsCount" to newCompletedGoalsCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (lbExists) {
                batch.update(
                    lbRef,
                    mapOf(
                        "totalXp" to newTotalXp,
                        "currentStreak" to newStreak,
                        "completedStepsCount" to newCompletedStepsCount,
                        "completedGoalsCount" to newCompletedGoalsCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName.ifBlank { "Momentum Member" }.take(60),
                    "photoUrl" to profile.photoUrl?.takeIf { it.isNotBlank() }?.take(500),
                    "primaryInterest" to profile.interests.firstOrNull().orEmpty().take(50),
                    "totalXp" to newTotalXp,
                    "currentStreak" to newStreak,
                    "completedStepsCount" to newCompletedStepsCount,
                    "completedGoalsCount" to newCompletedGoalsCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(lbRef, lbPayload)
            }

            batch.commit().await()
            Result.success(
                StepCompletionReward(
                    stepXpDelta = stepXpDelta,
                    streakBonusXp = streakBonusXp,
                    goalCompletionBonusXp = goalBonusXp,
                    newStreak = newStreak,
                    stepCompleted = nowCompleted
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDailySuggestions(
        dateKey: String,
        suggestions: List<DailySuggestion>
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/dailySuggestions/$dateKey"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("dailySuggestions").document(dateKey)
            val existing = docRef.get().await()
            val mapped = suggestions.take(10).map { it.toFirestoreMap() }

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "suggestions" to mapped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "suggestions" to mapped,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
