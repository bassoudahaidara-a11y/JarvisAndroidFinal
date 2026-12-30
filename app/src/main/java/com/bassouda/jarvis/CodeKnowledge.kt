package com.bassouda.jarvis

/** Notions de Python hors ligne : une seule méthode, chaque fonction expliquée. */
object CodeKnowledge {
    private val topics = listOf(
        "boucle for|boucle pour" to "La boucle for répète une action.\nfor i in range(3):\n    print(i)\nrange(3) donne 0, 1, 2. print affiche chaque nombre.",
        "while|tant que" to "La boucle while répète tant que la condition est vraie.\nn = 3\nwhile n > 0:\n    print(n)\n    n = n - 1\nprint affiche n, puis on enlève 1.",
        "condition|\\bif\\b|else" to "if choisit quoi faire.\nage = 20\nif age >= 18:\n    print(\"adulte\")\nelse:\n    print(\"enfant\")\nprint affiche le texte choisi.",
        "return|fonction" to "Une fonction est un bloc qu'on peut réutiliser.\ndef double(x):\n    return x * 2\nprint(double(4))\ndef crée la fonction, return renvoie le résultat, print l'affiche : 8.",
        "liste" to "Une liste garde plusieurs valeurs.\nfruits = [\"mangue\"]\nfruits.append(\"banane\")\nprint(fruits)\nappend ajoute à la fin, print affiche la liste.",
        "input|saisie|demander" to "input pose une question.\nnom = input(\"Ton nom ? \")\nprint(\"Bonjour\", nom)\ninput lit la réponse, print l'affiche.",
        "variable" to "Une variable garde une valeur sous un nom.\nprix = 500\nprint(prix)\nprint affiche 500."
    )
    fun solve(raw: String): String? {
        val s = FrenchRepair.plain(raw)
        if (!Regex("""\b(python|programmation|coder|code|boucle (for|while|pour))\b""").containsMatchIn(s)) return null
        if (s.split(" ").size > 14) return null
        return topics.firstOrNull { Regex("\\b(?:${it.first})").containsMatchIn(s) }?.second
    }
}
