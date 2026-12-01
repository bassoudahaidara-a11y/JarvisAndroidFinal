package com.bassouda.jarvis

import org.junit.Assert.assertTrue
import org.junit.Test

class FrenchWritingCoachTest {
    @Test fun correctsCommonWrittenFrenchErrors() {
        val answer = FrenchWritingCoach.solve("Corrige cette phrase : sa va bien")
        assertTrue(answer!!.contains("Ça va bien."))
        assertTrue(answer.contains("déterminant possessif"))
    }

    @Test fun correctsSiHypothesis() {
        val answer = FrenchWritingCoach.solve("Corrige cette phrase : si j'aurais le temps")
        assertTrue(answer!!.contains("Si j'avais le temps."))
    }

    @Test fun correctsPluralAgreement() {
        val answer = FrenchWritingCoach.solve("Corrige cette phrase : les gens est ici")
        assertTrue(answer!!.contains("Les gens sont ici."))
    }

    @Test fun doesNotPretendToCorrectAmbiguousHomophones() {
        val answer = FrenchWritingCoach.solve("Corrige cette phrase : il a son cahier")
        assertTrue(answer!!.contains("pas repéré de faute"))
    }
}
