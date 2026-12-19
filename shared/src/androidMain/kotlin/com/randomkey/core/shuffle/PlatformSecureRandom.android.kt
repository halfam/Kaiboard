package com.randomkey.core.shuffle

import java.security.SecureRandom

private class AndroidSecureRandomSource : SecureRandomSource {
    private val secureRandom = SecureRandom()

    override fun nextInt(until: Int): Int {
        require(until > 0) { "until must be positive: $until" }
        return secureRandom.nextInt(until)
    }
}

actual fun platformSecureRandom(): SecureRandomSource = AndroidSecureRandomSource()
