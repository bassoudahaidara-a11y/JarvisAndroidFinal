package com.bassouda.jarvis

import org.junit.Assert.*
import org.junit.Test

class FrenchRepairTest {
    @Test fun fautes() {
        assertEquals("allume la lampe", FrenchRepair.repair("alume la lmape stp"))
        assertEquals("eteins la lampe", FrenchRepair.repair("tu peux éteind la lampe maintenant"))
        assertEquals("ouvre lampa", FrenchRepair.repair("ouvres lampa"))
        assertEquals("Explique la photosynthèse", FrenchRepair.repair("Explique la photosynthèse"))
    }
    @Test fun relances() {
        FollowUp.reset()
        FollowUp.resolve("allume la torche", 1000)
        assertEquals("eteins la lampe", FollowUp.resolve("éteins-la", 2000))
        FollowUp.resolve("monte le volume", 3000)
        assertEquals("augmente le volume", FollowUp.resolve("plus fort", 4000))
        assertEquals("augmente le volume", FollowUp.resolve("encore", 5000))
        FollowUp.reset()
        assertEquals("éteins-la", FollowUp.resolve("éteins-la", 6000))
    }
}
