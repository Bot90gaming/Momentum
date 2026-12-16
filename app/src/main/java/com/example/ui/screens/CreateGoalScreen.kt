package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiBreakdownUiState
import com.example.data.GoalStep
import com.example.data.InterestCatalog
import com.example.ui.components.ArchitecturalCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.MetricPill

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CreateGoalScreen(
    userInterests: List<String>,
    aiBreakdownState: AiBreakdownUiState,
    isSaving: Boolean,
    onRequestAiBreakdown: (title: String, interest: String, notes: String) -> Unit,
    onClearAiState: () -> Unit,
    onSaveGoal: (title: String, description: String, interest: String, steps: List<GoalStep>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = {
        onClearAiState()
        onBack()
    })

    val availableInterests = remember(userInterests) {
        (userInterests + InterestCatalog.presets).distinct()
    }

    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedInterest by remember(availableInterests) {
        mutableStateOf(availableInterests.firstOrNull() ?: "Personal")
    }
    val editableSteps = remember { mutableStateListOf<GoalStep>() }

    // Sync AI-generated steps into the editable list whenever Gemini completes a breakdown
    LaunchedEffect(aiBreakdownState) {
        if (aiBreakdownState is AiBreakdownUiState.Success) {
            editableSteps.clear()
            editableSteps.addAll(aiBreakdownState.steps)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "New Goal Plan",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onClearAiState()
                            onBack()
                        },
                        modifier = Modifier.testTag("create_goal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "goal_inputs") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            label = { Text("What do you want to achieve?") },
                            placeholder = { Text("e.g., Run a 10K race, Build an Android portfolio app") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("goal_title_input"),
                            shape = MaterialTheme.shapes.medium
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(400) },
                            label = { Text("Context, timeline, or constraints (optional)") },
                            placeholder = { Text("e.g., 30 minutes per weekday, beginner level") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("goal_notes_input"),
                            shape = MaterialTheme.shapes.medium
                        )

                        Text(
                            text = "INTEREST CATEGORY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableInterests.take(10).forEach { interest ->
                                val isSelected = selectedInterest == interest
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedInterest = interest },
                                    label = { Text(interest) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    )
                                )
                            }
                        }
                    }
                }

                // AI Breakdown Trigger
                item(key = "ai_trigger") {
                    ArchitecturalCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AI Task Breakdown",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Generate manageable steps with time & XP estimates—then edit freely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = { onRequestAiBreakdown(title, selectedInterest, notes) },
                            enabled = title.isNotBlank() && aiBreakdownState !is AiBreakdownUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_breakdown_button"),
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            if (aiBreakdownState is AiBreakdownUiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Breaking down with AI…")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (editableSteps.isEmpty()) {
                                        stringResource(R.string.action_ai_breakdown)
                                    } else {
                                        stringResource(R.string.action_regenerate)
                                    }
                                )
                            }
                        }
                    }
                }

                if (aiBreakdownState is AiBreakdownUiState.Error) {
                    item(key = "ai_error") {
                        ErrorBannerCard(
                            message = aiBreakdownState.message,
                            onRetry = { onRequestAiBreakdown(title, selectedInterest, notes) }
                        )
                    }
                }

                // Editable Subtasks Header
                item(key = "steps_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "EDITABLE STEPS (${editableSteps.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Total potential: +${editableSteps.sumOf { it.xpValue } + 100L} XP (incl. completion bonus)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                editableSteps.add(
                                    GoalStep(
                                        title = "",
                                        estimatedMinutes = 20L,
                                        xpValue = 20L
                                    )
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag("add_manual_step_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_add_step))
                        }
                    }
                }

                itemsIndexed(editableSteps, key = { _, step -> step.stepId }) { index, step ->
                    Box(modifier = Modifier.animateItem()) {
                        EditableStepDraftCard(
                            index = index,
                            totalCount = editableSteps.size,
                            step = step,
                            onUpdate = { updated -> editableSteps[index] = updated },
                            onMoveUp = {
                                if (index > 0) {
                                    val item = editableSteps.removeAt(index)
                                    editableSteps.add(index - 1, item)
                                }
                            },
                            onMoveDown = {
                                if (index < editableSteps.lastIndex) {
                                    val item = editableSteps.removeAt(index)
                                    editableSteps.add(index + 1, item)
                                }
                            },
                            onDelete = { editableSteps.removeAt(index) }
                        )
                    }
                }

                item(key = "save_button") {
                    val validSteps = editableSteps.filter { it.title.isNotBlank() }
                    Button(
                        onClick = {
                            val finalSteps = if (validSteps.isNotEmpty()) validSteps else listOf(
                                GoalStep(
                                    title = "Take the first step toward ${title.trim()}",
                                    estimatedMinutes = 20L,
                                    xpValue = 25L
                                )
                            )
                            onSaveGoal(title.trim(), notes.trim(), selectedInterest, finalSteps)
                        },
                        enabled = title.isNotBlank() && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_goal_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.action_save_goal),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun EditableStepDraftCard(
    index: Int,
    totalCount: Int,
    step: GoalStep,
    onUpdate: (GoalStep) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    ArchitecturalCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricPill(text = "STEP ${String.format("%02d", index + 1)}")
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = index > 0,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Move step up",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = index < totalCount - 1,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Move step down",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove step",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = step.title,
            onValueChange = { onUpdate(step.copy(title = it.take(140))) },
            placeholder = { Text("Describe this actionable step") },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Effort:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf(15L to 15L, 30L to 25L, 45L to 35L, 60L to 50L).forEach { (mins, xp) ->
                val active = step.estimatedMinutes == mins
                FilterChip(
                    selected = active,
                    onClick = { onUpdate(step.copy(estimatedMinutes = mins, xpValue = xp)) },
                    label = { Text("${mins}m · +${xp}XP", style = MaterialTheme.typography.labelSmall) },
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    }
}
