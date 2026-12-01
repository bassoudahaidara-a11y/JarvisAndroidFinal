package com.bassouda.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineFrenchUnderstandingTest {
    @Test fun understandsCommonFrenchDefinitionQuestions() {
        val force = OfflineStudyKnowledge.solve("Qu'est-ce que la force ?")
        assertTrue(force != null && force.contains("newtons"))

        val acceleration = OfflineStudyKnowledge.solve("Explique-moi l'accélération")
        assertTrue(acceleration != null && acceleration.contains("variation de la vitesse"))
    }

    @Test fun understandsNewtonLawQuestionsOffline() {
        val answer = OfflineStudyKnowledge.solve("Donne-moi la définition de la deuxième loi de Newton")
        assertTrue(answer != null && answer.contains("ΣF = m"))
    }

    @Test fun unknownWordsCanBeRemovedOnlyForRecognizedStudyTopics() {
        val candidates = OfflinePhraseInterpreter.candidates(
            "Explique-moi cette force zorbax quantique"
        )
        assertTrue(candidates.size >= 2)
        assertTrue(candidates.any { it.contains("force") })
        assertTrue(candidates.any { OfflinePhraseInterpreter.hasStudySignal(it) })
    }

    @Test fun ordinaryUnknownSentenceDoesNotBecomeAStudyRequest() {
        assertFalse(OfflinePhraseInterpreter.hasStudySignal(
            "bonjour zorbax comment va cette chose"
        ))
    }
}
