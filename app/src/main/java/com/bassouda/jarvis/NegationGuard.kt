package com.bassouda.jarvis

/** Détecte un ordre nié. Reçoit un texte en minuscules, sans accents. */
object NegationGuard {
    private const val V = "(?:etein|allum|activ|desactiv|ouvr|ferm|lanc|appel|envo|met|coup|baiss|augment|mont|gliss|defil|cliqu|appu|touch|ecri|tape|supprim|effac|prend|verrouill|arret|descend|balay)[a-z]*"
    private val forget = Regex("""(?:n'|ne )?oubli[a-z]* (?:pas|jamais) (?:de |d')""")
    private val patterns = listOf(
        Regex("""(?:\bne |\bn')(?:(?:me |te |le |la |les |l'|m'|t'|lui |y |en ))*$V\b[^,.;]{0,30}?\b(?:pas|plus|jamais)\b"""),
        Regex("""\b$V(?:[ -](?:le|la|les|moi|ca))? (?:pas|jamais)\b"""),
        Regex("""\b(?:pas|jamais) (?:besoin )?(?:de |d')?(?:le |la )?$V\b"""),
        Regex("""\b(?:veux|voudrais|faut) (?:surtout )?(?:pas|plus) .{0,25}?\b$V\b""")
    )
    fun isNegated(s: String): Boolean {
        val t = forget.replace(s, "")
        return patterns.any { it.containsMatchIn(t) }
    }
}
