package com.nuvio.tv.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/** The small PIN space stays protected by a device-local, non-exportable key. */
internal object LocalProfilePinVerifier {
    private const val PROVIDER = "AndroidKeyStore"
    private const val ALIAS = "aetherio.local_profile_pin"

    fun create(profileId: Int, pin: String): String =
        Base64.encodeToString(digest(profileId, pin, allowKeyCreation = true), Base64.NO_WRAP)

    fun matches(profileId: Int, pin: String, stored: String): Boolean =
        MessageDigest.isEqual(
            Base64.decode(stored, Base64.NO_WRAP),
            digest(profileId, pin, allowKeyCreation = false)
        )

    private fun digest(profileId: Int, pin: String, allowKeyCreation: Boolean): ByteArray {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val key = store.getKey(ALIAS, null) as? SecretKey ?: run {
            check(allowKeyCreation) { "Profile PIN key is unavailable" }
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, PROVIDER).run {
                init(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generateKey()
            }
        }
        return Mac.getInstance("HmacSHA256").run {
            init(key)
            doFinal("$profileId:$pin".toByteArray(Charsets.UTF_8))
        }
    }
}
