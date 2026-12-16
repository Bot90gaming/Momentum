package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailySuggestion
import com.example.data.GoalPlan
import com.example.data.GoalStatus
import com.example.data.GoalStep
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.ArchitecturalCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.InvertedHeroCard
import com.example.ui.components.MetricPill
import com.example.ui.components.MomentumProgressRing
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PriorityStepItem(
    val goal: GoalPlan,
    val step: GoalStep
)

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun TodayScreen(
    profile: UserProfile,
    goalsState: UiState<List<GoalPlan>>,
    suggestionsState: UiState<List<DailySuggestion>>,
    aiSuggestionsLoading: Boolean,
    aiSuggestionsError: String?,
    onEnsureSuggestions: (UserProfile, List<DailySuggestion>) -> Unit,
    onRefreshSuggestions: () -> Unit,
    onAcceptSuggestionAsGoal: (DailySuggestion) -> Unit,
    onAttachSuggestionToGoal: (DailySuggestion, GoalPlan) -> Unit,
    onDismissSuggestion: (String) -> Unit,
    onToggleStep: (GoalPlan, String) -> Unit,
    onOpenGoal: (String) -> Unit,
    onCreateGoalClick: () -> Unit
) {
    val goals = (goalsState as? UiState.Success)?.data ?: emptyList()
    val suggestions = (suggestionsState as? UiState.Success)?.data ?: emptyList()
    val activeSuggestions = remember(suggestions) {
        suggestions.filter { !it.dismissed && !it.accepted }
    }
    val activeGoals = remember(goals) {
        goals.filter { it.goalStatus == GoalStatus.ACTIVE }
    }

    LaunchedEffect(profile.interests, suggestionsState) {
        if (suggestionsState is UiState.Success) {
            onEnsureSuggestions(profile, suggestionsState.data)
        }
    }

    var suggestionToAttach by remember { mutableStateOf<DailySuggestion?>(null) }

    val totalStepsAcrossGoals = remember(goals) { goals.sumOf { it.totalSteps } }
    val completedStepsAcrossGoals = remember(goals) { goals.sumOf { it.completedSteps } }
    val overallProgress = if (totalStepsAcrossGoals > 0L) {
        completedStepsAcrossGoals.toFloat() / totalStepsAcrossGoals.toFloat()
    } else 0f

    val prioritySteps = remember(goals) {
        goals.filter { it.goalStatus == GoalStatus.ACTIVE }
            .flatMap { goal ->
                goal.steps.filter { !it.completed }.take(2).map { step ->
                    PriorityStepItem(goal, step)
                }
            }
    }

    val formattedDate = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.US).format(Date()).uppercase()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Greeting Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Hello, ${profile.displayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onCreateGoalClick,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("today_new_goal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_new_goal))
                    }
                }
            }

            // 2. Inverted Architectural Hero Momentum Card
            item(key = "hero") {
                InvertedHeroCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "LEVEL ${profile.level} · MOMENTUM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f)
                            )
                            Text(
                                text = "${profile.totalXp} XP",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.inverseOnSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MetricPill(
                                    text = "${profile.currentStreak}d Streak",
                                    icon = Icons.Outlined.LocalFireDepartment,
                                    containerColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                                )
                                MetricPill(
                                    text = "${profile.completedStepsCount} Steps",
                                    icon = Icons.Rounded.Bolt,
                                    containerColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                                )
                            }
                            Text(
                                text = "${250L - profile.xpInCurrentLevel} XP to Level ${profile.level + 1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.72f)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        MomentumProgressRing(
                            progress = overallProgress,
                            size = 86.dp,
                            strokeWidth = 7.dp
                        )
                    }
                }
            }

            // 3. Personalized Daily AI Suggestions Section
            item(key = "suggestions_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.today_suggestions_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(
                        onClick = onRefreshSuggestions,
                        enabled = !aiSuggestionsLoading,
                        modifier = Modifier.testTag("refresh_suggestions_button")
                    ) {
                        if (aiSuggestionsLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh suggestions",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_refresh))
                    }
                }
            }

            if (aiSuggestionsError != null) {
                item(key = "suggestions_error") {
                    ErrorBannerCard(
                        message = aiSuggestionsError,
                        onRetry = onRefreshSuggestions
                    )
                }
            }

            if (aiSuggestionsLoading && activeSuggestions.isEmpty()) {
                item(key = "suggestions_loading") {
                    ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Column {
                                Text(
                                    text = "Crafting your daily suggestions…",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Personalizing picks around ${profile.interests.take(3).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (activeSuggestions.isEmpty() && aiSuggestionsError == null) {
                item(key = "suggestions_empty") {
                    ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "You're all caught up on today's AI picks.",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap Refresh anytime for fresh personalized actions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(activeSuggestions, key = { "sug_${it.suggestionId}" }) { suggestion ->
                    Box(modifier = Modifier.animateItem()) {
                        DailySuggestionCard(
                            suggestion = suggestion,
                            hasActiveGoals = activeGoals.isNotEmpty(),
                            onStartGoal = { onAcceptSuggestionAsGoal(suggestion) },
                            onAttachToGoal = { suggestionToAttach = suggestion },
                            onDismiss = { onDismissSuggestion(suggestion.suggestionId) }
                        )
                    }
                }
            }

            // 4. Today's Priority Steps
            item(key = "priority_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.today_priority_steps_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${prioritySteps.size} QUEUED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (goalsState) {
                is UiState.Loading -> {
                    item(key = "goals_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "goals_error") {
                        ErrorBannerCard(message = goalsState.message)
                    }
                }
                is UiState.Success -> {
                    if (prioritySteps.isEmpty()) {
                        item(key = "priority_empty") {
                            ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No pending steps right now",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Create a goal with AI breakdown or accept a daily suggestion above to start earning XP.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onCreateGoalClick,
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("empty_today_create_goal_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create Goal with AI")
                                }
                            }
                        }
                    } else {
                        items(
                            items = prioritySteps,
                            key = { "step_${it.goal.id}_${it.step.stepId}" }
                        ) { item ->
                            Box(modifier = Modifier.animateItem()) {
                                PriorityStepCard(
                                    goal = item.goal,
                                    step = item.step,
                                    onToggle = { onToggleStep(item.goal, item.step.stepId) },
                                    onOpenGoal = { onOpenGoal(item.goal.id) }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Dialog to attach an AI suggestion to an existing active goal
    suggestionToAttach?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { suggestionToAttach = null },
            title = { Text("Add Step to Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose which active plan should receive \"${suggestion.title}\":",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    activeGoals.forEach { goal ->
                        ArchitecturalCard(
                            onClick = {
                                onAttachSuggestionToGoal(suggestion, goal)
                                suggestionToAttach = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${goal.interest} · ${goal.completedSteps}/${goal.totalSteps} steps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { suggestionToAttach = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DailySuggestionCard(
    suggestion: DailySuggestion,
    hasActiveGoals: Boolean,
    onStartGoal: () -> Unit,
    onAttachToGoal: () -> Unit,
    onDismiss: () -> Unit
) {
    ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricPill(text = suggestion.interest.uppercase())
                MetricPill(
                    text = "${suggestion.estimatedMinutes}m",
                    icon = Icons.Outlined.Schedule
                )
                MetricPill(
                    text = "+${suggestion.xpValue} XP",
                    icon = Icons.Rounded.Bolt
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss suggestion",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = suggestion.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (suggestion.rationale.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = suggestion.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onStartGoal,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("suggestion_start_goal_${suggestion.suggestionId}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start Goal", style = MaterialTheme.typography.labelLarge)
            }

            if (hasActiveGoals) {
                OutlinedButton(
                    onClick = onAttachToGoal,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("suggestion_add_step_${suggestion.suggestionId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddTask,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Step")
                }
            }
        }
    }
}

@Composable
private fun PriorityStepCard(
    goal: GoalPlan,
    step: GoalStep,
    onToggle: () -> Unit,
    onOpenGoal: () -> Unit
) {
    ArchitecturalCard(
        onClick = onOpenGoal,
        modifier = Modifier.fillMaxWidth()
    ) {
        val durationMillis = step.estimatedMinutes.coerceIn(1L, 240L) * 60_000L
        var timerDeadlineMillis by rememberSaveable(goal.id, step.stepId, durationMillis) {
            mutableLongStateOf(0L)
        }
        val isStarted = timerDeadlineMillis > 0L
        var remainingMillis by remember(timerDeadlineMillis, durationMillis) {
            mutableLongStateOf(
                if (isStarted) {
                    (timerDeadlineMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                } else {
                    durationMillis
                }
            )
        }

        LaunchedEffect(timerDeadlineMillis) {
            if (!isStarted) {
                remainingMillis = durationMillis
                return@LaunchedEffect
            }
            while (true) {
                val remaining = timerDeadlineMillis - System.currentTimeMillis()
                remainingMillis = remaining.coerceAtLeast(0L)
                if (remaining <= 0L) break
                delay(1_000L)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = {
                        if (isStarted) {
                            timerDeadlineMillis = 0L
                            onToggle()
                        } else {
                            timerDeadlineMillis = System.currentTimeMillis() + durationMillis
                        }
                    },
                    enabled = !step.completed,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    modifier = Modifier
                        .width(100.dp)
                        .testTag(
                            if (isStarted) "today_step_complete_${step.stepId}"
                            else "today_step_start_${step.stepId}"
                        )
                ) {
                    Text(
                        text = if (isStarted) "Complete Step" else "Start Step",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
                if (isStarted) {
                    val remainingSeconds = remainingMillis / 1_000L
                    val remainingMinutes = remainingSeconds / 60L
                    val timerLabel = if (remainingMinutes >= 60L) {
                        "%d:%02d:%02d".format(
                            Locale.US,
                            remainingMinutes / 60L,
                            remainingMinutes % 60L,
                            remainingSeconds % 60L
                        )
                    } else {
                        "%02d:%02d".format(Locale.US, remainingMinutes, remainingSeconds % 60L)
                    }
                    MomentumProgressRing(
                        progress = (remainingMillis.toFloat() / durationMillis).coerceIn(0f, 1f),
                        size = 52.dp,
                        strokeWidth = 4.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        centerLabel = timerLabel,
                        modifier = Modifier.testTag("today_step_timer_${step.stepId}")
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (step.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "· ${step.estimatedMinutes}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            MetricPill(
                text = "+${step.xpValue} XP",
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
