package com.noxproject.noxgarage.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Only a salted, deliberately slow hash of the PIN is kept. */
object Pin {
    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()

    fun hash(pin: String, salt: String): String = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(PBEKeySpec(pin.toCharArray(), salt.toByteArray(), 60_000, 256)).encoded.hex()

    fun matches(pin: String, salt: String, hash: String): Boolean =
        MessageDigest.isEqual(hash(pin, salt).toByteArray(), hash.toByteArray())

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
}
