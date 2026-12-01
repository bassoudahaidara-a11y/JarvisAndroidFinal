package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Correcteur pédagogique hors ligne.
 *
 * Il applique uniquement des corrections déterministes et relativement sûres.
 * Il ne prétend pas remplacer un correcteur contextuel complet : les homophones
 * ambigus (a/à, son/sont, ces/ses, etc.) ne sont pas corrigés sans contexte.
 */
object FrenchWritingCoach {
    private data class Rule(val pattern: Regex, val replacement: String, val explanation: String)

    private fun norm(value: String): String =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'’')
            .replace(Regex("\\s+"), " ")
            .trim()

    private val rules = listOf(
        Rule(Regex("""\\b(sa|ça|ca)\\s+va\\b""", RegexOption.IGNORE_CASE), "ça va",
            "« Ça » désigne cela ; « sa » est un déterminant possessif."),
        Rule(Regex("""\\bcomme\\s+m[eê]me\\b""", RegexOption.IGNORE_CASE), "quand même",
            "L'expression correcte est « quand même »."),
        Rule(Regex("""\\bau\\s+jour\\s+d['’]aujourd['’]hui\\b""", RegexOption.IGNORE_CASE), "aujourd'hui",
            "« Aujourd'hui » suffit ; « au jour d'aujourd'hui » est généralement une répétition inutile."),
        Rule(Regex("""\\bplus\\s+meilleur(e?s?)?\\b""", RegexOption.IGNORE_CASE), "meilleur",
            "« Meilleur » exprime déjà une comparaison ; on évite « plus meilleur »."),
        Rule(Regex("""\\bsi\\s+j['’]aurais\\b""", RegexOption.IGNORE_CASE), "si j'avais",
            "Dans une hypothèse introduite par « si », on emploie généralement l'imparfait, puis le conditionnel dans la proposition principale."),
        Rule(Regex("""\\bsi\\s+tu\\s+aurais\\b""", RegexOption.IGNORE_CASE), "si tu avais",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « si tu avais »."),
        Rule(Regex("""\\bsi\\s+il\\s+aurait\\b""", RegexOption.IGNORE_CASE), "s'il avait",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « s'il avait »."),
        Rule(Regex("""\\bsi\\s+elle\\s+aurait\\b""", RegexOption.IGNORE_CASE), "si elle avait",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « si elle avait »."),
        Rule(Regex("""\\bsi\\s+nous\\s+aurions\\b""", RegexOption.IGNORE_CASE), "si nous avions",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « si nous avions »."),
        Rule(Regex("""\\bsi\\s+vous\\s+auriez\\b""", RegexOption.IGNORE_CASE), "si vous aviez",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « si vous aviez »."),
        Rule(Regex("""\\bsi\\s+ils\\s+auraient\\b""", RegexOption.IGNORE_CASE), "s'ils avaient",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « s'ils avaient »."),
        Rule(Regex("""\\bsi\\s+elles\\s+auraient\\b""", RegexOption.IGNORE_CASE), "si elles avaient",
            "Après « si » dans une hypothèse, on emploie ici l'imparfait : « si elles avaient »."),
        Rule(Regex("""\\bj['’]ai\\s+etait\\b""", RegexOption.IGNORE_CASE), "j'ai été",
            "Le passé composé du verbe « être » est « j'ai été »."),
        Rule(Regex("""\\bje\\s+peut\\b""", RegexOption.IGNORE_CASE), "je peux",
            "Avec « je », le verbe « pouvoir » s'écrit « peux »."),
        Rule(Regex("""\\btu\\s+peut\\b""", RegexOption.IGNORE_CASE), "tu peux",
            "Avec « tu », le verbe « pouvoir » s'écrit « peux »."),
        Rule(Regex("""\\bnous\\s+somme\\b""", RegexOption.IGNORE_CASE), "nous sommes",
            "Avec « nous », le verbe « être » s'écrit « sommes »."),
        Rule(Regex("""\\bvous\\s+ete\\b""", RegexOption.IGNORE_CASE), "vous êtes",
            "Avec « vous », le verbe « être » s'écrit « êtes »."),
        Rule(Regex("""\\b(les\\s+gens|ils|elles)\\s+est\\b""", RegexOption.IGNORE_CASE), "$1 sont",
            "Le sujet est au pluriel : le verbe doit être au pluriel."),
        Rule(Regex("""\\b(ils|elles)\\s+a\\b""", RegexOption.IGNORE_CASE), "$1 ont",
            "Avec un sujet pluriel, on écrit « ils/elles ont »."),
        Rule(Regex("""\\bil\\s+faut\\s+que\\s+je\\s+vais\\b""", RegexOption.IGNORE_CASE), "il faut que j'aille",
            "Après « il faut que », on emploie le subjonctif : « que j'aille »."),
        Rule(Regex("""\\bil\\s+faut\\s+que\\s+tu\\s+va\\b""", RegexOption.IGNORE_CASE), "il faut que tu ailles",
            "Après « il faut que », on emploie le subjonctif : « que tu ailles »."),
        Rule(Regex("""\\bmalgre\\s+que\\b""", RegexOption.IGNORE_CASE), "bien que",
            "Dans un français soigné, on préfère généralement « bien que » suivi du subjonctif à « malgré que »."),
        Rule(Regex("""\\bj['’]aime\\s+pas\\b""", RegexOption.IGNORE_CASE), "je n'aime pas",
            "À l'écrit soigné, on conserve généralement « ne » dans la négation.")
    )

    private val commandPattern = Regex(
        """(?is)^\\s*(?:s'il\\s+(?:te|vous)\\s+plait[, ]*)?(?:corrige(?:r|s|z)?|revois|relis)\\s*(?:(?:moi)\\s+)?(?:(?:la|le|ma|mon|cette|ce)\\s+)?(?:phrase(?:\\s+suivante)?|texte(?:\\s+suivant)?|orthographe|grammaire|les\\s+fautes)?\\s*[:：,-]?\\s*(.*)$"""
    )

    private fun extractText(raw: String): String? {
        val m = commandPattern.find(raw.trim()) ?: return null
        val text = m.groupValues[1].trim().trimStart(':', '：', '-', ',').trim()
        return text.takeIf { it.isNotBlank() }
    }

    private fun capitalize(value: String): String =
        value.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRENCH) else it.toString() }

    private fun correct(text: String): Pair<String, List<String>> {
        var result = text.trim().replace(Regex("\\s+"), " ")
        val explanations = linkedSetOf<String>()
        for (rule in rules) {
            val next = rule.pattern.replace(result, rule.replacement)
            if (next != result) {
                result = next
                explanations += rule.explanation
            }
        }
        result = capitalize(result)
        if (result.isNotBlank() && result.last() !in ".!?…") result += "."
        return result to explanations.toList()
    }

    /** Répond uniquement à une demande explicite de correction. */
    fun solve(raw: String): String? {
        val n = norm(raw)
        if (!Regex("""\\b(corrige|corriger|corriges|corrigez|revois|relis|correction)\\b""").containsMatchIn(n)) return null
        if (!Regex("""\\b(phrase|texte|orthographe|grammaire|faute|fautes)\\b""").containsMatchIn(n) &&
            !n.startsWith("corrige:") && !n.startsWith("corrige ")) return null

        val source = extractText(raw) ?: return
            "Envoie la phrase à corriger après deux-points. Exemple : « Corrige cette phrase : sa va bien ». "
        val (fixed, explanations) = correct(source)
        if (fixed.equals(source.trim(), ignoreCase = true)) {
            return "Je n'ai pas repéré de faute parmi les règles que je vérifie. Cela ne garantit pas que toute la phrase soit parfaite : certains accords et homophones dépendent du contexte."
        }
        return buildString {
            append("Correction proposée :\\n")
            append(fixed)
            if (explanations.isNotEmpty()) {
                append("\\n\\nExplications :")
                explanations.forEach { append("\\n• ").append(it) }
            }
            append("\\n\\nRemarque : je corrige les erreurs que je peux identifier avec certitude ; certains accords et homophones demandent le contexte.")
        }
    }
}
