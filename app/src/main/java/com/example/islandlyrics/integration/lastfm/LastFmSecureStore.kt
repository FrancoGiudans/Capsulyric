/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.integration.lastfm

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class LastFmSecureStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getCredentials(): LastFmCredentials = synchronized(lock) {
        LastFmCredentials(
            apiKey = readEncrypted(KEY_API_KEY).orEmpty(),
            apiSecret = readEncrypted(KEY_API_SECRET).orEmpty(),
            sessionKey = readEncrypted(KEY_SESSION_KEY),
            username = readEncrypted(KEY_USERNAME)
        )
    }

    internal fun hasBackupData(): Boolean {
        return prefs.contains(KEY_API_KEY) && prefs.contains(KEY_API_SECRET)
    }

    internal fun registerChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ): () -> Unit {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    internal fun saveApiCredentials(credentials: LastFmCredentials, expected: LastFmCredentials) = synchronized(lock) {
        check(getCredentials() == expected)
        commit {
            putCredentials(credentials)
            removePending()
        }
    }

    internal fun saveSession(
        session: LastFmApiClient.Session,
        authorization: PendingAuthorization,
        expected: LastFmCredentials,
    ) = synchronized(lock) {
        check(getCredentials() == expected && getPendingAuthorization() == authorization)
        commit {
            putCredentials(authorization.credentials.copy(sessionKey = session.key, username = session.username))
            removePending()
        }
    }

    internal fun restoreFromBackup(credentials: LastFmCredentials) = synchronized(lock) {
        require(credentials.hasApiCredentials) { "Last.fm API credentials are required" }
        commit {
            putCredentials(credentials)
            removePending()
        }
    }

    internal data class PendingAuthorization(val credentials: LastFmCredentials, val token: String) {
        override fun toString(): String = "Last.fm pending authorization"
    }

    internal fun getPendingAuthorization(): PendingAuthorization? = synchronized(lock) {
        val token = readEncrypted(KEY_PENDING_TOKEN) ?: return@synchronized null
        val active = getCredentials()
        val apiKey = readEncrypted(KEY_PENDING_API_KEY) ?: active.apiKey
        val apiSecret = readEncrypted(KEY_PENDING_API_SECRET) ?: active.apiSecret
        PendingAuthorization(LastFmCredentials(apiKey, apiSecret), token)
            .takeIf { it.credentials.hasApiCredentials }
    }

    internal fun savePendingAuthorization(
        authorization: PendingAuthorization,
        expectedCredentials: LastFmCredentials,
        expectedAuthorization: PendingAuthorization?,
    ) = synchronized(lock) {
        check(getCredentials() == expectedCredentials && getPendingAuthorization() == expectedAuthorization)
        commit {
            putEncrypted(this, KEY_PENDING_TOKEN, authorization.token)
            putEncrypted(this, KEY_PENDING_API_KEY, authorization.credentials.apiKey)
            putEncrypted(this, KEY_PENDING_API_SECRET, authorization.credentials.apiSecret)
        }
    }

    internal fun clearAll(expected: LastFmCredentials) = synchronized(lock) {
        check(getCredentials() == expected)
        commit { clear() }
    }

    private fun android.content.SharedPreferences.Editor.putCredentials(credentials: LastFmCredentials) {
        putEncrypted(this, KEY_API_KEY, credentials.apiKey.trim())
        putEncrypted(this, KEY_API_SECRET, credentials.apiSecret.trim())
        putEncrypted(this, KEY_SESSION_KEY, credentials.sessionKey.orEmpty().trim())
        putEncrypted(this, KEY_USERNAME, credentials.username.orEmpty().trim())
    }

    private fun android.content.SharedPreferences.Editor.removePending() {
        remove(KEY_PENDING_TOKEN)
        remove(KEY_PENDING_API_KEY)
        remove(KEY_PENDING_API_SECRET)
    }

    private fun commit(update: android.content.SharedPreferences.Editor.() -> Unit) {
        val previous = prefs.all
        if (!prefs.edit().apply(update).commit()) {
            prefs.edit().clear().apply {
                previous.forEach { (key, value) -> putString(key, value as? String) }
            }.commit()
            error("Could not save Last.fm credentials")
        }
    }

    private fun putEncrypted(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        value: String
    ) {
        if (value.isBlank()) {
            editor.remove(key)
        } else {
            editor.putString(key, encrypt(value))
        }
    }

    private fun readEncrypted(key: String): String? {
        val encoded = prefs.getString(key, null) ?: return null
        return runCatching { decrypt(encoded) }.getOrNull()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.size > IV_SIZE_BYTES)
        val iv = payload.copyOfRange(0, IV_SIZE_BYTES)
        val encrypted = payload.copyOfRange(IV_SIZE_BYTES, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_SIZE_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        val lock = Any()
        private const val PREFS_NAME = "LastFmSecurePrefs"
        private const val KEY_ALIAS = "capsulyric_lastfm_credentials"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE_BYTES = 12
        private const val TAG_SIZE_BITS = 128

        private const val KEY_API_KEY = "api_key"
        private const val KEY_API_SECRET = "api_secret"
        private const val KEY_SESSION_KEY = "session_key"
        private const val KEY_USERNAME = "username"
        private const val KEY_PENDING_TOKEN = "pending_token"
        private const val KEY_PENDING_API_KEY = "pending_api_key"
        private const val KEY_PENDING_API_SECRET = "pending_api_secret"
    }
}
