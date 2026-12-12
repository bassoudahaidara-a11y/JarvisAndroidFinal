package com.bassouda.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineDialogueEngineTest {
    @Test fun expandsWhyFollowUpWithPreviousTopic() {
        assertEquals("Explique pourquoi accélération.", OfflineDialogueEngine.prepare("Et pourquoi ?", "accélération"))
    }

    @Test fun expandsExampleFollowUpWithPreviousTopic() {
        assertEquals("Donne un exemple de force.", OfflineDialogueEngine.prepare("Donne un exemple", "force"))
    }

    @Test fun expandsDefinitionFollowUpWithPreviousTopic() {
        assertEquals("Donne la définition de force.", OfflineDialogueEngine.prepare("Et sa définition ?", "force"))
    }

    @Test fun expandsUtilityFollowUpWithPreviousTopic() {
        assertEquals("Explique le rôle et l'utilité de force.", OfflineDialogueEngine.prepare("À quoi ça sert ?", "force"))
    }

    @Test fun expandsContinuationWithPreviousTopic() {
        assertEquals("Développe davantage la notion de force.", OfflineDialogueEngine.prepare("Continue, s'il te plaît", "force"))
    }

    @Test fun leavesIndependentQuestionsUnchanged() {
        val raw = "Pourquoi le ciel est-il bleu ?"
        assertEquals(raw, OfflineDialogueEngine.prepare(raw, "force"))
    }

    @Test fun leavesUnclearReferencesUnchanged() {
        val raw = "Et lui, qu'en penses-tu ?"
        assertEquals(raw, OfflineDialogueEngine.prepare(raw, "force"))
    }

    @Test fun detectsKnownFrenchConcepts() {
        val topic = OfflineDialogueEngine.detectTopic("Explique-moi la force et son rôle dans le mouvement")
        assertTrue(topic == "force" || topic == "mouvement")
    }
}
