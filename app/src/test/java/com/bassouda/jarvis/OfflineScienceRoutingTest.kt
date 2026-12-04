package com.bassouda.jarvis

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineScienceRoutingTest {
    @Test
    fun answersScienceQuestionWithoutDeviceTools() {
        val answer = LocalBrain.handleStudyOnly("Donne un exemple de vitesse")
        assertNotNull(answer)
        assertTrue(answer!!.contains("100 / 20"))
        assertTrue(answer.contains("5 m/s"))
    }

    @Test
    fun formatsBiologyAnswersWithoutBulletMarks() {
        val answer = LocalBrain.handleStudyOnly("Explique la cellule")
        assertNotNull(answer)
        assertTrue(!answer!!.contains("•"))
        assertTrue(answer.contains("La membrane plasmique"))
    }

    @Test
    fun answersChemistryQuestionWithoutDeviceTools() {
        val answer = LocalBrain.handleStudyOnly("Calcule la masse molaire de H2O")
        assertNotNull(answer)
        assertTrue(answer!!.contains("g/mol"))
    }
}
