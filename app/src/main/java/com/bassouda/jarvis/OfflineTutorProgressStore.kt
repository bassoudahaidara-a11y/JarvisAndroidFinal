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
        val history: List<String>,
        val topicStats: Map<String, Pair<Int, Int>>
    )

    private const val KEY = "jarvis_tutor_progress_v1"

    @Synchronized
    fun load(context: Context): Stats {
        val raw = Store.get(context).getString(KEY, null)
        val json = try { if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw) } catch (_: Exception) { JSONObject() }
        val historyJson = json.optJSONArray("history") ?: JSONArray()
        val history = (0 until historyJson.length()).mapNotNull { historyJson.optString(it).takeIf(String::isNotBlank) }
        val topicJson = json.optJSONObject("topicStats") ?: JSONObject()
        val topicStats = mutableMapOf<String, Pair<Int, Int>>()
        topicJson.keys().forEach { topic ->
            val values = topicJson.optJSONObject(topic) ?: return@forEach
            topicStats[topic] = values.optInt("correct", 0).coerceAtLeast(0) to values.optInt("answered", 0).coerceAtLeast(0)
        }
        return Stats(
            correct = json.optInt("correct", 0).coerceAtLeast(0),
            answered = json.optInt("answered", 0).coerceAtLeast(0),
            bestStreak = json.optInt("bestStreak", 0).coerceAtLeast(0),
            currentStreak = json.optInt("currentStreak", 0).coerceAtLeast(0),
            lastTopic = json.optString("lastTopic", ""),
            history = history,
            topicStats = topicStats
        )
    }

    @Synchronized
    fun record(context: Context, topic: String, correct: Boolean): Stats {
        val old = load(context)
        val streak = if (correct) old.currentStreak + 1 else 0
        val history = (listOf((if (correct) "Réussi" else "À revoir") + " — " + topic) + old.history).take(50)
        val previousTopic = old.topicStats[topic] ?: (0 to 0)
        val topicStats = old.topicStats + (topic to ((previousTopic.first + if (correct) 1 else 0) to (previousTopic.second + 1)))
        val updated = Stats(
            correct = old.correct + if (correct) 1 else 0,
            answered = old.answered + 1,
            bestStreak = maxOf(old.bestStreak, streak),
            currentStreak = streak,
            lastTopic = topic,
            history = history,
            topicStats = topicStats
        )
        val array = JSONArray()
        updated.history.forEach { array.put(it) }
        val topics = JSONObject()
        updated.topicStats.forEach { (name, result) ->
            topics.put(name, JSONObject().apply {
                put("correct", result.first)
                put("answered", result.second)
            })
        }
        Store.get(context).edit().putString(KEY, JSONObject().apply {
            put("correct", updated.correct)
            put("answered", updated.answered)
            put("bestStreak", updated.bestStreak)
            put("currentStreak", updated.currentStreak)
            put("lastTopic", updated.lastTopic)
            put("history", array)
            put("topicStats", topics)
        }.toString()).apply()
        return updated
    }

    @Synchronized
    fun weakestTopic(context: Context): String? {
        val stats = load(context).topicStats
        return stats.entries.filter { it.value.second >= 2 }
            .minByOrNull { it.value.first.toDouble() / maxOf(1, it.value.second) }?.key
    }

    @Synchronized
    fun topicSummary(context: Context): List<String> {
        val stats = load(context)
        return stats.topicStats.entries.sortedBy {
            it.value.first.toDouble() / maxOf(1, it.value.second)
        }.map { (topic, result) ->
            val percent = (result.first * 100) / maxOf(1, result.second)
            "$topic : $percent % (${result.first}/${result.second})"
        }
    }

    @Synchronized
    fun clear(context: Context) {
        Store.get(context).edit().remove(KEY).apply()
    }
}
