package com.example.islandlyrics.feature.lastfm

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val listeningSyncTargets = listOf(
    AppPreferences.Keys.LASTFM_ENABLED to R.string.lastfm_platform,
    AppPreferences.Keys.LISTENBRAINZ_ENABLED to R.string.listenbrainz_platform,
)

@Composable
internal fun rememberListeningSyncSettingsState(): ListeningSyncSettingsState {
    val context = LocalContext.current.applicationContext
    val state = remember(context) { ListeningSyncSettingsState(context) }
    DisposableEffect(state) {
        val prefs = AppPreferences.of(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == AppPreferences.Keys.LISTENING_SYNC_ENABLED ||
                key == AppPreferences.Keys.LASTFM_ENABLED || key == AppPreferences.Keys.LISTENBRAINZ_ENABLED ||
                key == OfflineModeManager.KEY_FULLY_OFFLINE_MODE
            ) state.refreshPreferences()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(state) { state.loadAccount() }
    return state
}

internal class ListeningSyncSettingsState(
    private val context: Context,
    private val api: ListenBrainzApiClient = ListenBrainzApiClient { !OfflineModeManager.isEnabled(context) },
) {
    private val prefs = AppPreferences.of(context)
    private val store = ListenBrainzSecureStore(context)

    var enabled by mutableStateOf(AppPreferences.isListeningSyncEnabled(prefs))
        private set
    var offline by mutableStateOf(OfflineModeManager.isEnabled(context))
        private set
    private var lastFmSelected by mutableStateOf(AppPreferences.isLastFmEnabled(prefs))
    private var listenBrainzSelected by mutableStateOf(AppPreferences.isListenBrainzEnabled(prefs))

    var account by mutableStateOf<ListenBrainzSecureStore.Account?>(null)
        private set
    var token by mutableStateOf("")
    var busy by mutableStateOf(true)
        private set

    fun refreshPreferences() {
        enabled = AppPreferences.isListeningSyncEnabled(prefs)
        offline = OfflineModeManager.isEnabled(context)
        lastFmSelected = AppPreferences.isLastFmEnabled(prefs)
        listenBrainzSelected = AppPreferences.isListenBrainzEnabled(prefs)
    }

    fun setSyncEnabled(value: Boolean) {
        if (value && OfflineModeManager.isEnabled(context)) return
        prefs.edit { putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, value) }
        refreshPreferences()
    }

    fun isSelected(key: String): Boolean =
        if (key == AppPreferences.Keys.LASTFM_ENABLED) lastFmSelected else listenBrainzSelected

    fun setTarget(key: String, value: Boolean) {
        AppPreferences.setListeningSyncTarget(prefs, key, value)
        refreshPreferences()
    }

    suspend fun loadAccount() {
        account = withContext(Dispatchers.IO) { store.getAccount() }
        busy = false
    }

    suspend fun connect(): Boolean {
        val value = token.trim().ifEmpty { account?.token.orEmpty() }
        if (busy || value.isBlank() || OfflineModeManager.isEnabled(context)) return false
        val previous = account
        busy = true
        try {
            val userName = api.validateToken(value).getOrElse { return false }
            withContext(Dispatchers.IO) { store.saveVerified(value, userName, previous) }
            account = ListenBrainzSecureStore.Account(value, userName)
            token = ""
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        } finally {
            busy = false
        }
    }

    suspend fun disconnect(): Boolean {
        if (busy) return false
        busy = true
        try {
            withContext(Dispatchers.IO) { store.clear() }
            account = null
            token = ""
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        } finally {
            busy = false
        }
    }
}

@Composable
internal fun listenBrainzConnectionLabel(account: ListenBrainzSecureStore.Account?): String {
    val userName = account?.userName
    return when {
        userName != null -> stringResource(R.string.lastfm_connected_as, userName)
        account != null -> stringResource(R.string.listenbrainz_pending_validation)
        else -> stringResource(R.string.lastfm_not_connected)
    }
}
