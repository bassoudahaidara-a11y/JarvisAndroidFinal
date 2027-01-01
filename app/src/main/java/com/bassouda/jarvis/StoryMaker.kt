package com.bassouda.jarvis

/** Contes inédits hors ligne : animaux, détails et morale. La bibliothèque existante reste utilisée. */
object StoryMaker {
    private val animals = listOf("le lièvre", "l'hyène", "le lion", "la tortue", "le singe", "l'éléphant", "le crocodile", "la pintade")

    private val plots = listOf(
        "Pendant la saison sèche, quand la terre se fendait et que la mare devenait petite, {a} et {b} décidèrent de creuser un puits ensemble. {A} travaillait chaque matin. {B} disait toujours : « Demain, je viendrai », puis allait dormir sous le grand arbre. Quand l'eau jaillit enfin, {b} arriva avant tout le monde avec une énorme calebasse. {A} ne cria pas. Avec calme, {a} demanda à tous les voisins qui avait creusé, et chacun répondit. Rouge de honte, {b} prit une pioche et agrandit le puits avant de boire.\nMorale : celui qui veut boire doit aider à creuser.",
        "Un soir de grand vent, {a} trouva un sac de mil au bord du chemin. {B}, qui avait tout vu, proposa de le garder « pour le protéger ». La nuit, {b} le traîna jusqu'à sa case, sans voir qu'il était percé. Au matin, une longue ligne de grains menait droit à sa porte. {A} suivit la trace avec les anciens du village. {B} avoua, rendit le reste et sema avec {a} les grains ramassés. La saison suivante, il y eut à manger pour les deux.\nMorale : le mensonge laisse toujours une trace.",
        "Au bord du fleuve, {a} se moquait souvent de {b}, à cause de sa façon de vivre. Un jour, l'eau monta si vite que {a} ne put plus quitter une petite butte et appela au secours. {B} aurait pu détourner la tête. Pourtant, {b} poussa un vieux tronc dans le courant et le guida doucement jusqu'à la butte. Une fois sur la rive, {a} baissa les yeux et demanda pardon à son sauveur. Depuis ce jour, on les voit marcher ensemble au marché.\nMorale : ne méprise personne, tu auras peut-être besoin de lui."
    )

    private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

    fun solve(raw: String, pick: Int = (0..999).random()): String? {
        val s = FrenchRepair.plain(raw)
        if (s.split(" ").size > 16) return null
        val named = animals.filter { Regex("\\b" + FrenchRepair.plain(it).substringAfter(' ').substringAfter('\'') + "\\b").containsMatchIn(s) }
        val asks = Regex("""\b(conte|histoire)\b""").containsMatchIn(s) && Regex("""\b(raconte|invente|dis|donne|veux)\b""").containsMatchIn(s)
        if (!asks || (named.isEmpty() && !Regex("""\b(nouveau|nouvelle|invente)\b""").containsMatchIn(s))) return null
        val a = named.getOrNull(0) ?: animals[pick % animals.size]
        val b = named.getOrNull(1) ?: animals.filter { it != a }[pick % (animals.size - 1)]
        return plots[pick % plots.size]
            .replace("{a}", a).replace("{b}", b).replace("{A}", cap(a)).replace("{B}", cap(b))
            .replace(" de le ", " du ").replace(" à le ", " au ")
    }
}
