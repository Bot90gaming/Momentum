package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class InterestSanitizerTest {
    @Test
    fun emptyInputReturnsEmptyList() {
        assertEquals(emptyList<String>(), sanitizeInterests(emptyList()))
    }

    @Test
    fun whitespaceOnlyInputReturnsEmptyList() {
        assertEquals(emptyList<String>(), sanitizeInterests(listOf(" ", "\t", "\n")))
    }

    @Test
    fun trimsAndDeduplicatesInterests() {
        assertEquals(
            listOf("reading"),
            sanitizeInterests(listOf(" reading ", "reading"))
        )
    }

    @Test
    fun capsResultsAtFifteen() {
        val interests = (1..20).map { "interest $it" }

        assertEquals(interests.take(15), sanitizeInterests(interests))
    }

    @Test
    fun truncatesEachInterestToFiftyCharacters() {
        val longInterest = "a".repeat(60)

        assertEquals("a".repeat(50), sanitizeInterests(listOf(longInterest)).single())
    }

    @Test
    fun mixedBlanksAndValidInterestsKeepsOnlyValidValues() {
        assertEquals(
            listOf("reading", "hiking"),
            sanitizeInterests(listOf("", "  ", "reading", "\thiking\n"))
        )
    }

    @Test
    fun preservesCaseSensitivity() {
        assertEquals(
            listOf("Reading", "reading"),
            sanitizeInterests(listOf("Reading", "reading"))
        )
    }
}
