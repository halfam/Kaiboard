@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.randomkey.core.shuffle

import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

private class IosSecureRandomSource : SecureRandomSource {

    override fun nextInt(until: Int): Int {
        require(until > 0) { "until must be positive: $until" }
        val bound = until.toUInt()
        // Rejection sampling to avoid modulo bias
        val threshold = (UInt.MAX_VALUE - bound + 1u) % bound
        while (true) {
            val sample = nextUInt32()
            if (sample >= threshold) {
                return (sample % bound).toInt()
            }
        }
    }

    private fun nextUInt32(): UInt = memScoped {
        val value = alloc<UIntVar>()
        val status = SecRandomCopyBytes(kSecRandomDefault, 4u, value.ptr)
        check(status == errSecSuccess) { "SecRandomCopyBytes failed with status $status" }
        value.value
    }
}

actual fun platformSecureRandom(): SecureRandomSource = IosSecureRandomSource()
