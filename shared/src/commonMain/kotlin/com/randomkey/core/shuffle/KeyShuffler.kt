package com.randomkey.core.shuffle

import kotlin.random.Random

/**
 * Cryptographically secure random integer source used by [FisherYatesKeyShuffler].
 * Platform implementations back this with OS CSPRNGs (`java.security.SecureRandom` on
 * Android/JVM and `SecRandomCopyBytes` on iOS).
 */
interface SecureRandomSource {
    /**
     * Returns a uniformly distributed integer in `[0, until)`.
     */
    fun nextInt(until: Int): Int
}

expect fun platformSecureRandom(): SecureRandomSource

/**
 * Adapter allowing deterministic [kotlin.random.Random] instances in unit tests.
 */
class KotlinRandomSource(private val random: Random) : SecureRandomSource {
    override fun nextInt(until: Int): Int = random.nextInt(until)
}

interface KeyShuffler {
    fun <T> shuffle(items: List<T>): List<T>
}

class FisherYatesKeyShuffler(
    private val randomSource: SecureRandomSource = platformSecureRandom()
) : KeyShuffler {

    constructor() : this(platformSecureRandom())
    constructor(random: Random) : this(KotlinRandomSource(random))

    override fun <T> shuffle(items: List<T>): List<T> {
        if (items.size <= 1) return items.toList()
        val result = items.toMutableList()
        for (i in result.lastIndex downTo 1) {
            val j = randomSource.nextInt(i + 1)
            val tmp = result[i]
            result[i] = result[j]
            result[j] = tmp
        }
        return result
    }
}
