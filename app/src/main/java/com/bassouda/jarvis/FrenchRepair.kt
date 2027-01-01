package com.bassouda.jarvis

import java.text.Normalizer

/** Répare les fautes et le français parlé, seulement pour les ordres courts au téléphone. */
object FrenchRepair {
    private val verbs = "allume eteins ouvre ferme lance active desactive augmente baisse monte coupe glisse defile descends remonte clique appuie prends mets rallume rouvre".split(" ")
    private val nouns = "lampe torche volume luminosite silencieux vibreur batterie alarme minuteur notifications reglages parametres bluetooth accueil retour".split(" ")
    private val oral = mapOf(
        "alume" to "allume", "allumes" to "allume", "eteind" to "eteins", "etein" to "eteins", "eteint" to "eteins",
        "ouvres" to "ouvre", "ouvrez" to "ouvre", "allumez" to "allume", "eteignez" to "eteins", "met" to "mets",
        "demarre" to "lance", "augmentes" to "augmente", "diminue" to "baisse", "reduis" to "baisse",
        "wattsap" to "whatsapp", "watsap" to "whatsapp", "whatsap" to "whatsapp", "batri" to "batterie")
    private val lead = Regex("""^(?:(?:stp|svp|s'il te plait|jarvis|bon|alors|euh|hein|vas y|tu peux|peux tu|je veux que tu|j'veux que tu)[ ,]+)+""")
    private val tail = Regex("""(?:[ ,]+(?:stp|svp|s'il te plait|la maintenant|maintenant|jarvis|quoi|hein))+[ .!?]*$""")

    fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('’', '\'').replace('-', ' ')
        .replace(Regex("\\s+"), " ").trim()

    /** Distance avec inversion de deux lettres comptée comme une seule faute. */
    private fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
        }
        return d[a.length][b.length]
    }

    private fun near(w: String, list: List<String>): String {
        if (w.length < 4 || w in list) return w
        val max = if (w.length >= 8) 2 else 1
        return list.filter { distance(w, it) <= max }.singleOrNull() ?: w
    }

    /** Renvoie la phrase d'origine si ce n'est pas un ordre reconnu. */
    fun repair(raw: String): String {
        val s = plain(raw).replace(lead, "").replace(tail, "").trimEnd('.', '!')
        val words = s.split(" ").toMutableList()
        if (words.size > 8 || words[0].isEmpty()) return raw
        words[0] = oral[words[0]] ?: near(words[0], verbs)
        if (words[0] !in verbs) return raw
        // Ne jamais modifier un nom d'application ou le texte d'un bouton.
        if (words[0] !in listOf("ouvre", "rouvre", "lance", "clique", "appuie")) {
            for (i in 1 until words.size) words[i] = oral[words[i]] ?: near(words[i], nouns)
        } else for (i in 1 until words.size) words[i] = oral[words[i]] ?: words[i]
        return words.joinToString(" ")
    }
}
