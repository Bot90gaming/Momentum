package com.example.data

internal fun sanitizeInterests(
    raw: List<String>,
    max: Int = 15,
    maxLen: Int = 50
): List<String> = raw
    .map { it.trim().take(maxLen) }
    .filter { it.isNotEmpty() }
    .distinct()
    .take(max)
