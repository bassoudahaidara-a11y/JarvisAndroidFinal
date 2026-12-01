package com.bassouda.jarvis

import java.text.Normalizer
import java.util.Locale

/**
 * Réponses pédagogiques compactes disponibles sans Internet.
 * Ce module répond aux questions de notions ; les exercices numériques
 * restent traités en priorité par PhysicsEngine et MathEngine.
 */
object OfflineStudyKnowledge {
    private fun norm(raw: String): String =
        Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('’', '\'')
            .replace('\\'', ' ')
            .replace('-', ' ')
            .replace(Regex("[^a-z0-9²³.+*/= ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private data class Lesson(val keys: List<String>, val answer: String)

    private val lessons = listOf(
        Lesson(listOf("physique", "la physique"), "La physique est une science qui étudie la matière, l'énergie, le mouvement et leurs interactions. Elle cherche à décrire les phénomènes naturels à l'aide d'observations, d'expériences et de lois mathématiques."),
        Lesson(listOf("mathematiques", "mathematique"), "Les mathématiques étudient les nombres, les formes, les structures, les relations et les raisonnements. Elles permettent de modéliser et de résoudre des problèmes."),
        Lesson(listOf("force", "une force"), "En physique, une force est une action mécanique capable de modifier le mouvement d'un objet ou de le déformer. C'est une grandeur vectorielle qui s'exprime en newtons (N)."),
        Lesson(listOf("masse", "la masse"), "La masse mesure la quantité de matière d'un corps. Elle s'exprime en kilogrammes (kg) et ne dépend pas du lieu où se trouve le corps."),
        Lesson(listOf("poids", "le poids"), "Le poids est la force gravitationnelle exercée par un astre sur un corps. Près de la surface terrestre, sa valeur est P = m × g, en newtons (N)."),
        Lesson(listOf("vitesse", "la vitesse"), "La vitesse indique la distance parcourue par unité de temps. Pour une vitesse moyenne, v = d / t. Dans le système international, elle s'exprime en mètres par seconde (m/s)."),
        Lesson(listOf("acceleration", "l acceleration"), "L'accélération mesure la variation de la vitesse au cours du temps. Pour une accélération moyenne, a = (v finale − v initiale) / durée. Son unité est le mètre par seconde carrée (m/s²)."),
        Lesson(listOf("gravite", "la gravite", "gravitation"), "La gravitation est l'interaction attractive entre les corps qui possèdent une masse. Elle explique notamment la chute des objets et le mouvement des planètes."),
        Lesson(listOf("champ de pesanteur", "champ gravitationnel"), "Le champ de pesanteur caractérise l'action gravitationnelle en un point. Près de la Terre, son intensité vaut environ 9,81 N/kg ; on utilise souvent g ≈ 10 N/kg dans les exercices."),
        Lesson(listOf("premiere loi de newton", "principe d inertie", "loi d inertie"), "La première loi de Newton, ou principe d'inertie, dit que dans un référentiel galiléen, si la résultante des forces est nulle, un corps reste au repos ou en mouvement rectiligne uniforme."),
        Lesson(listOf("deuxieme loi de newton", "deuxième loi de newton", "relation fondamentale de la dynamique"), "La deuxième loi de Newton relie la résultante des forces à l'accélération : ΣF = m × a, dans un référentiel galiléen. La force résultante et l'accélération ont la même direction et le même sens."),
        Lesson(listOf("troisieme loi de newton", "troisième loi de newton", "action reaction"), "La troisième loi de Newton dit que si un corps A exerce une force sur un corps B, alors B exerce simultanément sur A une force de même direction et de même intensité, mais de sens opposé."),
        Lesson(listOf("energie", "l energie"), "L'énergie est une grandeur qui caractérise la capacité d'un système à produire un changement ou un transfert. Elle s'exprime en joules (J). Elle peut être cinétique, potentielle, thermique, électrique, etc."),
        Lesson(listOf("energie cinetique", "énergie cinétique"), "L'énergie cinétique est l'énergie liée au mouvement d'un corps : Ec = ½ × m × v², avec m en kilogrammes et v en mètres par seconde. Le résultat est en joules."),
        Lesson(listOf("energie potentielle", "énergie potentielle"), "Près de la surface terrestre, l'énergie potentielle de pesanteur par rapport à un niveau de référence est Ep = m × g × h, en joules."),
        Lesson(listOf("travail mecanique", "travail d une force"), "Le travail d'une force constante lors d'un déplacement est W = F × d × cos(θ), où θ est l'angle entre la force et le déplacement. Il s'exprime en joules."),
        Lesson(listOf("puissance", "la puissance"), "La puissance mesure la rapidité avec laquelle un travail est effectué ou une énergie transférée : P = E / t. Elle s'exprime en watts (W)."),
        Lesson(listOf("pression", "la pression"), "La pression est la force pressante répartie sur une surface : p = F / S. Son unité dans le système international est le pascal (Pa)."),
        Lesson(listOf("masse volumique", "densite"), "La masse volumique est la masse par unité de volume : ρ = m / V. Son unité SI est le kilogramme par mètre cube (kg/m³)."),
        Lesson(listOf("intensite du courant", "courant electrique"), "L'intensité du courant électrique mesure le débit de charges électriques. Elle se mesure en ampères (A)."),
        Lesson(listOf("tension electrique", "tension"), "La tension électrique est une différence de potentiel entre deux points. Elle se mesure en volts (V)."),
        Lesson(listOf("resistance electrique", "resistance"), "La résistance électrique caractérise l'opposition d'un dipôle au passage du courant. Elle se mesure en ohms (Ω). Pour un conducteur ohmique, U = R × I."),
        Lesson(listOf("loi d ohm", "loi de ohm"), "La loi d'Ohm s'écrit U = R × I : la tension U en volts est égale à la résistance R en ohms multipliée par l'intensité I en ampères."),
        Lesson(listOf("nombre reel", "nombres reels"), "Les nombres réels regroupent les nombres rationnels et irrationnels. Ils correspondent aux points de la droite numérique et se notent ℝ."),
        Lesson(listOf("equation", "une equation"), "Une équation est une égalité qui contient une ou plusieurs inconnues. Résoudre l'équation consiste à trouver toutes les valeurs qui rendent l'égalité vraie."),
        Lesson(listOf("fonction mathematique", "fonction"), "Une fonction associe à chaque élément de son ensemble de départ une unique valeur dans l'ensemble d'arrivée. On note souvent l'image de x : f(x)."),
        Lesson(listOf("integrale", "integration"), "Une intégrale définie représente notamment une accumulation. Pour une fonction continue, l'intégrale de a à b peut être interprétée comme une aire algébrique sous sa courbe. Si F est une primitive de f, ∫ₐᵇ f(x) dx = F(b) − F(a)."),
        Lesson(listOf("derivee", "derivee d une fonction"), "La dérivée mesure le taux de variation instantané d'une fonction. Géométriquement, f'(a) est le coefficient directeur de la tangente à la courbe au point d'abscisse a.")
    )

    private val askPattern = Regex(
        """\b(c est quoi|c est quoi la|qu est ce que|qu est ce qu|que signifie|que veut dire|definition de|donne la definition de|donne moi la definition de|definis|definis moi|explique moi|explique|explique la|explique le|peux tu m expliquer|parle moi de|quelle est|quel est|qu est ce qui se passe avec|donne moi le sens de|a quoi sert)\b"""
    )

    fun solve(raw: String): String? {
        val n = norm(raw)
        if (n.isBlank()) return null
        val asksForConcept = askPattern.containsMatchIn(n) ||
            Regex("""\b(explique|definition|definis)\b""").containsMatchIn(n)
        if (!asksForConcept) return null

        val lesson = lessons.firstOrNull { item ->
            item.keys.any { key ->
                val k = norm(key)
                Regex("(^| )" + Regex.escape(k) + "( |$)").containsMatchIn(n)
            }
        } ?: return null

        return lesson.answer + "\n\nJe peux aussi donner la formule, expliquer chaque grandeur et proposer un petit exemple."
    }
}
