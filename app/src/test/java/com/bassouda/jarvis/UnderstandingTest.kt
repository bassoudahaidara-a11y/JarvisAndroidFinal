package com.bassouda.jarvis

import org.junit.Assert.*
import org.junit.Test

class UnderstandingTest {
    @Test fun doubleOrdre() {
        assertEquals(listOf("allume la lampe", "baisse le son"), MultiCommand.split("alume la lampe et baisse le son"))
        assertNull(MultiCommand.split("ouvre photos et vidéos"))
    }
    @Test fun projetEtCode() {
        val r = ProjectUnderstanding.solve("Je veux une application pour vendre mes brochures, il doit garder les prix, et aussi elle marche sans internet")
        assertTrue("projet", r!!.contains("2. elle marche sans internet"))
        assertTrue("python", CodeKnowledge.solve("explique la boucle for en python")!!.contains("range"))
        assertNull(CodeKnowledge.solve("la fonction affine"))
    }
}
