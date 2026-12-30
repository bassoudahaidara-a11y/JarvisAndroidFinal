package com.bassouda.jarvis

import org.junit.Assert.*
import org.junit.Test

class StoryMakerTest {
    @Test fun contes() {
        val c = StoryMaker.solve("raconte un conte avec la tortue et le singe", 0)!!
        assertTrue("animaux", c.contains("la tortue") && c.contains("le singe") && c.contains("Morale"))
        assertNull(StoryMaker.solve("raconte une histoire"))
    }
}
