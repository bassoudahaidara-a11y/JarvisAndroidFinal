package com.bassouda.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchPragmaticsTest {
    @Test fun detectsPoliteIndirectRequests() {
        val result = FrenchPragmatics.analyze("Est-ce que tu pourrais m'expliquer la force ?")
        assertTrue(result.isIndirectRequest)
        assertEquals("demande_indirecte", result.intent)
    }

    @Test fun detectsNegationWithNePas() {
        assertTrue(FrenchPragmatics.analyze("N'allume pas la lampe").negated)
    }

    @Test fun detectsNegationWithoutNe() {
        assertTrue(FrenchPragmatics.analyze("Pas maintenant").negated)
        assertTrue(FrenchPragmatics.analyze("Fais cela sans bruit").negated)
    }

    @Test fun doesNotMarkPositiveInstructionAsNegated() {
        assertFalse(FrenchPragmatics.analyze("Allume la lampe maintenant").negated)
    }

    @Test fun doesNotConfuseAdditionWithNegation() {
        assertFalse(FrenchPragmatics.analyze("De plus, allume la lampe").negated)
        assertFalse(FrenchPragmatics.analyze("Sans doute, il viendra").negated)
    }

    @Test fun detectsStandaloneNegativeWords() {
        assertTrue(FrenchPragmatics.analyze("Je ne veux plus attendre").negated)
        assertTrue(FrenchPragmatics.analyze("Aucun élève n'est absent").negated)
    }

    @Test fun identifiesCauseAndOppositionConnectors() {
        val result = FrenchPragmatics.analyze("Je révise parce que j'ai un examen, mais je suis fatigué.")
        assertTrue(result.connectors.contains("cause"))
        assertTrue(result.connectors.contains("opposition"))
    }
}
