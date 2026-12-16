package com.example.data

internal fun currentStreakForDate(
    currentStreak: Long,
    lastActiveDate: String,
    today: String,
    yesterday: String
): Long = if (lastActiveDate == today || lastActiveDate == yesterday) {
    currentStreak.coerceAtLeast(0L)
} else {
    0L
}
