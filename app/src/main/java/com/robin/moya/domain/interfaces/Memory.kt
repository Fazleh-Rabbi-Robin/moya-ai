package com.robin.moya.domain.interfaces

import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.MemoryEntry

/** Tiny key-value text slot, so storage logic can be tested without Android. */
interface TextSlot {
    fun read(): String
    fun write(value: String)
}

sealed interface MemoryResult {
    data class Saved(val entry: MemoryEntry) : MemoryResult
    data object Duplicate : MemoryResult
    data object Rejected : MemoryResult
    data object Full : MemoryResult
}

/** What Moya remembers. The person can always view, edit and delete everything here. */
interface MemoryStore {
    fun all(): List<MemoryEntry>
    fun add(text: String): MemoryResult
    fun update(id: Long, text: String): MemoryResult
    fun delete(id: Long)
    fun clear()

    /** Deletes every entry containing [query]; returns how many were removed. */
    fun forgetMatching(query: String): Int
}

object NoMemory : MemoryStore {
    override fun all() = emptyList<MemoryEntry>()
    override fun add(text: String): MemoryResult = MemoryResult.Rejected
    override fun update(id: Long, text: String): MemoryResult = MemoryResult.Rejected
    override fun delete(id: Long) {}
    override fun clear() {}
    override fun forgetMatching(query: String) = 0
}

/** Recent conversation kept on the phone so it survives a restart. */
interface HistoryStore {
    fun load(): List<ChatMessage>
    fun save(messages: List<ChatMessage>)
}

object NoHistory : HistoryStore {
    override fun load() = emptyList<ChatMessage>()
    override fun save(messages: List<ChatMessage>) {}
}
