package com.bassouda.jarvis

import org.junit.Assert.*
import org.junit.Test

class NegationGestureTest {
    private fun n(s: String) = NegationGuard.isNegated(LocalBrain.normalize(s))

    @Test fun refus() = listOf("n'éteins pas la lampe", "n’allume pas la lampe", "allume pas la torche",
        "je ne veux pas que tu mettes en silencieux", "pas besoin d'ouvrir WhatsApp").forEach { assertTrue(it, n(it)) }

    @Test fun ordres() = listOf("éteins la lampe", "n'oublie pas d'allumer la lampe",
        "mets le volume plus fort").forEach { assertFalse(it, n(it)) }

    @Test fun gestes() {
        assertEquals(3, GestureCommands.parse("glisse vers la gauche 3 fois")!!.size)
        assertEquals(listOf("click_text", "scroll"), GestureCommands.parse("clique sur photos puis descends")!!.map { it.tool })
        assertNull(GestureCommands.parse("descends le volume"))
    }
}
