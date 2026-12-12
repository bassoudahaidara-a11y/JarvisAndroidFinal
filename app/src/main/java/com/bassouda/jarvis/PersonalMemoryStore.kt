package com.bassouda.jarvis

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Mémoire personnelle explicite de Bassouda.
 * Les données ne sont enregistrées que sur demande claire de l'utilisateur et sont chiffrées
 * au repos avec une clé conservée par Android Keystore.
 */
class PersonalMemoryStore(context: Context) {
    private val preferences = EncryptedSharedPreferences.create(
        context.applicationContext,
        FILE_NAME,
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    data class Entry(val id: String, val text: String, val category: String, val createdAt: Long)

    @Synchronized
    fun remember(text: String, category: String = "note"): Boolean {
        val value = text.trim().take(MAX_TEXT_LENGTH)
        if (value.isBlank()) return false
        val items = read()
        val normalized = value.lowercase()
        if (items.any { it.optString("text").trim().lowercase() == normalized }) return false
        if (items.length() >= MAX_ENTRIES) items.remove(0)
        items.put(JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("text", value)
            .put("category", category.take(24))
            .put("created_at", System.currentTimeMillis()))
        preferences.edit().putString(KEY_ENTRIES, items.toString()).commit()
    }

    @Synchronized
    fun entries(): List<Entry> {
        val items = read()
        return (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val value = item.optString("text").trim()
            if (value.isBlank()) null else Entry(
                item.optString("id"), value, item.optString("category", "note"), item.optLong("created_at")
            )
        }
    }

    @Synchronized
    fun forget(query: String): Int {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return 0
        val items = read()
        val kept = JSONArray()
        var removed = 0
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("text").lowercase().contains(needle)) removed++ else kept.put(item)
        }
        if (removed > 0) preferences.edit().putString(KEY_ENTRIES, kept.toString()).commit()
        return removed
    }

    @Synchronized
    fun clear(): Boolean = preferences.edit().remove(KEY_ENTRIES).commit()

    private fun read(): JSONArray {
        val raw = preferences.getString(KEY_ENTRIES, null)
        return if (raw.isNullOrBlank()) JSONArray() else JSONArray(raw)
    }

    companion object {
        private const val FILE_NAME = "personal_memory_secure"
        private const val KEY_ENTRIES = "entries"
        private const val MAX_ENTRIES = 100
        private const val MAX_TEXT_LENGTH = 500
    }
}
