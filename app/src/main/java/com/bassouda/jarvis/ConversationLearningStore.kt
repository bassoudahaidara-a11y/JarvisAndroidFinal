package com.bassouda.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Archive locale des échanges, quel que soit le moteur, avec extraction prudente de notions. */
class ConversationLearningStore(context: Context) {
    private val appContext = context.applicationContext
    private val file: File get() = File(appContext.filesDir, "learning/pending.jsonl")

    data class Stats(
        val total: Int, val groq: Int, val offline: Int, val analyzed: Int,
        val reviewed: Int, val approved: Int, val rejected: Int, val trained: Int,
        val duplicates: Int, val conceptCandidates: Int, val validatedConcepts: Int
    ) {
        val pending: Int get() = (total - reviewed).coerceAtLeast(0)
    }

    @Synchronized
    fun record(question: String, response: String, mode: String = "groq"): Boolean {
        val q = question.trim()
        val a = response.trim()
        if (q.isEmpty() || a.isEmpty()) return false
        val directory = file.parentFile ?: throw IllegalStateException("Dossier d'apprentissage indisponible.")
        if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("Impossible de créer le dossier d'apprentissage.")

        val digest = fingerprint(q, a)
        val duplicate = readItems().any { it.optString("fingerprint") == digest }
        val analysis = analyze(q, a)
        val concepts = extractConcepts(q, a, analysis.first)
        val item = JSONObject()
            .put("instruction", q)
            .put("response", a)
            .put("source_id", "conversation-" + UUID.randomUUID().toString())
            .put("created_at", System.currentTimeMillis())
            .put("mode", if (mode == "groq") "groq" else "offline")
            .put("source", "user_conversation")
            .put("license", "pending-human-review")
            .put("verified", false)
            .put("review_status", "pending")
            .put("training_status", "not_trained")
            .put("subject", analysis.first)
            .put("topic", analysis.first)
            .put("analysis_status", "complete")
            .put("analysis_flags", analysis.second)
            .put("concepts", concepts)
            .put("concept_status", if (concepts.length() > 0) "pending" else "no_concept_detected")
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
            groq = items.count { it.optString("mode", "groq") == "groq" },
            offline = items.count { it.optString("mode") == "offline" },
            analyzed = items.count { it.optString("analysis_status") == "complete" },
            reviewed = items.count { it.optString("review_status", "pending") == "approved" || it.optString("review_status") == "rejected" },
            approved = items.count { it.optString("review_status") == "approved" && it.optBoolean("verified", false) },
            rejected = items.count { it.optString("review_status") == "rejected" },
            trained = items.count { it.optString("training_status") == "trained" },
            duplicates = items.count { it.optBoolean("duplicate", false) },
            conceptCandidates = items.sumOf { it.optJSONArray("concepts")?.length() ?: 0 },
            validatedConcepts = items.filter { it.optString("review_status") == "approved" && it.optBoolean("verified", false) }
                .sumOf { it.optJSONArray("concepts")?.length() ?: 0 }
        )
    }

    /** Nombre de notions distinctes relues et validées, par domaine. */
    @Synchronized
    fun validatedConceptsBySubject(): Map<String, Int> {
        val unique = linkedMapOf<String, MutableSet<String>>()
        for (item in readItems()) {
            if (item.optString("review_status") != "approved" || !item.optBoolean("verified", false)) continue
            val subject = item.optString("subject", "général")
            val terms = unique.getOrPut(subject) { linkedSetOf() }
            val concepts = item.optJSONArray("concepts") ?: continue
            for (i in 0 until concepts.length()) {
                val term = concepts.optJSONObject(i)?.optString("term")?.trim()?.lowercase().orEmpty()
                if (term.isNotBlank()) terms.add(term)
            }
        }
        return unique.mapValues { it.value.size }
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
        target.put("concept_status", when {
            !approve -> "rejected"
            (target.optJSONArray("concepts")?.length() ?: 0) > 0 -> "approved"
            else -> "no_concept_detected"
        })
        target.put("reviewed_at", System.currentTimeMillis())
        rewrite(items)
        return true
    }

    @Synchronized
    fun exportJsonl(): String = if (file.isFile) file.readText(Charsets.UTF_8) else ""

    @Synchronized
    fun exportValidatedConceptsJsonl(): String {
        val lines = ArrayList<String>()
        for (item in readItems()) {
            if (item.optString("review_status") != "approved" || !item.optBoolean("verified", false)) continue
            val concepts = item.optJSONArray("concepts") ?: continue
            for (i in 0 until concepts.length()) {
                val concept = concepts.optJSONObject(i) ?: continue
                val term = concept.optString("term").trim()
                val explanation = concept.optString("explanation").trim()
                if (term.isBlank() || explanation.isBlank()) continue
                lines.add(JSONObject()
                    .put("instruction", "Explique la notion de $term avec tes propres mots et donne son sens général.")
                    .put("response", explanation)
                    .put("source_id", item.optString("source_id"))
                    .put("license", item.optString("license", "pending-human-review"))
                    .put("verified", true)
                    .put("subject", item.optString("subject", "general"))
                    .put("topic", term)
                    .toString())
            }
        }
        return lines.joinToString(separator = "\n", postfix = if (lines.isEmpty()) "" else "\n")
    }

    fun pendingFile(): File = file

    private fun readItems(): MutableList<JSONObject> {
        if (!file.isFile) return mutableListOf()
        val items = file.readLines(Charsets.UTF_8).mapNotNull { line ->
            if (line.isBlank()) null else try { JSONObject(line) } catch (_: Exception) { null }
        }.toMutableList()
        var migrated = false
        for (item in items) {
            if (!item.has("mode")) { item.put("mode", "groq"); migrated = true }
            if (!item.has("concepts")) {
                item.put("concepts", extractConcepts(item.optString("instruction"), item.optString("response"), item.optString("subject", "général")))
                migrated = true
            }
            if (!item.has("concept_status")) {
                item.put("concept_status", if ((item.optJSONArray("concepts")?.length() ?: 0) > 0) "pending" else "no_concept_detected")
                migrated = true
            }
            if (item.optString("analysis_status") != "complete") {
                val analysis = analyze(item.optString("instruction"), item.optString("response"))
                item.put("subject", analysis.first)
                    .put("topic", analysis.first)
                    .put("analysis_status", "complete")
                    .put("analysis_flags", analysis.second)
                if (!item.has("review_status")) item.put("review_status", if (item.optBoolean("verified", false)) "approved" else "pending")
                if (!item.has("training_status")) item.put("training_status", "not_trained")
                if (!item.has("source")) item.put("source", "user_conversation")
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

    private fun extractConcepts(question: String, response: String, subject: String): JSONArray {
        val out = JSONArray()
        val seen = linkedSetOf<String>()
        val prompt = Regex("""(?iu)(?:que signifie|que veut dire|définition de|definition de|définis|definis|c'est quoi|c est quoi|explique(?:-moi| moi)?(?: le sens de| la notion de| le concept de)?|donne la définition de|donne la definition de)\s+(?:le |la |l'|un |une )?(.+?)[?!.]*$""")
            .find(question.trim())?.groupValues?.getOrNull(1)?.trim()?.trimEnd('?', '.', '!')
        if (!prompt.isNullOrBlank() && response.trim().length >= 25) {
            val term = prompt.split(Regex("""\s+(?:en|avec|dans|par)\s+"""), limit = 2).first().trim().take(70)
            if (term.isNotBlank()) {
                seen.add(term.lowercase())
                out.put(JSONObject().put("term", term).put("explanation", response.trim().take(900)).put("subject", subject))
            }
        }

        // Repère aussi les définitions formulées spontanément dans la réponse.
        val definition = Regex("""(?iu)(?:^|[.!?]\s*)(?:le |la |les |un |une |l')?([\p{L}][\p{L}' -]{1,42}?)\s+(?:est|désigne|signifie|correspond à|se définit comme)\s+([^.!?]{20,260})""")
        for (match in definition.findAll(response)) {
            if (out.length() >= 6) break
            val term = match.groupValues[1].trim().trim(',', ':', ';')
            val explanation = match.groupValues[2].trim()
            val key = term.lowercase()
            if (term.length < 2 || key in seen || explanation.length < 20) continue
            seen.add(key)
            out.put(JSONObject().put("term", term.take(70))
                .put("explanation", explanation.take(500))
                .put("subject", subject))
        }
        return out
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
