package com.bassouda.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Statistiques persistantes du tuteur, conservées dans le stockage chiffré de Jarvis. */
object OfflineTutorProgressStore {
    data class Stats(
        val correct: Int,
        val answered: Int,
        val bestStreak: Int,
        val currentStreak: Int,
        val lastTopic: String,
        val history: List<String>
    )

    private const val KEY = "jarvis_tutor_progress_v1"

    @Synchronized
    fun load(context: Context): Stats {
        val raw = Store.get(context).getString(KEY, null)
        val json = try { if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val historyJson = json.optJSONArray("history") ?: JSONArray()
        val history = (0 until historyJson.length()).mapNotNull { historyJson.optString(it).takeIf(String::isNotBlank) }
        return Stats(
            correct = json.optInt("correct", 0).coerceAtLeast(0),
            answered = json.optInt("answered", 0).coerceAtLeast(0),
            bestStreak = json.optInt("bestStreak", 0).coerceAtLeast(0),
            currentStreak = json.optInt("currentStreak", 0).coerceAtLeast(0),
            lastTopic = json.optString("lastTopic", ""),
            history = history
        )
    }

    @Synchronized
    fun record(context: Context, topic: String, correct: Boolean): Stats {
        val old = load(context)
        val streak = if (correct) old.currentStreak + 1 else 0
        val history = (listOf((if (correct) "Réussi" else "À revoir") + " — " + topic) + old.history).take(50)
        val updated = Stats(
            correct = old.correct + if (correct) 1 else 0,
            answered = old.answered + 1,
            bestStreak = maxOf(old.bestStreak, streak),
            currentStreak = streak,
            lastTopic = topic,
            history = history
        )
        val array = JSONArray()
        updated.history.forEach { array.put(it) }
        Store.get(context).edit().putString(KEY, JSONObject().apply {
            put("correct", updated.correct)
            put("answered", updated.answered)
            put("bestStreak", updated.bestStreak)
            put("currentStreak", updated.currentStreak)
            put("lastTopic", updated.lastTopic)
            put("history", array)
        }.toString()).apply()
        return updated
    }

    @Synchronized
    fun clear(context: Context) {
        Store.get(context).edit().remove(KEY).apply()
    }
}
