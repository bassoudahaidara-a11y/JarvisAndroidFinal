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

    @Test fun leavesIndependentQuestionsUnchanged() {
        val raw = "Pourquoi le ciel est-il bleu ?"
        assertEquals(raw, OfflineDialogueEngine.prepare(raw, "force"))
    }

    @Test fun detectsKnownFrenchConcepts() {
        val topic = OfflineDialogueEngine.detectTopic("Explique-moi la force et son rôle dans le mouvement")
        assertTrue(topic == "force" || topic == "mouvement")
    }
}
