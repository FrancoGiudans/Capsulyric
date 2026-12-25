/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.integration.listenbrainz

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.scrobble.ListeningSyncReadRepository
import com.example.islandlyrics.integration.scrobble.LocalListeningHistoryRepository
import com.example.islandlyrics.integration.scrobble.LocalListeningEvent
import com.example.islandlyrics.integration.scrobble.HISTORY_REVIEW_SECONDS
import com.example.islandlyrics.integration.scrobble.listeningAccountKey
import com.example.islandlyrics.integration.scrobble.resemblesHistoryTrack
import com.example.islandlyrics.rules.ParserRuleHelper
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ListenBrainzUploads private constructor(private val context: Context) {
    private val prefs = AppPreferences.of(context)
    private val accounts = ListenBrainzSecureStore(context)
    private val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
    private val jobs = requireNotNull(context.getSystemService(JobScheduler::class.java))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val api = ListenBrainzApiClient(networkAllowed = ::uploadsEnabled)
    val pending = ListenBrainzPendingQueue(File(context.noBackupFilesDir, "listening_sync/listenbrainz_uploads"))

    private val scheduling = Any()
    private var jobRunning = false
    private var recheckOnFinish = false
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key in uploadPreferenceKeys) schedule(replace = true)
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    fun hasValidatedNetwork(): Boolean = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    private fun uploadsEnabled(): Boolean = AppPreferences.isListeningSyncEnabled(prefs) &&
        AppPreferences.isListenBrainzEnabled(prefs) && prefs.getBoolean("service_enabled", true) &&
        !AppPreferences.isOfflineModeEnabled(prefs)

    private fun currentAccount(): ListenBrainzSecureStore.Account? =
        accounts.getAccount()?.takeIf { uploadsEnabled() && it.userName != null }

    private fun eligible(entry: PendingListenBrainzListen): Boolean = entry.phase != PendingListenPhase.REJECTED &&
        ParserRuleHelper.getRuleForPackage(context, entry.playerPackage)?.useListenBrainzScrobble == true

    fun enqueue(account: ListenBrainzSecureStore.Account, entry: PendingListenBrainzListen): Boolean {
        if (currentAccount() != account || !eligible(entry)) return false
        return pending.enqueue(requireNotNull(account.userName), entry)
    }

    suspend fun deliverQueued(
        account: ListenBrainzSecureStore.Account,
        entry: PendingListenBrainzListen,
        onAccepted: () -> Unit,
    ) {
        schedule(replace = true)
        if (hasValidatedNetwork()) deliver(account, entry.id, api, onAccepted)
    }

    fun schedule(replace: Boolean = false) {
        scope.launch {
            try {
                val user = currentAccount()?.userName ?: return@launch
                if (pending.records(user).none(::eligible)) return@launch
                synchronized(scheduling) {
                    if (jobRunning) {
                        recheckOnFinish = true
                    } else if (replace || jobs.getPendingJob(JOB_ID) == null) {
                        val job = JobInfo.Builder(JOB_ID, ComponentName(context, ListenBrainzUploadJobService::class.java))
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                            .build()
                        check(jobs.schedule(job) == JobScheduler.RESULT_SUCCESS)
                    }
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                AppLogger.getInstance().e("ListenBrainz", "Could not schedule pending listens")
            }
        }
    }

    fun jobStarted() = synchronized(scheduling) {
        jobRunning = true
        recheckOnFinish = false
    }

    fun jobFinished(retry: Boolean, finish: (Boolean) -> Unit) = synchronized(scheduling) {
        jobRunning = false
        finish(retry || recheckOnFinish)
        recheckOnFinish = false
    }

    suspend fun runJob(network: Network?): Boolean {
        val account = currentAccount() ?: return false
        val user = requireNotNull(account.userName)
        if (network != null) {
            val networkApi = ListenBrainzApiClient.onNetwork(network, ::uploadsEnabled)
            for (entry in pending.records(user)) {
                if (!eligible(entry)) continue
                if (currentAccount() != account) return false
                deliver(account, entry.id, networkApi)
            }
        }
        return currentAccount() == account && pending.records(user).any(::eligible)
    }

    private suspend fun deliver(
        account: ListenBrainzSecureStore.Account,
        id: String,
        client: ListenBrainzApiClient,
        onAccepted: () -> Unit = {},
    ) {
        val user = requireNotNull(account.userName)
        fun allowed(entry: PendingListenBrainzListen) = uploadsEnabled() && accounts.getAccount() == account && eligible(entry)
        pending.process(
            user = user,
            id = id,
            canSend = ::allowed,
            submit = { entry ->
                client.submit(account.token, entry.track.title, entry.track.artist, entry.track.album,
                    entry.durationMs, entry.listenedAt) { allowed(entry) }
            },
            readBack = { before ->
                client.listens(account.token, user, before, PENDING_LISTEN_VERIFICATION_LIMIT) {
                    uploadsEnabled() && accounts.getAccount() == account
                }
            },
            confirm = { record -> ListeningSyncReadRepository.of(context).confirmSubmittedListen(account, record) },
            historyConflict = { entry ->
                val event = entry.toTransferEvent()
                pending.historyRecords(user).any {
                    kotlin.math.abs(it.at - event.at) <= HISTORY_REVIEW_SECONDS && resemblesHistoryTrack(it.event, event)
                } || LocalListeningHistoryRepository.of(context).hasBrainzTransferLink(listeningAccountKey(user), event)
            },
            onAccepted = onAccepted,
        )
    }

    companion object {
        private const val JOB_ID = 0x4C425A
        private val uploadPreferenceKeys = setOf(
            AppPreferences.Keys.LISTENING_SYNC_ENABLED, AppPreferences.Keys.LISTENBRAINZ_ENABLED,
            AppPreferences.Keys.FULLY_OFFLINE_MODE, AppPreferences.Keys.PARSER_RULES_JSON, "service_enabled",
        )
        private var instance: ListenBrainzUploads? = null

        @Synchronized
        fun of(context: Context): ListenBrainzUploads {
            val app = context.applicationContext
            return instance?.takeIf { it.context === app } ?: ListenBrainzUploads(app).also { instance = it }
        }
    }
}

internal fun PendingListenBrainzListen.toTransferEvent() =
    LocalListeningEvent(listenedAt, byteArrayOf(), track, playerPackage, durationMs, null)

class ListenBrainzUploadJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val uploads = ListenBrainzUploads.of(this)
        uploads.jobStarted()
        running = scope.launch {
            val retry = try {
                withContext(Dispatchers.IO) { uploads.runJob(params.network) }
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                AppLogger.getInstance().e("ListenBrainz", "Could not process pending listens")
                true
            }
            uploads.jobFinished(retry) { jobFinished(params, it) }
            running = null
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        ListenBrainzUploads.of(this).jobFinished(retry = false) {}
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        if (running != null) ListenBrainzUploads.of(this).jobFinished(retry = false) {}
        super.onDestroy()
    }
}
