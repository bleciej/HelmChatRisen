package dev.communicator.helmchatrisen.ui.home

import java.security.SecureRandom
import java.util.Random

/**
 * Creates recognizable room names from three hyphen-separated English words and a random digit.
 */
object RoomNameGenerator {
    private const val NAME_LENGTH = 25
    private const val SEPARATOR = "-"
    private const val SEPARATOR_COUNT = 2
    private const val DIGIT_LENGTH = 1
    private const val WORD_LENGTH = NAME_LENGTH - SEPARATOR_COUNT - DIGIT_LENGTH
    private const val DIGIT_COUNT = 10

    private val ADJECTIVES_BY_LENGTH = mapOf(
        5 to listOf(
            "Brave", "Quiet", "Swift", "Magic", "Fresh", "Green",
            "Proud", "Sharp", "Sweet", "Solar", "Lunar", "Rapid",
        ),
        6 to listOf(
            "Golden", "Silver", "Cosmic", "Serene", "Stormy", "Bright",
            "Mellow", "Gentle", "Simple", "Subtle", "Daring", "Mystic", "Famous",
        ),
        7 to listOf(
            "Radiant", "Endless", "Perfect", "Dynamic", "Elegant",
            "Vibrant", "Fearful", "Restful", "Serious", "Curious",
        ),
        8 to listOf(
            "Mountain", "Midnight", "Electric", "Peaceful", "Fearless", "Timeless",
            "Glorious", "Majestic", "Restless", "Powerful", "Graceful", "Dazzling",
        ),
        9 to listOf(
            "Beautiful", "Wonderful", "Dangerous", "Fantastic", "Delicious",
            "Admirable", "Thrilling", "Ravishing", "Luxurious", "Nostalgic", "Vivacious",
        ),
    )

    private val NOUNS_BY_LENGTH = mapOf(
        5 to listOf(
            "Roads", "Rocks", "Stars", "Trips", "Boots", "Flags",
            "Gears", "Songs", "Rides", "Camps", "Bikes", "Beams", "Flame",
        ),
        6 to listOf(
            "Riders", "Routes", "Ribbon", "Cruise", "Circle", "Valley",
            "Forest", "Desert", "Bridge", "Castle", "Pilots", "Cabins", "Lights",
        ),
        7 to listOf(
            "Sunsets", "Friends", "Engines", "Ribbons", "Helmets", "Tunnels", "Signals",
            "Highway", "Journey", "Horizon", "Weekend", "Compass", "Thunder", "Silence",
        ),
        8 to listOf(
            "Horizons", "Highways", "Journeys", "Sunrises", "Mornings", "Evenings",
            "Weekends", "Sunshine", "Roadside", "Wildlife", "Miracles", "Moonrise",
        ),
        9 to listOf(
            "Explorers", "Compasses", "Crossings", "Highlands", "Backroads",
            "Lightning", "Wanderers", "Passports", "Champions", "Motorways",
        ),
        10 to listOf(
            "Motorcycle", "Companions", "Crossroads", "Moonlights", "Starlights",
            "Nightfalls", "Pilgrimage", "Adventures", "Landscapes",
        ),
    )

    private val WORD_TRIPLES: List<Triple<String, String, String>> =
        ADJECTIVES_BY_LENGTH.flatMap { (firstLength, firstWords) ->
            ADJECTIVES_BY_LENGTH.flatMap { (secondLength, secondWords) ->
                NOUNS_BY_LENGTH[WORD_LENGTH - firstLength - secondLength]
                    ?.flatMap { noun ->
                        firstWords.flatMap { first ->
                            secondWords.filter { it != first }
                                .map { second -> Triple(first, second, noun) }
                        }
                    }
                    .orEmpty()
            }
        }

    private val secureRandom = SecureRandom()

    /**
     * Returns a fresh random room name suitable for a Jitsi URL path.
     *
     * @return a 25-character name of three hyphen-separated English words followed by a digit 0-9.
     */
    fun generate(): String = generate(secureRandom)

    /**
     * Returns a room name generated from the supplied [random] source.
     *
     * @param random source used to pick the word triple and the trailing digit.
     * @return a 25-character name of three hyphen-separated English words followed by a digit 0-9.
     */
    internal fun generate(random: Random): String {
        val (first, second, noun) = WORD_TRIPLES[random.nextInt(WORD_TRIPLES.size)]
        val digit = random.nextInt(DIGIT_COUNT)
        return "$first$SEPARATOR$second$SEPARATOR$noun$digit"
    }

    /**
     * Returns all adjective and noun words available to the generator.
     *
     * @return the adjective list followed by the noun list.
     */
    internal fun availableWords(): Pair<List<String>, List<String>> =
        ADJECTIVES_BY_LENGTH.values.flatten() to NOUNS_BY_LENGTH.values.flatten()
}
