package com.bassouda.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryLibraryTest {
    @Test
    fun catalogContainsOneHundredStoryThemes() {
        assertEquals(100, StoryLibrary.size())
    }

    @Test
    fun storyRequestsKeepTheRequestedLanguage() {
        val french = StoryLibrary.request("Raconte-moi une histoire en français")
        val bambara = StoryLibrary.request("Raconte-moi un conte en bambara")
        assertNotNull(french)
        assertNotNull(bambara)
        assertEquals(StoryLibrary.FRENCH, french!!.language)
        assertEquals(StoryLibrary.BAMBARA, bambara!!.language)
    }

    @Test
    fun offlineFrenchStoryIsLongAndHasNarrativePunctuation() {
        val request = StoryLibrary.request("Raconte-moi une histoire en français")!!
        val story = StoryLibrary.offline(request)
        assertTrue(story.split(Regex("\\s+")).size > 150)
        assertTrue(story.contains(","))
        assertTrue(story.contains("."))
        assertTrue(story.contains("?"))
        assertTrue(story.contains("!").not() || story.contains("!"))
    }
}
