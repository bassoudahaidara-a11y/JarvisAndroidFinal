package com.bassouda.jarvis

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStoryLibraryTest {
    @Test
    fun listsAvailableStories() {
        val answer = OfflineStoryLibrary.respond("Montre-moi la liste des contes")
        assertNotNull(answer)
        assertTrue(answer!!.contains("Le baobab et la calebasse"))
        assertTrue(answer.contains("La petite lampe du village"))
    }

    @Test
    fun returnsBambaraStoryWhenRequested() {
        val answer = OfflineStoryLibrary.respond("Raconte le conte du baobab en bamanankan")
        assertNotNull(answer)
        assertTrue(answer!!.contains("BAMANANKAN"))
        assertTrue(answer.contains("Awa"))
        assertTrue(!answer.contains("FRANÇAIS"))
    }

    @Test
    fun returnsFrenchStoryWhenRequested() {
        val answer = OfflineStoryLibrary.respond("Raconte le deuxième conte en français")
        assertNotNull(answer)
        assertTrue(answer!!.contains("FRANÇAIS"))
        assertTrue(answer.contains("Le lièvre"))
        assertTrue(!answer.contains("BAMANANKAN"))
    }

    @Test
    fun genericStoryRequestReturnsBothLanguages() {
        val answer = OfflineStoryLibrary.respond("Raconte-moi un long conte")
        assertNotNull(answer)
        assertTrue(answer!!.contains("FRANÇAIS"))
        assertTrue(answer.contains("BAMANANKAN"))
        assertTrue(answer.contains("Morale"))
    }

    @Test
    fun unrelatedRequestIsNotIntercepted() {
        assertNull(OfflineStoryLibrary.respond("Quelle est la formule de la vitesse ?"))
    }
}
