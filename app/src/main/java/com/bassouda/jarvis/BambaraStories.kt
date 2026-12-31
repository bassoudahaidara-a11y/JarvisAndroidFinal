package com.bassouda.jarvis

import org.json.JSONArray
import org.json.JSONObject

/** Contes en bambara parlé, mêlé de français courant, sans Internet. */
object BambaraStories {
    private val first = listOf("sonsannin", "hyene") to listOf(
        "Ne ka dɔgɔmaninw, aw ye aw lamɛn. Don dɔ, ji banna brousse kɔnɔ, bɛɛ minnɔgɔ tun b'a la.",
        "Sonsannin ko Suruku ma : an ka kɔlɔn sen ɲɔgɔn fɛ. Suruku ko : sini, bi n sɛgɛnnen don.",
        "Sonsannin ye baara kɛ tile bɛɛ. Suruku, ale tun bɛ sunɔgɔ jiri kɔrɔ, tranquille.",
        "Ji bɔra tuma min na, Suruku de nana fɔlɔ, ni daga belebele ye !",
        "Sonsannin ma dimi. A ye animaux tɔw wele k'u ɲininka : jɔn de ye kɔlɔn sen ? Bɛɛ ko : Sonsannin !",
        "Suruku maloyara. A ye daba ta, ka baara kɛ, o kɔfɛ a ye ji min.",
        "Morale : n'i b'a fɛ ka ji min, i ka dɛmɛ kɔlɔn senni na.")
    private val second = listOf("lion", "lievre") to listOf(
        "Don dɔ, Waraba tun bɛ sunɔgɔ jiri kɔrɔ, a tun ka di a ye kosɛbɛ.",
        "Ɲinɛnin dɔ bolila ka tɛmɛ a nun kan. Waraba kununna, a dimina, k'a minɛ.",
        "Ɲinɛnin ko : sabali, n bila. Don dɔ, ne fana bɛ i dɛmɛ.",
        "Waraba yɛlɛla : e, ɲinɛnin fitinin, i bɛ se ka ne dɛmɛ ? Nka a y'a bila.",
        "Tile damadɔ o kɔfɛ, Waraba donna jɔ kɔnɔ. A kulela kosɛbɛ.",
        "Ɲinɛnin y'a mɛn, a nana joona. A ye jɔ juruw kin kelen kelen, fo ka Waraba bɔ.",
        "Morale : kana mɔgɔ si dɔgɔya, don dɔ i mago bɛ se ka jɔ a la.")

    fun wants(raw: String): Boolean {
        val s = FrenchRepair.plain(raw)
        return Regex("""\b(bambara|bamanankan|bambarakan)\b""").containsMatchIn(s) &&
            Regex("""\b(conte|histoire|maana|nsiirin|raconte)\b""").containsMatchIn(s)
    }

    fun scenes(raw: String, pick: Int = (0..1).random()): JSONArray {
        val s = FrenchRepair.plain(raw)
        val story = when { "lion" in s || "waraba" in s -> second; "lievre" in s || "hyene" in s -> first; pick == 0 -> first; else -> second }
        val (actors, lines) = story
        return JSONArray(lines.map { JSONObject().put("decor", "village").put("persos", JSONArray(actors))
            .put("qui", "").put("texte", it) })
    }

    /** Écrit les sons bambara comme un lecteur français les prononce à peu près. */
    fun forFrenchVoice(t: String) = t.lowercase()
        .replace("c", "tch").replace("j", "dj").replace("u", "ou").replace("ɛ", "è")
        .replace("ɔ", "o").replace("ɲ", "gn").replace("ŋ", "ng")
        .replace(Regex("(?<=[aeèio])n(?![aeèiouy])"), "n'")
}
