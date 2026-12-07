package com.bassouda.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Archive locale des réponses finales de Groq, analysées avant toute validation. */
class ConversationLearningStore(context: Context) {
    private val appContext = context.applicationContext
    private val file: File get() = File(appContext.filesDir, "learning/pending.jsonl")

    data class Stats(
        val total: Int, val analyzed: Int, val reviewed: Int,
        val approved: Int, val rejected: Int, val trained: Int, val duplicates: Int
    ) {
        val pending: Int get() = (total - reviewed).coerceAtLeast(0)
    }

    @Synchronized
    fun record(question: String, response: String): Boolean {
        val q = question.trim()
        val a = response.trim()
        if (q.isEmpty() || a.isEmpty()) return false
        val directory = file.parentFile ?: throw IllegalStateException("Dossier d'apprentissage indisponible.")
        if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("Impossible de créer le dossier d'apprentissage.")

        val digest = fingerprint(q, a)
        val duplicate = readItems().any { it.optString("fingerprint") == digest }
        val analysis = analyze(q, a)
        val item = JSONObject()
            .put("instruction", q)
            .put("response", a)
            .put("source_id", "groq-exchange-" + UUID.randomUUID().toString())
            .put("created_at", System.currentTimeMillis())
            .put("source", "groq_final_answer")
            .put("license", "pending-human-review")
            .put("verified", false)
            .put("review_status", "pending")
            .put("training_status", "not_trained")
            .put("subject", analysis.first)
            .put("topic", analysis.first)
            .put("analysis_status", "complete")
            .put("analysis_flags", analysis.second)
            .put("duplicate", duplicate)
            .put("fingerprint", digest)
        file.appendText(item.toString() + "\n", Charsets.UTF_8)
        return true
    }

    @Synchronized
    fun stats(): Stats {
        val items = readItems()
        return Stats(
            total = items.size,
            analyzed = items.count { it.optString("analysis_status") == "complete" },
            reviewed = items.count { it.optString("review_status", "pending") == "approved" || it.optString("review_status") == "rejected" },
            approved = items.count { it.optString("review_status") == "approved" && it.optBoolean("verified", false) },
            rejected = items.count { it.optString("review_status") == "rejected" },
            trained = items.count { it.optString("training_status") == "trained" },
            duplicates = items.count { it.optBoolean("duplicate", false) }
        )
    }

    @Synchronized
    fun nextPending(): JSONObject? = readItems().firstOrNull {
        it.optString("review_status", "pending") == "pending"
    }

    @Synchronized
    fun review(sourceId: String, approve: Boolean): Boolean {
        val items = readItems()
        val target = items.firstOrNull { it.optString("source_id") == sourceId } ?: return false
        target.put("verified", approve)
        target.put("review_status", if (approve) "approved" else "rejected")
        target.put("reviewed_at", System.currentTimeMillis())
        rewrite(items)
        return true
    }

    @Synchronized
    fun exportJsonl(): String = if (file.isFile) file.readText(Charsets.UTF_8) else ""

    fun pendingFile(): File = file

    private fun readItems(): MutableList<JSONObject> {
        if (!file.isFile) return mutableListOf()
        val items = file.readLines(Charsets.UTF_8).mapNotNull { line ->
            if (line.isBlank()) null else try { JSONObject(line) } catch (_: Exception) { null }
        }.toMutableList()
        var migrated = false
        for (item in items) {
            if (item.optString("analysis_status") != "complete") {
                val analysis = analyze(item.optString("instruction"), item.optString("response"))
                item.put("subject", analysis.first)
                    .put("topic", analysis.first)
                    .put("analysis_status", "complete")
                    .put("analysis_flags", analysis.second)
                if (!item.has("review_status")) item.put("review_status", if (item.optBoolean("verified", false)) "approved" else "pending")
                if (!item.has("training_status")) item.put("training_status", "not_trained")
                if (!item.has("source")) item.put("source", "groq_final_answer")
                migrated = true
            }
        }
        if (migrated) rewrite(items)
        return items
    }

    private fun rewrite(items: List<JSONObject>) {
        val directory = file.parentFile ?: throw IllegalStateException("Dossier d'apprentissage indisponible.")
        val temp = File(directory, "pending.jsonl.tmp")
        temp.writeText(items.joinToString(separator = "\n", postfix = if (items.isEmpty()) "" else "\n") { it.toString() }, Charsets.UTF_8)
        if (file.exists() && !file.delete()) throw IllegalStateException("Impossible de mettre à jour les données.")
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    private fun fingerprint(question: String, response: String): String {
        val raw = (question.lowercase().trim() + "\u0000" + response.lowercase().trim()).toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { "%02x".format(it) }
    }

    private fun analyze(question: String, response: String): Pair<String, JSONArray> {
        val text = (question + " " + response).lowercase()
        val subject = when {
            listOf("équation", "fonction", "limite", "math", "calcul", "fraction", "polynôme", "géométrie").any { it in text } -> "mathématiques"
            listOf("force", "vitesse", "accélération", "newton", "électricité", "gravité", "physique", "énergie").any { it in text } -> "physique"
            listOf("molécule", "atome", "réaction", "chimie", "molaire", "masse molaire", "formule brute").any { it in text } -> "chimie"
            listOf("cellule", "plante", "biologie", "organisme", "stomate", "osmose", "être vivant").any { it in text } -> "biologie"
            listOf("anglais", "français", "grammaire", "traduction", "vocabulaire", "bambara", "bamanankan").any { it in text } -> "langues"
            listOf("code", "python", "kotlin", "android", "informatique", "robot", "programmation").any { it in text } -> "informatique"
            else -> "général"
        }
        val flags = JSONArray()
        if (response.length < 80) flags.put("réponse_courte_à_revoir")
        if (response.length > 7000) flags.put("réponse_longue")
        if (response.contains(96.toChar().toString().repeat(3))) flags.put("contient_du_code")
        if (listOf("je ne peux pas", "je ne sais pas", "erreur", "impossible").any { it in response.lowercase() }) flags.put("réponse_à_vérifier")
        if (question.length > 3000) flags.put("question_très_longue")
        return subject to flags
    }
}
