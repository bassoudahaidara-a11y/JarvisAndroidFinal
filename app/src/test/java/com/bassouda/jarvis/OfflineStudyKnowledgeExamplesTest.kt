package com.bassouda.jarvis

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStudyKnowledgeExamplesTest {
    @Test
    fun givesWorkedSpeedExample() {
        val answer = OfflineStudyKnowledge.solve("Donne un exemple de vitesse")
        assertNotNull(answer)
        assertTrue(answer!!.contains("100 / 20"))
        assertTrue(answer.contains("5 m/s"))
    }

    @Test
    fun recallsOhmsLawFormula() {
        val answer = OfflineStudyKnowledge.solve("Donne la formule de la loi d'Ohm")
        assertNotNull(answer)
        assertTrue(answer!!.contains("U = R × I"))
    }

    @Test
    fun givesWorkedEquationExample() {
        val answer = OfflineStudyKnowledge.solve("Montre un exemple d'équation")
        assertNotNull(answer)
        assertTrue(answer!!.contains("x = 4"))
    }

    @Test
    fun unrelatedQuestionIsNotIntercepted() {
        assertTrue(OfflineStudyKnowledge.solve("Raconte une histoire drôle") == null)
    }
}
