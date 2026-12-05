package com.example.islandlyrics.integration.listenbrainz

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal class ListenBrainzSecureStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "ListenBrainzSecurePrefs", Context.MODE_PRIVATE
    )

    internal data class Account(val token: String, val userName: String?) {
        override fun toString(): String = "ListenBrainz account"
    }

    fun getAccount(): Account? = synchronized(lock) { readAccount() }

    fun saveVerified(
        token: String,
        userName: String,
        previousAccount: Account?,
        beforeReplace: () -> Unit = {},
    ) = synchronized(lock) {
        check(readAccount() == previousAccount) { "The ListenBrainz account changed during validation" }
        require(userName.isNotBlank())
        beforeReplace()
        writeAccount(Account(token, userName))
    }

    fun restoreFromBackup(token: String) = synchronized(lock) {
        writeAccount(Account(token, null))
    }

    fun clear(expected: Account, beforeClear: () -> Unit) = synchronized(lock) {
        check(readAccount() == expected) { "The ListenBrainz account has changed" }
        beforeClear()
        commitAccount(null)
    }

    private fun readAccount(): Account? {
        val ciphertext = prefs.getString(KEY_ACCOUNT, null) ?: return null
        return runCatching {
            val data = Base64.decode(ciphertext, Base64.NO_WRAP)
            require(data.size > IV_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, data, 0, IV_BYTES)
            )
            val decoded = JSONObject(String(cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES), Charsets.UTF_8))
            Account(
                token = decoded.getString("token").also { require(it.isNotBlank()) },
                userName = decoded.optString("user_name").takeIf(String::isNotBlank),
            )
        }.getOrNull()
    }

    private fun writeAccount(account: Account) {
        require(account.token.isNotBlank())
        val data = JSONObject().put("token", account.token).put("user_name", account.userName)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getKey())
        val ciphertext = cipher.doFinal(data.toString().toByteArray(Charsets.UTF_8))
        commitAccount(Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP))
    }

    private fun commitAccount(ciphertext: String?) {
        val previous = prefs.getString(KEY_ACCOUNT, null)
        if (!prefs.edit().putString(KEY_ACCOUNT, ciphertext).commit()) {
            // SharedPreferences updates memory even if the synchronous disk write fails.
            prefs.edit().putString(KEY_ACCOUNT, previous).commit()
            error("Could not save ListenBrainz credentials")
        }
    }

    private fun getKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        val lock = Any()
        const val KEY_ACCOUNT = "account"
        const val KEY_ALIAS = "capsulyric_listenbrainz_credentials"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
