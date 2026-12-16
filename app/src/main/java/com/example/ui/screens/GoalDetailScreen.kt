package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.GoalPlan
import com.example.data.GoalStatus
import com.example.data.GoalStep
import com.example.ui.components.ArchitecturalCard
import com.example.ui.components.InvertedHeroCard
import com.example.ui.components.MetricPill
import com.example.ui.components.MomentumProgressRing

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GoalDetailScreen(
    goal: GoalPlan,
    splittingStepId: String?,
    onToggleStep: (String) -> Unit,
    onUpdateSteps: (List<GoalStep>) -> Unit,
    onSplitStepWithAi: (GoalStep) -> Unit,
    onDeleteGoal: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddStepDialog by remember { mutableStateOf(false) }
    var editingStep by remember { mutableStateOf<GoalStep?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Goal Plan", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("goal_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("goal_detail_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete goal"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "goal_hero") {
                    InvertedHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MetricPill(
                                    text = goal.interest.uppercase(),
                                    containerColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                                )
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.inverseOnSurface
                                )
                                if (goal.description.isNotBlank()) {
                                    Text(
                                        text = goal.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.78f)
                                    )
                                }
                                Text(
                                    text = if (goal.goalStatus == GoalStatus.COMPLETED) {
                                        "All ${goal.totalSteps} steps completed (+100 XP bonus)"
                                    } else {
                                        "${goal.completedSteps} of ${goal.totalSteps} steps completed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.72f)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            MomentumProgressRing(
                                progress = goal.progressFraction,
                                size = 80.dp,
                                strokeWidth = 6.dp
                            )
                        }
                    }
                }

                item(key = "steps_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ACTION STEPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { showAddStepDialog = true },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("goal_detail_add_step_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Step")
                        }
                    }
                }

                items(goal.steps, key = { it.stepId }) { step ->
                    val isSplitting = splittingStepId == step.stepId
                    ArchitecturalCard(modifier = Modifier.fillMaxWidth().animateItem()) {
                    val stepIconTint by animateColorAsState(
                        targetValue = if (step.completed) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(180),
                        label = "step_icon_tint"
                    )
                    val stepTextColor by animateColorAsState(
                        targetValue = if (step.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        animationSpec = tween(180),
                        label = "step_text_color"
                    )
                    Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { onToggleStep(step.stepId) }
                                    .testTag("detail_step_toggle_${step.stepId}"),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = step.completed,
                                    transitionSpec = {
                                        fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                                    },
                                    label = "step_completion_icon"
                                ) { completed ->
                                    Icon(
                                        imageVector = if (completed) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Rounded.RadioButtonUnchecked
                                        },
                                        contentDescription = if (completed) "Mark incomplete" else "Complete step",
                                        tint = stepIconTint,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        textDecoration = if (step.completed) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = stepTextColor
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MetricPill(
                                        text = "${step.estimatedMinutes}m",
                                        icon = Icons.Outlined.Schedule
                                    )
                                    MetricPill(
                                        text = "+${step.xpValue} XP",
                                        icon = Icons.Rounded.Bolt
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!step.completed && goal.steps.size < 36) {
                                        TextButton(
                                            onClick = { onSplitStepWithAi(step) },
                                            enabled = splittingStepId == null,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("split_step_ai_${step.stepId}")
                                        ) {
                                            if (isSplitting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Splitting…", style = MaterialTheme.typography.labelSmall)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("AI Sub-steps", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    TextButton(
                                        onClick = { editingStep = step },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(
                                        onClick = {
                                            onUpdateSteps(goal.steps.filterNot { it.stepId == step.stepId })
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Goal?") },
            text = { Text("This removes \"${goal.title}\" and its steps. Previously earned XP remains on your profile.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteGoal()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddStepDialog) {
        StepEditDialog(
            title = "Add Step",
            initialStep = GoalStep(title = "", estimatedMinutes = 20L, xpValue = 20L),
            onDismiss = { showAddStepDialog = false },
            onSave = { newStep ->
                showAddStepDialog = false
                onUpdateSteps(goal.steps + newStep)
            }
        )
    }

    editingStep?.let { step ->
        StepEditDialog(
            title = "Edit Step",
            initialStep = step,
            onDismiss = { editingStep = null },
            onSave = { updated ->
                editingStep = null
                onUpdateSteps(goal.steps.map { if (it.stepId == updated.stepId) updated else it })
            }
        )
    }
}

@Composable
private fun StepEditDialog(
    title: String,
    initialStep: GoalStep,
    onDismiss: () -> Unit,
    onSave: (GoalStep) -> Unit
) {
    var stepTitle by remember(initialStep) { mutableStateOf(initialStep.title) }
    var minutes by remember(initialStep) { mutableStateOf(initialStep.estimatedMinutes) }
    var xp by remember(initialStep) { mutableStateOf(initialStep.xpValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = stepTitle,
                    onValueChange = { stepTitle = it.take(140) },
                    label = { Text("Step description") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Effort & XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15L to 15L, 30L to 25L, 45L to 35L).forEach { (m, x) ->
                        FilterChip(
                            selected = minutes == m,
                            onClick = { minutes = m; xp = x },
                            label = { Text("${m}m · ${x}XP", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialStep.copy(
                            title = stepTitle.trim(),
                            estimatedMinutes = minutes,
                            xpValue = xp
                        )
                    )
                },
                enabled = stepTitle.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
