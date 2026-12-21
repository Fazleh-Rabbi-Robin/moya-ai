package com.robin.moya.domain.usecases

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMatcherTest {
    private val contacts = listOf(
        Contact("Robin Ahmed", "01711"),
        Contact("Rahim", "01822"),
        Contact("রহিম উদ্দিন", "01933"),
        Contact("Mom", "01544"),
        Contact("মা", "01655"),
        Contact("Karim Khan", "01366"),
    )

    @Test fun exactFirstName() {
        val m = ContactMatcher.match("Mom", contacts)
        assertEquals(ContactMatch.Found(Contact("Mom", "01544")), m)
    }

    @Test fun banglaSpellingFindsLatinContact() {
        val m = ContactMatcher.match("রবিন", contacts)
        assertEquals(ContactMatch.Found(Contact("Robin Ahmed", "01711")), m)
    }

    @Test fun latinQueryFindsBanglaContact() {
        val m = ContactMatcher.match("Karim", contacts)
        assertEquals(ContactMatch.Found(Contact("Karim Khan", "01366")), m)
    }

    @Test fun exactSpellingBeatsSoundAlike() {
        val m = ContactMatcher.match("Rahim", contacts)
        assertEquals(ContactMatch.Found(Contact("Rahim", "01822")), m)
    }

    @Test fun sameFirstNameTwoContactsIsAmbiguous() {
        val two = listOf(Contact("Robin Ahmed", "1"), Contact("Robin Khan", "2"), Contact("Mom", "3"))
        val m = ContactMatcher.match("Robin", two)
        assertTrue(m is ContactMatch.Ambiguous)
        assertEquals(setOf("Robin Ahmed", "Robin Khan"), (m as ContactMatch.Ambiguous).names.toSet())
    }

    @Test fun fullNameBreaksTheTie() {
        val m = ContactMatcher.match("Robin Ahmed", contacts)
        assertEquals(ContactMatch.Found(Contact("Robin Ahmed", "01711")), m)
    }

    @Test fun unknownNameIsNotFound() {
        assertEquals(ContactMatch.NotFound, ContactMatcher.match("Zubayer", contacts))
        assertEquals(ContactMatch.NotFound, ContactMatcher.match("", contacts))
    }

    @Test fun phoneticKeys() {
        assertEquals(Phonetic.skeleton("Robin"), Phonetic.skeleton("রবিন"))
        assertEquals(Phonetic.skeleton("Rahim"), Phonetic.skeleton("রহিম"))
    }
}
