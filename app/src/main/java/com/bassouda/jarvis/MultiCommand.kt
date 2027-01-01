package com.bassouda.jarvis

/** Sépare « allume la lampe et baisse le son » en deux ordres. */
object MultiCommand {
    private val verb = Regex("""^(allume|eteins|baisse|augmente|monte|active|desactive|ouvre|lance)\b""")
    fun split(raw: String): List<String>? {
        val s = FrenchRepair.plain(raw).trimEnd('.', '!')
        if (NegationGuard.isNegated(s)) return null
        val parts = s.split(Regex(""",? et (?:puis )?|, """)).map { FrenchRepair.repair(it.trim()) }
        return parts.takeIf { it.size in 2..4 && it.all { p -> verb.containsMatchIn(p) } }
    }
}
