package com.vera.open.data.memory

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class MemoryNote(
    val id: String,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class MemorySnapshot(
    val notes: List<MemoryNote> = emptyList(),
    val lastGreetingDate: String = ""
)

/**
 * Local persistent voice memory store (facts, preferences, reminders)
 * kept strictly on-device so Vera remembers context across conversations.
 */
class VeraMemoryStore(context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file = File(context.filesDir, "vera_memory_v1.json")

    @Volatile
    private var cache: MemorySnapshot = load()

    fun listNotes(): List<MemoryNote> = cache.notes

    fun addNote(text: String): MemoryNote {
        val clean = text.trim()
        val note = MemoryNote(id = "mem_${System.currentTimeMillis()}", text = clean)
        cache = cache.copy(notes = (listOf(note) + cache.notes).take(60))
        save()
        return note
    }

    fun forgetMatching(query: String): Int {
        val q = query.trim().lowercase()
        val before = cache.notes.size
        val kept = if (q == "all" || q == "everything" || q == "எல்லாம்") {
            emptyList()
        } else {
            cache.notes.filterNot { it.text.lowercase().contains(q) }
        }
        cache = cache.copy(notes = kept)
        save()
        return before - kept.size
    }

    fun buildPromptSummary(limit: Int = 8): String {
        val notes = cache.notes.take(limit)
        if (notes.isEmpty()) return "None saved yet."
        return notes.joinToString("; ") { it.text }
    }

    fun shouldGreetToday(todayKey: String): Boolean = cache.lastGreetingDate != todayKey

    fun markGreetedToday(todayKey: String) {
        cache = cache.copy(lastGreetingDate = todayKey)
        save()
    }

    private fun load(): MemorySnapshot = runCatching {
        if (file.exists()) json.decodeFromString<MemorySnapshot>(file.readText()) else MemorySnapshot()
    }.getOrDefault(MemorySnapshot())

    private fun save() {
        runCatching { file.writeText(json.encodeToString(cache)) }
    }
}
