package com.robin.moya.services.wake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeMatcherTest {
    private val words = WakeMatcher.DEFAULT_WORDS

    @Test fun exactNameMatches() {
        assertTrue(WakeMatcher.matches("raya", words))
        assertTrue(WakeMatcher.matches("hey Raya open whatsapp", words))
        assertTrue(WakeMatcher.matches("Moya", words))
    }

    @Test fun similarSoundingWordsMatch() {
        assertTrue(WakeMatcher.matches("riya", words))
        assertTrue(WakeMatcher.matches("rhea", words))
        assertTrue(WakeMatcher.matches("raja", words)) // one letter off a 4-letter name
    }

    @Test fun splitNameMatches() {
        assertTrue(WakeMatcher.matches("ra ya", words))
        assertTrue(WakeMatcher.matches("mo ya open", words))
    }

    @Test fun unrelatedSpeechDoesNotMatch() {
        assertFalse(WakeMatcher.matches("open the door please", words))
        assertFalse(WakeMatcher.matches("", words))
        assertFalse(WakeMatcher.matches("what time is it", words))
    }

    @Test fun customWordsWork() {
        val custom = WakeMatcher.parseWords("Moya, রায়া ,x, Raya")
        assertEquals(listOf("moya", "রায়া", "raya"), custom)
        assertTrue(WakeMatcher.matches("hello moya", custom))
        assertFalse(WakeMatcher.matches("riya", custom.filter { it != "raya" && it != "moya" }))
    }

    @Test fun noWordsNeverMatches() = assertFalse(WakeMatcher.matches("raya", emptyList()))

    @Test fun editDistance() {
        assertEquals(0, WakeMatcher.editDistance("raya", "raya"))
        assertEquals(1, WakeMatcher.editDistance("raya", "raja"))
        assertEquals(2, WakeMatcher.editDistance("raya", "roja"))
    }
}
