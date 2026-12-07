package com.h7night.tore.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

internal class WebDavConnection(
    val address: String = "",
    val username: String = "",
    val password: String = "",
)

@Singleton
internal class WebDavConnectionStore @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("webdav_connection", Context.MODE_PRIVATE)

    @Synchronized
    fun load(): WebDavConnection {
        val values = preferences.all
        val password = (values["password"] as? String)?.let(::decrypt).orEmpty()
        return WebDavConnection(
            address = (values["address"] as? String).orEmpty(),
            username = (values["username"] as? String).orEmpty(),
            password = password,
        )
    }

    @Synchronized
    fun save(address: String, username: String, password: String) {
        val editor = preferences.edit().putString("address", address.trim()).putString("username", username)
        if (password.isEmpty()) editor.remove("password")
        else editor.putString("password", encrypt(password))
        check(editor.commit()) { "Could not save WebDAV connection" }
    }

    private fun encrypt(password: String): String {
        val store = KeyStore.getInstance(KEY_STORE).apply { load(null) }
        val key = store.getKey(KEY_ALIAS, null) as? SecretKey ?: newKey()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
        check(cipher.iv.size == IV_BYTES)
        val ciphertext = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipher.iv + ciphertext)
    }

    private fun decrypt(encoded: String): String {
        val data = Base64.getDecoder().decode(encoded)
        check(data.size >= IV_BYTES + TAG_BITS / 8)
        val store = KeyStore.getInstance(KEY_STORE).apply { load(null) }
        val key = checkNotNull(store.getKey(KEY_ALIAS, null) as? SecretKey)
        val parameters = GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key, parameters) }
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES).toString(Charsets.UTF_8)
    }

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE).run {
        init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        generateKey()
    }

    private companion object {
        const val KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "tore_webdav_password"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
