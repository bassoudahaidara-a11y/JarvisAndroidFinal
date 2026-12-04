package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Mémoire de dialogue hors ligne.
 *
 * Elle conserve uniquement le dernier sujet linguistique reconnu (pas les messages
 * complets), afin de résoudre les relances courtes comme « pourquoi ? » ou
 * « donne un exemple » sans serveur ni modèle distant.
 */
object OfflineDialogueEngine {
    private val ignoredConcepts = setOf(
        "calculer", "resoudre", "demontrer", "justifier", "expliquer", "definir",
        "decrire", "comparer", "citer", "identifier", "analyser", "interpreter",
        "resumer", "cause", "consequence", "opposition", "condition", "but",
        "addition", "question", "reponse", "resultat", "donnee", "inconnue",
        "etape", "formule", "unite", "texte", "phrase", "probleme"
    )

    private fun norm(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace(Regex("[^a-z0-9' -]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Transforme uniquement les relances sans sujet explicite. */
    fun prepare(raw: String, previousTopic: String?): String {
        val topic = previousTopic?.trim()?.takeIf { it.isNotBlank() } ?: return raw
        val n = norm(raw).trim(' ', '.', '?', '!')
        val expanded = when {
            n.matches(Regex("(et )?pourquoi( cela| ca)?")) ->
                "Explique pourquoi $topic."
            n.matches(Regex("(et )?comment( cela| ca)?( marche| fonctionne)?")) ->
                "Explique comment fonctionne $topic."
            n.matches(Regex("(donne|donnez|montre|montrez) (moi )?(un )?exemple")) ||
                n == "un exemple" || n == "par exemple" ->
                "Donne un exemple de $topic."
            n.matches(Regex("(donne|donnez) (moi )?(la )?formule")) ||
                n == "sa formule" || n == "quelle formule" ->
                "Donne la formule de $topic."
            n.matches(Regex("(donne|donnez) (moi )?(la )?definition")) ||
                n == "sa definition" || n == "quelle est sa definition" ->
                "Donne la définition de $topic."
            n in setOf("continue", "continue stp", "developpe", "developpe davantage", "explique davantage", "explique plus") ->
                "Développe davantage la notion de $topic."
            n in setOf("a quoi ca sert", "a quoi cela sert", "son utilite", "quelle est son utilite") ->
                "À quoi sert $topic ?"
            else -> raw
        }
        return expanded
    }

    /** Choisit un sujet concret parmi les notions reconnues par le lexique local. */
    fun detectTopic(raw: String): String? {
        val concepts = try { FrenchEngine.understand(raw).concepts } catch (_: Exception) { emptySet() }
        return concepts.asSequence()
            .map { norm(it) }
            .filter { it.length >= 3 && it !in ignoredConcepts }
            .distinct()
            .sortedWith(compareByDescending<String> { it.length }.thenBy { it })
            .firstOrNull()
    }

    /** Mémorise le sujet seulement après une réponse connue, sans stocker le dialogue. */
    fun topicAfter(raw: String, answer: String, previousTopic: String?): String? {
        if (answer.isBlank() ||
            answer.startsWith("Je n'ai pas encore identifié", true) ||
            answer.startsWith("Je n'ai pas reconnu", true) ||
            answer.startsWith("Je ne sais pas", true)) return previousTopic
        return detectTopic(raw) ?: previousTopic
    }
}
