package com.bassouda.jarvis

import java.util.Locale

/**
 * Mise en forme des réponses scolaires : phrases lisibles, ponctuation régulière
 * et listes transformées en phrases sans puces décoratives.
 */
object StudyResponseFormatter {
    private val feminineSubjects = setOf(
        "membrane plasmique", "cellule végétale", "cellule animale",
        "paroi", "vacuole", "photosynthèse", "respiration cellulaire",
        "mitose", "méiose", "force", "pression", "masse volumique"
    )
    private val pluralSubjects = setOf(
        "mitochondries", "ribosomes", "chloroplastes", "métaux alcalins",
        "métaux alcalino-terreux", "métaux de transition", "autres métaux",
        "gamètes", "chromosomes", "gènes", "cellules"
    )

    private fun sentenceCase(value: String): String {
        val text = value.trim()
        if (text.isEmpty()) return text
        return text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.FRENCH) else it.toString() }
    }

    private fun finish(value: String): String {
        val text = value.trim().trimEnd(';', ',', ':')
        if (text.isEmpty()) return text
        return if (text.endsWith(".") || text.endsWith("?") || text.endsWith("!") ||
            text.endsWith(")") || text.endsWith("°")) text else "$text."
    }

    private fun bulletToSentence(raw: String): String {
        val item = raw.trim()
        if (item.isEmpty()) return item
        val colon = item.indexOf(':')
        if (colon > 0) {
            val subject = item.substring(0, colon).trim()
            val predicate = item.substring(colon + 1).trim()
            if (predicate.isNotEmpty()) {
                val lowerSubject = subject.lowercase(Locale.FRENCH)
                val article = when {
                    lowerSubject in setOf("adn", "arn", "atp", "information génétique", "énergie") -> "L'"
                    lowerSubject in pluralSubjects -> "Les "
                    lowerSubject in feminineSubjects -> "La "
                    else -> "Le "
                }
                val subjectText = if (article == "L'") subject else subject.lowercase(Locale.FRENCH)
                val startsVerb = Regex(
                    "^(délimite|régule|contrôle|contient|assure|participe|intervient|modifie|trie|expédie|réalise|produit|utilise|consomme|fabrique|libère|se déroule|possède|permet|sert|est|sont|comprend|comprennent|favorise|transporte|porte|mesure|caractérise|correspond)",
                    RegexOption.IGNORE_CASE
                ).containsMatchIn(predicate)
                val firstPredicateWord = predicate.substringBefore(' ').lowercase(Locale.FRENCH)
                val femininePredicates = setOf(
                    "molécule", "cellule", "enveloppe", "unité", "structure",
                    "action", "grandeur", "interaction", "énergie", "force",
                    "membrane", "relation", "quantité", "propriété", "substance",
                    "solution", "réaction", "partie", "zone", "région", "capacité",
                    "masse", "vitesse", "accélération"
                )
                val alreadyDetermined = Regex("^(un|une|des|le|la|les|l')\\\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(predicate)
                val description = when {
                    alreadyDetermined -> predicate
                    firstPredicateWord in femininePredicates -> "une " + predicate
                    else -> "un " + predicate
                }
                val sentence = when {
                    startsVerb -> article + subjectText + " " + predicate.replaceFirstChar { it.lowercase(Locale.FRENCH) }
                    lowerSubject in pluralSubjects -> "Parmi " + article.lowercase(Locale.FRENCH) + subjectText + ", on trouve " + predicate
                    else -> article + subjectText + " est " + description.replaceFirstChar { it.lowercase(Locale.FRENCH) }
                }
                return finish(sentenceCase(sentence))
            }
        }
        return finish(sentenceCase(item))
    }

    fun format(raw: String, subject: String): String {
        val lines = raw.replace("\r\n", "\n").replace('\r', '\n').lines()
        val output = mutableListOf<String>()
        val paragraph = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                output += paragraph.joinToString(" ").replace(Regex("\\s+"), " ").trim()
                paragraph.clear()
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
                if (output.isNotEmpty() && output.last().isNotEmpty()) output += ""
                continue
            }
            val bullet = Regex("^[•▪◦]\\s*(.+)$").find(trimmed)
            if (bullet != null) {
                flushParagraph()
                paragraph += bulletToSentence(bullet.groupValues[1])
                continue
            }
            flushParagraph()
            output += trimmed
        }
        flushParagraph()

        val cleaned = output.joinToString("\n")
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
        if (cleaned.isBlank()) return raw.trim()
        return cleaned
    }
}
