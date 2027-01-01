package com.bassouda.jarvis

/** Comprend « éteins-la », « rouvre-le », « encore », « plus fort » d'après le dernier ordre. */
object FollowUp {
    private var thing = ""
    private var last = ""
    private var time = 0L

    fun reset() { thing = ""; last = ""; time = 0L }

    fun resolve(raw: String, now: Long = System.currentTimeMillis()): String {
        val s = FrenchRepair.plain(raw).trimEnd('.', '!')
        if (NegationGuard.isNegated(s)) return raw
        if (now - time > 300_000) reset()
        var out: String? = null
        val pronoun = Regex("""(allume|rallume|eteins|ouvre|rouvre|lance|baisse|monte|augmente) (le|la)(?: encore| a nouveau)?""").matchEntire(s)
        if (pronoun != null && thing.isNotEmpty()) {
            val (verb, p) = pronoun.destructured
            val feminine = thing == "lampe" || thing == "luminosite"
            val app = thing !in listOf("lampe", "luminosite", "volume")
            if (app && verb in listOf("ouvre", "rouvre", "lance")) out = "ouvre $thing"
            else if (!app && (p == "la") == feminine) {
                val v = if (verb == "rallume") "allume" else verb
                out = "$v ${if (feminine) "la" else "le"} $thing"
            }
        }
        val more = s in listOf("encore", "encore un peu", "un peu plus", "continue")
        if (out == null && more && last.isNotEmpty()) out = last
        if (out == null && thing in listOf("volume", "luminosite")) {
            val article = if (thing == "volume") "le" else "la"
            if (s in listOf("plus fort", "plus", "davantage") || (s == "plus clair" && thing == "luminosite")) out = "augmente $article $thing"
            if (s in listOf("moins fort", "moins", "plus bas", "trop fort")) out = "baisse $article $thing"
        }
        remember(out ?: s, now)
        return out ?: raw
    }

    private fun remember(s: String, now: Long) {
        val noun = Regex("""\b(lampe|torche|volume|son|luminosite)\b""").find(s)?.value
        val app = Regex("""^(?:ouvre|rouvre|lance) (?:l'application |l'appli )?([a-z0-9 ]{2,30})$""").find(s)?.groupValues?.get(1)
        val verb = Regex("""^(allume|eteins|ouvre|lance|baisse|monte|augmente|glisse|defile|descends|remonte)\b""").containsMatchIn(s)
        if (!verb) return
        thing = when (noun) { "torche" -> "lampe"; "son" -> "volume"; null -> app ?: thing; else -> noun }
        last = s
        time = now
    }
}
