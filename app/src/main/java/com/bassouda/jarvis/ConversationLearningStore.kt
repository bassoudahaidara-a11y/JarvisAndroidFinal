package com.bassouda.jarvis

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Stockage local des échanges Groq destinés à être relus avant tout entraînement.
 * Les exemples sont volontairement marqués non vérifiés et en attente de validation.
 */
class ConversationLearningStore(context: Context) {
    private val appContext = context.applicationContext

    @Synchronized
    fun record(question: String, response: String): Boolean {
        val q = question.trim()
        val a = response.trim()
        if (q.isEmpty() || a.isEmpty()) return false

        val directory = File(appContext.filesDir, "learning")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Impossible de créer le dossier d'apprentissage.")
        }

        val item = JSONObject()
            .put("instruction", q)
            .put("response", a)
            .put("source_id", "groq-exchange-" + System.currentTimeMillis())
            .put("license", "pending-human-review")
            .put("verified", false)
            .put("subject", "unclassified")
            .put("level", "unknown")
            .put("topic", "unclassified")

        File(directory, "pending.jsonl").appendText(item.toString() + "\n", Charsets.UTF_8)
        return true
    }

    fun pendingFile(): File = File(appContext.filesDir, "learning/pending.jsonl")
}
