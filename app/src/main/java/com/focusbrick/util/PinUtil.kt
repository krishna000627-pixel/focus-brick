package com.focusbrick.util

import java.security.MessageDigest

object PinUtil {
    fun hash(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun matches(pin: String, hash: String): Boolean {
        if (hash.isBlank()) return true
        return hash(pin) == hash
    }
}
