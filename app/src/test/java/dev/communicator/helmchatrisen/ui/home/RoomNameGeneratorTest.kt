package dev.communicator.helmchatrisen.ui.home

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies that generated room names are recognizable, hyphenated three-word names.
 */
class RoomNameGeneratorTest {
    private val namePattern = Regex("[A-Z][a-z]+-[A-Z][a-z]+-[A-Z][a-z]+[0-9]")
    private val availableWords = RoomNameGenerator.availableWords()
    private val adjectives = availableWords.first
    private val nouns = availableWords.second

    /**
     * Ensures every generated name is 25 characters and uses the expected alphabet.
     */
    @Test
    fun generate_returnsOnlyAsciiLettersHyphensAndDigit() {
        val random = Random(20261129L)

        repeat(100) {
            val name = RoomNameGenerator.generate(random)
            assertTrue(namePattern.matches(name))
            assertEquals(25, name.length)
        }
    }

    /**
     * Ensures the generator builds names from three known English words.
     */
    @Test
    fun generate_usesThreeKnownWords() {
        val random = Random(42L)

        repeat(100) {
            val parts = RoomNameGenerator.generate(random).split('-')
            val words = listOf(parts[0], parts[1], parts[2].dropLast(1))

            assertEquals(3, parts.size)
            assertTrue(words[0] in adjectives)
            assertTrue(words[1] in adjectives)
            assertTrue(words[2] in nouns)
            assertTrue(words[0] != words[1])
        }
    }

    /**
     * Ensures the trailing digit is random rather than a fixed suffix.
     */
    @Test
    fun generate_appendsRandomDigit() {
        val random = Random(42L)
        val suffixes = List(100) { RoomNameGenerator.generate(random).last().toString() }

        assertTrue(suffixes.all { it.length == 1 && it[0] in '0'..'9' })
        assertTrue(suffixes.toSet().size > 1)
    }

    /**
     * Ensures both word lists provide at least 20 recognizable alternatives.
     */
    @Test
    fun generate_hasAtLeastTwentyWordsPerList() {
        assertTrue(adjectives.size >= 20)
        assertTrue(nouns.size >= 20)
    }

    /**
     * Ensures the generator draws from both upper- and lowercase letters.
     */
    @Test
    fun generate_usesBothLetterCases() {
        val random = Random(42L)
        val generatedLetters = List(100) { RoomNameGenerator.generate(random) }.joinToString("")

        assertTrue(generatedLetters.any { it in 'A'..'Z' })
        assertTrue(generatedLetters.any { it in 'a'..'z' })
    }
}
