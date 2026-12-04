package com.bassouda.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyResponseFormatterTest {
    @Test
    fun turnsBiologyBulletsIntoCompleteFrenchSentences() {
        val raw = """
            La cellule
            Principales parties :
            • Membrane plasmique : délimite la cellule et régule les échanges.
            • Cytoplasme : milieu où se déroulent de nombreuses réactions.
            • ADN : molécule qui porte l'information génétique.
        """.trimIndent()

        val answer = StudyResponseFormatter.format(raw, "biologie")

        assertTrue(answer.contains("La membrane plasmique délimite la cellule"))
        assertTrue(answer.contains("Le cytoplasme est un milieu"))
        assertTrue(answer.contains("L'ADN est une molécule"))
        assertFalse(answer.contains("•"))
    }

    @Test
    fun preservesFormulasAndCalculationSigns() {
        val raw = "Formule : v = d / t\nApplication : v = 100 / 20 = 5 m/s"
        val answer = StudyResponseFormatter.format(raw, "physique")

        assertTrue(answer.contains("v = d / t"))
        assertTrue(answer.contains("100 / 20 = 5 m/s"))
    }

    @Test
    fun keepsParagraphsReadableAndRemovesExtraBlankLines() {
        val raw = "Définition\n\n\nLa vitesse mesure un déplacement.\n"
        val answer = StudyResponseFormatter.format(raw, "physique")

        assertTrue(answer.contains("Définition\n\nLa vitesse"))
        assertFalse(answer.contains("\n\n\n"))
    }
}
