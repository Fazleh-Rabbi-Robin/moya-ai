package com.robin.moya.data.memory

import com.robin.moya.domain.interfaces.HistoryStore
import com.robin.moya.domain.interfaces.MemoryResult
import com.robin.moya.domain.interfaces.MemoryStore
import com.robin.moya.domain.interfaces.TextSlot
import com.robin.moya.domain.models.ChatMessage
import com.robin.moya.domain.models.MemoryEntry
import com.robin.moya.domain.models.Sender
import com.robin.moya.domain.usecases.MemoryRules
import org.json.JSONArray
import org.json.JSONObject

/** Memory kept as a small JSON list in the app's private storage (never backed up, never uploaded). */
class JsonMemoryStore(private val slot: TextSlot) : MemoryStore {

    override fun all(): List<MemoryEntry> = try {
        val arr = JSONArray(slot.read().ifBlank { "[]" })
        (0 until arr.length()).mapNotNull {
            val o = arr.optJSONObject(it) ?: return@mapNotNull null
            val text = o.optString("text")
            if (text.isBlank()) null else MemoryEntry(o.optLong("id"), text)
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<MemoryEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("text", it.text)) }
        slot.write(arr.toString())
    }

    override fun add(text: String): MemoryResult {
        val clean = MemoryRules.clean(text) ?: return MemoryResult.Rejected
        val list = all()
        if (list.any { MemoryRules.same(it.text, clean) }) return MemoryResult.Duplicate
        if (list.size >= MemoryRules.MAX_ENTRIES) return MemoryResult.Full
        val entry = MemoryEntry((list.maxOfOrNull { it.id } ?: 0L) + 1L, clean)
        save(list + entry)
        return MemoryResult.Saved(entry)
    }

    override fun update(id: Long, text: String): MemoryResult {
        val clean = MemoryRules.clean(text) ?: return MemoryResult.Rejected
        val list = all()
        val old = list.firstOrNull { it.id == id } ?: return MemoryResult.Rejected
        if (list.any { it.id != id && MemoryRules.same(it.text, clean) }) return MemoryResult.Duplicate
        val updated = old.copy(text = clean)
        save(list.map { if (it.id == id) updated else it })
        return MemoryResult.Saved(updated)
    }

    override fun delete(id: Long) = save(all().filterNot { it.id == id })

    override fun clear() = save(emptyList())

    override fun forgetMatching(query: String): Int {
        val q = query.trim().lowercase()
        if (q.length < 2) return 0
        val list = all()
        val keep = list.filterNot { it.text.lowercase().contains(q) }
        if (keep.size != list.size) save(keep)
        return list.size - keep.size
    }
}

class JsonHistoryStore(private val slot: TextSlot, private val max: Int = 40) : HistoryStore {

    override fun load(): List<ChatMessage> = try {
        val arr = JSONArray(slot.read().ifBlank { "[]" })
        (0 until arr.length()).mapNotNull {
            val o = arr.optJSONObject(it) ?: return@mapNotNull null
            val sender = Sender.entries.firstOrNull { s -> s.name == o.optString("s") } ?: return@mapNotNull null
            val text = o.optString("t")
            if (text.isBlank()) null else ChatMessage(sender, text)
        }
    } catch (e: Exception) {
        emptyList()
    }

    override fun save(messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.takeLast(max).forEach { arr.put(JSONObject().put("s", it.sender.name).put("t", it.text)) }
        slot.write(arr.toString())
    }
}
