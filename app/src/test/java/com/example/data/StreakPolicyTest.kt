package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakPolicyTest {
    @Test
    fun keepsStreakForActivityToday() {
        assertEquals(4L, currentStreakForDate(4L, "2026-12-16", "2026-12-16", "2026-12-15"))
    }

    @Test
    fun keepsStreakDuringTheDayAfterLastActivity() {
        assertEquals(4L, currentStreakForDate(4L, "2026-12-15", "2026-12-16", "2026-12-15"))
    }

    @Test
    fun expiresStreakAfterMissingAFullDay() {
        assertEquals(0L, currentStreakForDate(4L, "2026-12-14", "2026-12-16", "2026-12-15"))
    }
}
