package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CompletedStepDeltaTest {
    @Test
    fun removingCompletedStepReversesXpAndCount() {
        val oldSteps = listOf(GoalStep(stepId = "done", xpValue = 20L, completed = true))

        assertEquals(
            CompletedStepDelta(-20L, -1L),
            completedStepDelta(oldSteps, emptyList())
        )
    }

    @Test
    fun uncompletingStepReversesXpAndCount() {
        val oldSteps = listOf(GoalStep(stepId = "step", xpValue = 20L, completed = true))
        val newSteps = listOf(GoalStep(stepId = "step", xpValue = 20L, completed = false))

        assertEquals(
            CompletedStepDelta(-20L, -1L),
            completedStepDelta(oldSteps, newSteps)
        )
    }

    @Test
    fun changingXpOnCompletedStepChangesOnlyXpDelta() {
        val oldSteps = listOf(GoalStep(stepId = "step", xpValue = 20L, completed = true))
        val newSteps = listOf(GoalStep(stepId = "step", xpValue = 30L, completed = true))

        assertEquals(
            CompletedStepDelta(10L, 0L),
            completedStepDelta(oldSteps, newSteps)
        )
    }

    @Test
    fun addingCompletedStepAddsXpAndCount() {
        val newSteps = listOf(GoalStep(stepId = "done", xpValue = 20L, completed = true))

        assertEquals(
            CompletedStepDelta(20L, 1L),
            completedStepDelta(emptyList(), newSteps)
        )
    }
}
