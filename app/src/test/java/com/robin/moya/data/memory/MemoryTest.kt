package com.robin.moya.data.memory

import com.robin.moya.domain.interfaces.MemoryResult
import com.robin.moya.domain.interfaces.TextSlot
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.usecases.MemoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class Slot : TextSlot {
    var v = ""
    override fun read() = v
    override fun write(value: String) { v = value }
}

class MemoryTest {
    private val slot = Slot()
    private val store = JsonMemoryStore(slot)

    @Test fun addsListsAndPersists() {
        assertTrue(store.add("Robin আমার client") is MemoryResult.Saved)
        assertTrue(store.add("short reply পছন্দ") is MemoryResult.Saved)
        assertEquals(listOf("Robin আমার client", "short reply পছন্দ"), JsonMemoryStore(slot).all().map { it.text })
    }

    @Test fun duplicatesAreSkipped() {
        store.add("Robin is a client")
        assertEquals(MemoryResult.Duplicate, store.add("  robin IS a client "))
        assertEquals(1, store.all().size)
    }

    @Test fun updateDeleteClear() {
        val id = (store.add("a one") as MemoryResult.Saved).entry.id
        store.add("b two")
        assertTrue(store.update(id, "a changed") is MemoryResult.Saved)
        assertEquals("a changed", store.all().first().text)
        store.delete(id)
        assertEquals(listOf("b two"), store.all().map { it.text })
        store.clear()
        assertTrue(store.all().isEmpty())
    }

    @Test fun forgetMatchingRemovesOnlyMatches() {
        store.add("Robin is a client")
        store.add("likes short replies")
        assertEquals(1, store.forgetMatching("robin"))
        assertEquals(listOf("likes short replies"), store.all().map { it.text })
        assertEquals(0, store.forgetMatching("x"))
    }

    @Test fun secretsAndJunkAreRejected() {
        assertNull(MemoryRules.clean("my password is hunter2"))
        assertNull(MemoryRules.clean("আমার পিন ১২৩৪"))
        assertNull(MemoryRules.clean("bank account 123456789012"))
        assertNull(MemoryRules.clean("OTP 4455"))
        assertNull(MemoryRules.clean("   "))
        assertNull(MemoryRules.clean("x".repeat(201)))
        assertEquals(MemoryResult.Rejected, store.add("my pin: 1234"))
        assertTrue(store.all().isEmpty())
    }

    @Test fun corruptedStorageGivesEmptyList() {
        slot.v = "not json"
        assertTrue(store.all().isEmpty())
        assertTrue(store.add("fine now") is MemoryResult.Saved)
    }

    @Test fun historyRoundTripsAndIsCapped() {
        val h = JsonHistoryStore(Slot(), max = 3)
        h.save((1..5).map { ChatMessage(if (it % 2 == 0) Sender.Assistant else Sender.User, "m$it") })
        assertEquals(listOf("m3", "m4", "m5"), h.load().map { it.text })
        assertEquals(Sender.User, h.load().first().sender)
    }
}
