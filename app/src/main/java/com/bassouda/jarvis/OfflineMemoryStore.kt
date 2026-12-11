package com.bassouda.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Mémoire personnelle locale de Jarvis.
 * Les données sont conservées dans Store, qui utilise EncryptedSharedPreferences.
 * Rien n'est envoyé au serveur Groq ni à un service distant.
 */
object OfflineMemoryStore {
    data class Memory(
        val id: Long,
        val text: String,
        val category: String,
        val createdAt: Long,
        val updatedAt: Long
    )

    private const val PREF_KEY = "jarvis_personal_memory_v1"
    private const val MAX_ITEMS = 300
    private const val MAX_TEXT = 500

    private fun readAll(context: Context): MutableList<Memory> {
        val raw = Store.get(context).getString(PREF_KEY, "[]") ?: "[]"
        val array = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val result = mutableListOf<Memory>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val text = item.optString("text").trim()
            if (text.isBlank()) continue
            val created = item.optLong("createdAt", System.currentTimeMillis())
            result.add(Memory(
                item.optLong("id", created + i),
                text.take(MAX_TEXT),
                item.optString("category", "Général").ifBlank { "Général" },
                created,
                item.optLong("updatedAt", created)
            ))
        }
        return result.sortedByDescending { it.updatedAt }.toMutableList()
    }

    private fun writeAll(context: Context, memories: List<Memory>) {
        val array = JSONArray()
        memories.take(MAX_ITEMS).forEach { memory ->
            array.put(JSONObject().apply {
                put("id", memory.id)
                put("text", memory.text)
                put("category", memory.category)
                put("createdAt", memory.createdAt)
                put("updatedAt", memory.updatedAt)
            })
        }
        Store.get(context).edit().putString(PREF_KEY, array.toString()).apply()
    }

    @Synchronized
    fun add(context: Context, text: String, category: String = "Général"): Memory? {
        val clean = text.trim().replace(Regex("\\s+"), " ").take(MAX_TEXT)
        if (clean.length < 3) return null
        val items = readAll(context)
        val duplicate = items.firstOrNull { it.text.equals(clean, ignoreCase = true) }
        val now = System.currentTimeMillis()
        val saved = if (duplicate != null) {
            duplicate.copy(category = category, updatedAt = now)
        } else {
            Memory(maxOf(now, (items.maxOfOrNull { it.id } ?: 0L) + 1L), clean, category.ifBlank { "Général" }, now, now)
        }
        items.removeAll { it.id == saved.id }
        items.add(0, saved)
        writeAll(context, items)
        return saved
    }

    @Synchronized
    fun all(context: Context, limit: Int = 30): List<Memory> =
        readAll(context).take(limit.coerceIn(1, MAX_ITEMS))

    @Synchronized
    fun search(context: Context, query: String, limit: Int = 20): List<Memory> {
        val terms = normalize(query).split(" ").filter { it.length >= 2 }
        if (terms.isEmpty()) return emptyList()
        return readAll(context).filter { memory ->
            val haystack = normalize(memory.text + " " + memory.category)
            terms.any { haystack.contains(it) }
        }.take(limit.coerceIn(1, MAX_ITEMS))
    }

    @Synchronized
    fun update(context: Context, id: Long, newText: String): Memory? {
        val clean = newText.trim().replace(Regex("\\s+"), " ").take(MAX_TEXT)
        if (clean.length < 3) return null
        val items = readAll(context)
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val old = items[index]
        val duplicate = items.firstOrNull { it.id != id && it.text.equals(clean, ignoreCase = true) }
        if (duplicate != null) return null
        val updated = old.copy(text = clean, updatedAt = System.currentTimeMillis())
        items[index] = updated
        writeAll(context, items)
        return updated
    }

    @Synchronized
    fun delete(context: Context, id: Long): Boolean {
        val items = readAll(context)
        val changed = items.removeAll { it.id == id }
        if (changed) writeAll(context, items)
        return changed
    }

    @Synchronized
    fun deleteMatching(context: Context, query: String): Int {
        val terms = normalize(query).split(" ").filter { it.length >= 2 }
        if (terms.isEmpty()) return 0
        val items = readAll(context)
        val oldSize = items.size
        items.removeAll { memory ->
            val haystack = normalize(memory.text + " " + memory.category)
            terms.all { haystack.contains(it) }
        }
        val removed = oldSize - items.size
        if (removed > 0) writeAll(context, items)
        return removed
    }

    @Synchronized
    fun clear(context: Context) {
        Store.get(context).edit().remove(PREF_KEY).apply()
    }

    @Synchronized
    fun count(context: Context): Int = readAll(context).size

    private fun normalize(value: String): String =
        java.text.Normalizer.normalize(value.lowercase(java.util.Locale.FRENCH), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace("’", "'")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
