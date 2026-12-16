package com.example.data

internal data class CompletedStepDelta(
    val xp: Long,
    val count: Long
)

internal fun completedStepDelta(
    oldSteps: List<GoalStep>,
    newSteps: List<GoalStep>
): CompletedStepDelta {
    val oldCompleted = oldSteps.filter { it.completed }.associateBy { it.stepId }
    val newCompleted = newSteps.filter { it.completed }.associateBy { it.stepId }

    return CompletedStepDelta(
        xp = newCompleted.values.sumOf { it.xpValue } -
            oldCompleted.values.sumOf { it.xpValue },
        count = newCompleted.size.toLong() - oldCompleted.size.toLong()
    )
}
