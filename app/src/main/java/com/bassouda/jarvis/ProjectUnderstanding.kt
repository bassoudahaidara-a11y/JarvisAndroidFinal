package com.bassouda.jarvis

/** Résume une longue description de projet pour que l'utilisateur la vérifie. */
object ProjectUnderstanding {
    private val start = Regex("""(?i)\b(?:je veux|je voudrais|j['’]aimerais|je vais)\b.{0,40}?\b(application|appli|app|site|jeu|programme)\b""")
    private val cut = Regex("""(?i)[.;!?\n,]+|\s(?:et puis|puis|et aussi|aussi|ensuite|et)\s(?=(?:il|elle|qu|je|on|avec|sans|l['’]|pouvoir)\b|qu['’])""")
    private val lead = Regex("""(?i)^(?:(?:et|aussi|puis|ensuite|que|qu['’]|je veux que|je voudrais que)\s*)+""")

    fun solve(raw: String): String? {
        val m = start.find(raw) ?: return null
        if (raw.trim().split(Regex("\\s+")).size < 12) return null
        val parts = raw.substring(m.range.first).split(cut)
            .map { it.trim().replace(lead, "").trim() }.filter { it.split(" ").size >= 2 }
        if (parts.size < 2) return null
        return "Voici ce que j'ai relevé.\nProjet : ${parts[0]}\nPoints demandés :\n" +
            parts.drop(1).mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n") +
            "\nEst-ce correct ? Ajoute ce qui manque."
    }
}
