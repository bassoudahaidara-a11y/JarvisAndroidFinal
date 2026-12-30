package com.bassouda.jarvis

/** Transforme une phrase en étapes d'accessibilité. Tout doit être compris, sinon null. */
object GestureCommands {
    data class Step(val tool: String, val args: Map<String, Any> = emptyMap())

    fun parse(s: String): List<Step>? {
        val out = mutableListOf<Step>()
        for (part in s.trim().trimEnd('.', '!').split(Regex(""" (?:et )?(?:puis|ensuite) """))) out += one(part.trim()) ?: return null
        return out.ifEmpty { null }
    }

    private fun one(p: String): List<Step>? {
        fun m(r: String) = Regex(r).matchEntire(p)?.groupValues?.get(1)
        fun text(tool: String, v: String) = listOf(Step(tool, mapOf("text" to v)))
        m("""(?:defile|descends|scrolle|fais defiler) jusqu'(?:a|au) (.+)""")?.let { return text("scroll_to", it) }
        m("""(?:appui long|appuie longuement|reste appuye|maintiens) sur (.+)""")?.let { return text("long_click_text", it) }
        m("""(?:double clique|double tape|tape deux fois|clique deux fois) sur (.+)""")?.let { return text("double_tap_text", it) }
        m("""(?:clique|appuie|selectionne|tape) sur (?!entree$)(.+)""")?.let { return text("click_text", it) }
        if (Regex("""(?:efface|vide) (?:tout )?(?:le |ce )?(?:texte|champ)""").matches(p)) return listOf(Step("clear_text"))
        if (Regex("""valide|appuie sur entree|lance la recherche""").matches(p)) return listOf(Step("enter"))

        val verb = Regex("""^(glisse|balaye|swipe|fais glisser|defile|scrolle|fais defiler|descends|remonte)\b""").find(p)?.value ?: return null
        var rest = p.removePrefix(verb)
        val numbers = mapOf("deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5)
        val times = Regex("""\b(\d|deux|trois|quatre|cinq) fois\b""").find(rest)?.groupValues?.get(1)
            ?.let { numbers[it] ?: it.toInt() } ?: 1
        val distance = when { "un peu" in rest -> 0.3; "beaucoup" in rest -> 0.8; else -> 0.62 }
        var dir = Regex("""\b(haut|bas|gauche|droite)\b""").find(rest)?.value
        rest = rest.replace(Regex("""\b(\d|deux|trois|quatre|cinq) fois\b|\b(un peu|beaucoup|encore|vers|le|la|l'ecran|page|ecran|a|en|haut|bas|gauche|droite)\b"""), "")
        if (rest.isNotBlank()) return null
        if (dir == null) dir = when (verb) { "descends" -> "bas"; "remonte" -> "haut"; else -> return null }
        val en = mapOf("haut" to "up", "bas" to "down", "gauche" to "left", "droite" to "right").getValue(dir)
        val swipe = verb in listOf("glisse", "balaye", "swipe", "fais glisser") || en == "left" || en == "right"
        val step = if (swipe) Step("swipe", mapOf("direction" to en, "distance" to distance))
                   else Step("scroll", mapOf("direction" to en))
        return List(times.coerceIn(1, 5)) { step }
    }
}
