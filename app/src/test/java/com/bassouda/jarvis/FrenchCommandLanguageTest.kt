package com.bassouda.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchCommandLanguageTest {
    @Test fun understandsDifferentSpokenTimeQuestions() {
        val phrases = listOf(
            "Il fait quel heure ?",
            "Il fait quelle heure ?",
            "Il est quelle heure ?",
            "Quelle heure il est ?",
            "Tu as l'heure ?",
            "Donne-moi l'heure",
            "Est-ce que tu peux me dire l'heure ?"
        )
        phrases.forEach { phrase ->
            assertTrue("Phrase non reconnue : $phrase", FrenchCommandLanguage.isTimeQuestion(phrase))
            assertEquals("quelle heure est il", FrenchCommandLanguage.toCommand(phrase))
        }
    }

    @Test fun keepsUnknownWordsOutOfTheWayWithoutChangingTheKnownIntent() {
        val candidates = OfflinePhraseInterpreter.candidates(
            "Explique-moi la force avec ce terme inventé"
        )
        assertTrue(candidates.any {
            it.contains("force") && OfflinePhraseInterpreter.hasStudySignal(it)
        })
    }

    @Test fun answersBasicScienceQuestionsOffline() {
        assertTrue(OfflineStudyKnowledge.solve("Explique-moi la force")!!.contains("newtons"))
        assertTrue(OfflineStudyKnowledge.solve("C'est quoi l'accélération ?")!!.contains("accélération"))
        assertTrue(OfflineStudyKnowledge.solve("Qu'est-ce que la deuxième loi de Newton ?")!!.contains("ΣF"))
    }
}
