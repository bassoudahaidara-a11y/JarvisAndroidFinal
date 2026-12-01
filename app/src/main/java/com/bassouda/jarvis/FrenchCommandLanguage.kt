package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Traducteur de formulations françaises naturelles vers les commandes
 * déjà comprises par LocalBrain. Il ne déclenche aucune action lui-même.
 */
object FrenchCommandLanguage {
    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    private val politeStarts = listOf(
        Regex("^(?:est ce que )?tu peux(?: me)?\\s+"),
        Regex("^(?:est ce que )?tu pourrais(?: me)?\\s+"),
        Regex("^(?:peux tu|pourrais tu|voudrais tu)\\s+"),
        Regex("^(?:s'il te plait|s'il vous plait|stp|svp)[, ]+"),
        Regex("^(?:jarvis[, ]+)?(?:j'aimerais que tu|je voudrais que tu|je souhaite que tu|je veux que tu)(?: me)?\\s+")
    )

    private val verbForms = mapOf(
        "allumer" to "allume", "allumes" to "allume", "allumiez" to "allume",
        "eteindre" to "eteins", "eteignes" to "eteins", "eteignez" to "eteins", "eteint" to "eteins",
        "activer" to "active", "actives" to "active",
        "desactiver" to "desactive", "desactives" to "desactive",
        "augmenter" to "augmente", "augmentes" to "augmente",
        "diminuer" to "diminue", "diminues" to "diminue",
        "baisser" to "baisse", "baisses" to "baisse",
        "ouvrir" to "ouvre", "ouvres" to "ouvre",
        "fermer" to "ferme", "fermes" to "ferme",
        "donner" to "donne", "donnes" to "donne",
        "faire" to "fais", "fasses" to "fais",
        "calculer" to "calcule", "calcules" to "calcule",
        "expliquer" to "explique", "expliques" to "explique",
        "montrer" to "montre", "montres" to "montre",
        "chercher" to "cherche", "cherches" to "cherche",
        "trouver" to "trouve", "trouves" to "trouve",
        "lancer" to "lance", "lances" to "lance",
        "regler" to "regle", "regles" to "regle",
        "baisser" to "baisse", "baisse" to "baisse",
        "dire" to "dis", "dises" to "dis",
        "lire" to "lis", "lises" to "lis",
        "citer" to "cite", "cites" to "cite",
        "ajouter" to "ajoute", "ajoutes" to "ajoute",
        "supprimer" to "supprime", "supprimes" to "supprime",
        "mettre" to "mets", "mettes" to "mets",
        "prendre" to "prends", "prennes" to "prends"
    )

    /** Reconnaît plusieurs façons naturelles de demander l'heure, y compris les erreurs orales courantes. */
    fun isTimeQuestion(raw: String): Boolean {
        val s = norm(raw).replace("'", " ")
        return Regex("""\b(quelle|quel)\s+heure\b""").containsMatchIn(s) ||
            Regex("""\b(il|elle|on|ca|c)\s+(fait|est)\s+(quelle|quel)\s+heure\b""").containsMatchIn(s) ||
            Regex("""\bheure\s+(actuelle|qu il est|il est)\b""").containsMatchIn(s) ||
            Regex("""\b(tu as|t as|as tu|avez vous|vous avez)\s+l heure\b""").containsMatchIn(s) ||
            Regex("""\b(l heure qu il est|donne(?: moi)? l heure|dis(?: moi)? l heure|dire(?: moi)? l heure|c est quelle heure|quelle heure est ce)\b""").containsMatchIn(s)
    }

    /** Retourne une formulation simplifiée sans effacer une négation explicite. */
    fun toCommand(raw: String): String {
        var s = norm(raw)
        if (s.isBlank()) return raw

        // Retirer les marques de politesse uniquement au début ou à la fin.
        s = s.replace(Regex("[, ]+(s'il te plait|s'il vous plait|stp|svp)[.!?]*$"), "")
            .replace(Regex("^(bonjour|salut) jarvis[, ]+"), "")

        // Ne transformer que les demandes adressées à l'assistant.
        var stripped = false
        for (pattern in politeStarts) {
            val match = pattern.find(s)
            if (match != null) {
                s = s.substring(match.range.last + 1).trim()
                stripped = true
                break
            }
        }

        // « j'aimerais que tu allumes… » -> « allume… ».
        if (stripped) {
            val first = Regex("^([a-z]+)(?=\\s|$)").find(s)?.groupValues?.get(1)
            if (first != null) {
                val replacement = verbForms[first]
                if (replacement != null) s = replacement + s.drop(first.length)
            }
        }

        // Formulations très fréquentes, sans changer le sens de la demande.
        // Canonicaliser les demandes d'heure avant le traitement local.
        if (isTimeQuestion(s)) s = "quelle heure est il"

        s = s.replace(Regex("^dis moi quelle heure il est$"), "quelle heure est il")
            .replace(Regex("^dis moi l'heure$"), "quelle heure est il")
            .replace(Regex("^on est quel jour\\??$"), "quel jour sommes nous")
            .replace(Regex("^quelle est la date d'aujourd'hui\\??$"), "quelle date")
            .replace(Regex("^fais moi le calcul de\\s+"), "calcule ")
            .replace(Regex("^fais moi un calcul de\\s+"), "calcule ")
            .replace(Regex("^combien font\\s+"), "calcule ")
            .replace(Regex("^combien fait\\s+"), "calcule ")
            .replace(Regex("^donne moi l'heure\\??$"), "quelle heure est il")
            .replace(Regex("^(?:donne moi|donne|dis moi) la date(?: d.?aujourd.?hui)?\\??$"), "quelle date")
            .replace(Regex("^quelle date sommes nous\\??$"), "quelle date")
            .replace(Regex("^nous sommes quel jour\\??$"), "quel jour sommes nous")

        return s
    }
}
