package com.example.data.local

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM authenticated encryption at rest for user-exported backups and sensitive local data.
 * Uses pure-Kotlin Base64 for full minSdk 24 and JVM unit-test compatibility.
 */
object LocalCryptoVault {

    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 65_536
    private const val PREFIX = "UCHQUR_ENC_V1:"

    private val secureRandom = SecureRandom()
    private const val BASE64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encrypt(plaintext: String, passphrase: String): String {
        require(passphrase.length >= 4) { "مەخپىي سۆز كەم دېگەندە 4 ھەرپ بولۇشى كېرەك" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }
        val secretKey = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(SALT_BYTES + IV_BYTES + ciphertext.size)
        System.arraycopy(salt, 0, combined, 0, SALT_BYTES)
        System.arraycopy(iv, 0, combined, SALT_BYTES, IV_BYTES)
        System.arraycopy(ciphertext, 0, combined, SALT_BYTES + IV_BYTES, ciphertext.size)

        return PREFIX + encodeBase64(combined)
    }

    fun decrypt(payload: String, passphrase: String): String {
        require(payload.startsWith(PREFIX)) { "مەخپىيلەشتۈرۈلگەن فورمات توغرا ئەمەس" }
        val raw = decodeBase64(payload.removePrefix(PREFIX))
        require(raw.size > SALT_BYTES + IV_BYTES) { "مەخپىيلەشتۈرۈلگەن سانلىق مەلۇمات بۇزۇلغان" }

        val salt = raw.copyOfRange(0, SALT_BYTES)
        val iv = raw.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
        val ciphertext = raw.copyOfRange(SALT_BYTES + IV_BYTES, raw.size)
        val secretKey = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    internal fun encodeBase64(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val hasB2 = i + 2 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0
            out.append(BASE64_CHARS[b0 ushr 2])
            out.append(BASE64_CHARS[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (hasB1) BASE64_CHARS[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (hasB2) BASE64_CHARS[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    internal fun decodeBase64(input: String): ByteArray {
        val cleaned = input.filterNot { it.isWhitespace() }
        require(cleaned.length % 4 == 0) { "Base64 سانلىق مەلۇماتى ناتوغرا" }
        val out = ArrayList<Byte>((cleaned.length / 4) * 3)
        var i = 0
        while (i < cleaned.length) {
            val c0 = BASE64_CHARS.indexOf(cleaned[i])
            val c1 = BASE64_CHARS.indexOf(cleaned[i + 1])
            val c2 = if (cleaned[i + 2] == '=') -1 else BASE64_CHARS.indexOf(cleaned[i + 2])
            val c3 = if (cleaned[i + 3] == '=') -1 else BASE64_CHARS.indexOf(cleaned[i + 3])
            require(c0 >= 0 && c1 >= 0) { "Base64 ھەرپى ناتوغرا" }
            out.add(((c0 shl 2) or (c1 ushr 4)).toByte())
            if (c2 >= 0) out.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
            if (c3 >= 0) out.add((((c2 and 0x03) shl 6) or c3).toByte())
            i += 4
        }
        return out.toByteArray()
    }
}
