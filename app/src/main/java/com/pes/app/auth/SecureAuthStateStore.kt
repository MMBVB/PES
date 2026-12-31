package com.pes.app.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import net.openid.appauth.AuthState
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Persists AppAuth state only after AES-GCM encryption with an AndroidKeyStore key. */
class SecureAuthStateStore(context: Context) {
    private val preferences = context.getSharedPreferences("pes_secure_session", Context.MODE_PRIVATE)
    private val alias = "pes.oidc.authstate.aes"

    @Synchronized fun read(): AuthState? = runCatching {
        val encoded = preferences.getString("auth_state", null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size > 12) { "Invalid encrypted session" }
        val iv = bytes.copyOfRange(0, 12)
        val ciphertext = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        AuthState.jsonDeserialize(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
    }.getOrNull()

    @Synchronized fun write(state: AuthState?) {
        if (state == null) {
            preferences.edit().remove("auth_state").remove("pending_auth_state").apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(state.jsonSerialize().toString().toByteArray(Charsets.UTF_8))
        preferences.edit().putString("auth_state", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }


    /** Persists the OIDC state nonce so an authorization callback can survive Activity/process recreation. */
    @Synchronized fun readPendingAuthorizationState(): String? = runCatching {
        val encoded = preferences.getString("pending_auth_state", null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size > 12) { "Invalid encrypted authorization state" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
    }.getOrNull()

    @Synchronized fun writePendingAuthorizationState(state: String?) {
        if (state.isNullOrBlank()) {
            preferences.edit().remove("pending_auth_state").apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(state.toByteArray(Charsets.UTF_8))
        preferences.edit().putString("pending_auth_state", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
