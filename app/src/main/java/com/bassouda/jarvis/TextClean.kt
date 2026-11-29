package com.bassouda.jarvis

/** Nettoie les réponses : pas de Markdown ni de LaTeX à l'écran, maths en « cahier » (x² − 5x − 6 = 0), voix naturelle. */
object TextClean {
    private val months = listOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août",
        "septembre", "octobre", "novembre", "décembre")
    private const val SUP = "⁰¹²³⁴⁵⁶⁷⁸⁹⁻"
    private const val SUPN = "0123456789-"

    private fun sup(s: String) = s.map { c -> val i = SUPN.indexOf(c); if (i >= 0) SUP[i] else c }.joinToString("")
    private fun unsup(s: String) = s.map { c -> val i = SUP.indexOf(c); if (i >= 0) SUPN[i] else c }.joinToString("")

    fun looksMath(t: String): Boolean {
        val lines = t.split("\n").filter { it.isNotBlank() }
        if (lines.isEmpty() || lines.size > 14 || t.length > 700 || !t.contains("=")) return false
        return Regex("[×÷√²³⁴ΔπΣ≈]|\\d\\s*[+−/]\\s*\\d").containsMatchIn(t)
    }

    fun extFor(lang: String) = when (lang.lowercase()) {
        "python", "py" -> "py"; "kotlin", "kt" -> "kt"; "java" -> "java"; "javascript", "js" -> "js"; "typescript", "ts" -> "ts"
        "html" -> "html"; "css" -> "css"; "bash", "sh", "shell" -> "sh"; "sql" -> "sql"; "json" -> "json"; "c" -> "c"
        "cpp", "c++" -> "cpp"; "csharp", "c#", "cs" -> "cs"; "php" -> "php"; "swift" -> "swift"; "xml" -> "xml"
        "yaml", "yml" -> "yml"; "markdown", "md" -> "md"; "go" -> "go"; "rust", "rs" -> "rs"; "ruby", "rb" -> "rb"; "dart" -> "dart"
        else -> "txt"
    }

    /** Texte propre pour l'affichage. */
    fun plain(s: String): String {
        var t = s.replace(Regex("(?s)<think>.*?</think>"), "")
        t = t.replace(Regex("```[a-zA-Z]*\\n?"), "")
        t = t.replace(Regex("\\[([^\\]]+)\\]\\((https?://[^)]+)\\)"), "\$1")
        t = t.replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
        // LaTeX -> symboles
        t = t.replace(Regex("\\\\[()\\[\\]]"), "").replace("$$", "")
        t = t.replace("\\times", "×").replace("\\cdot", "×").replace("\\div", "÷").replace("\\pm", "±").replace("\\neq", "≠")
            .replace("\\leq", "≤").replace("\\geq", "≥").replace("\\Delta", "Δ").replace("\\pi", "π")
            .replace("\\left", "").replace("\\right", "")
        t = t.replace(Regex("\\\\sqrt\\{([^}]*)\\}"), "√(\$1)")
        t = t.replace(Regex("\\\\frac\\{([^}]*)\\}\\{([^}]*)\\}"), "(\$1)/(\$2)")
        t = t.replace(Regex("\\bsqrt\\s*\\("), "√(")
        t = t.replace(Regex("\\^\\{?(-?\\d+)\\}?")) { mr -> sup(mr.groupValues[1]) }          // x^2 -> x²
        t = t.replace(Regex("(?<=\\d)\\s*\\*\\s*(?=\\d)"), " × ")
        t = t.replace(Regex("(?m)^\\s*[-*+]\\s+"), "• ")
        t = t.replace("**", "").replace("__", "").replace("~~", "")
        t = t.replace(Regex("(?<![\\w*])\\*([^*\\n]+)\\*(?![\\w*])"), "\$1")
        t = t.replace("`", "")
        t = t.replace(Regex("(?m)^\\s*\\|?[-:| ]{3,}\\|?\\s*$"), "")
        t = t.replace(Regex("(?m)^\\s*\\|"), "").replace(Regex("\\|\\s*$"), "").replace(Regex("\\s*\\|\\s*"), ", ")
        t = t.replace("*", "")
        // moins mathématique : x² - 5x - 6 -> x² − 5x − 6
        t = t.replace(Regex("(?<=[0-9²³)]|\\b[xyz]) - (?=[0-9xyz(√])"), " − ")
        return t.replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    /** Texte pour la voix : chiffres, dates, heures et symboles dits comme les gens les disent. */
    fun speech(s: String): String {
        var t = plain(s).replace("•", " ")
        t = t.replace(Regex("https?://\\S+"), " ")
        t = t.replace(Regex("(\\d{1,2})/(\\d{1,2})/(\\d{4})")) { mr ->
            val mo = mr.groupValues[2].toInt()
            val name = if (mo in 1..12) months[mo - 1] else mr.groupValues[2]
            "${mr.groupValues[1]} $name ${mr.groupValues[3]}"
        }
        t = t.replace(Regex("\\b(\\d{1,2}):(\\d{2})(?::\\d{2})?\\b")) { mr ->
            if (mr.groupValues[2] == "00") "${mr.groupValues[1]} heures" else "${mr.groupValues[1]} heures ${mr.groupValues[2]}"
        }
        t = t.replace(Regex("[⁰¹²³⁴-⁹⁻]+")) { mr ->
            when (mr.value) { "²" -> " au carré "; "³" -> " au cube "; else -> " puissance ${unsup(mr.value)} " }
        }
        t = t.replace(Regex("[₀-₉]")) { mr -> " " + (mr.value[0].code - '₀'.code) }
        t = t.replace("√", " racine de ").replace("Δ", " delta ").replace("π", " pi ").replace("±", " plus ou moins ")
            .replace("≠", " différent de ").replace("≤", " inférieur ou égal à ").replace("≥", " supérieur ou égal à ")
        t = t.replace("×", " fois ").replace("÷", " divisé par ").replace("%", " pour cent")
            .replace("€", " euros").replace("$", " dollars").replace("≈", " environ ").replace("=", " égale ").replace("−", " moins ")
        t = t.replace(Regex("(?<![\\w])-(?=\\d)"), "moins ")
        t = t.replace(Regex("(?<=\\d)\\s*\\+\\s*(?=\\d)"), " plus ").replace(Regex("(?<=\\d)\\s+-\\s+(?=\\d)"), " moins ")
        t = t.replace(Regex("[\\p{So}\\p{Sk}]"), " ")
        return t.replace(Regex("\\s+"), " ").trim()
    }
}
