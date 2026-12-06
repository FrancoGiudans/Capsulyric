package com.example.islandlyrics.feature.lastfm

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListeningHistoryConsent
import com.example.islandlyrics.integration.scrobble.FootprintCalendar
import com.example.islandlyrics.integration.scrobble.FootprintCommand
import com.example.islandlyrics.integration.scrobble.FootprintRange
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningChartKey
import com.example.islandlyrics.integration.scrobble.ListeningChartRange
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningDestination
import com.example.islandlyrics.integration.scrobble.ListeningReadIssue
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningSyncManager
import com.example.islandlyrics.integration.scrobble.ListeningSyncReadRepository
import com.example.islandlyrics.integration.scrobble.LOCAL_HISTORY_GROUP_BATCH
import com.example.islandlyrics.integration.scrobble.LOCAL_HISTORY_PAGE_SIZE
import com.example.islandlyrics.integration.scrobble.LocalHistoryPage
import com.example.islandlyrics.integration.scrobble.LocalHistoryRequest
import com.example.islandlyrics.integration.scrobble.footprintCalendar
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.groupListeningRecords
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ListeningSyncPlatform(
    val preference: String,
    @StringRes val label: Int,
    @StringRes val syncLabel: Int,
    val destination: ListeningDestination,
) {
    LISTENBRAINZ(
        AppPreferences.Keys.LISTENBRAINZ_ENABLED,
        R.string.listenbrainz_platform,
        R.string.parser_listenbrainz_scrobble,
        ListeningDestination.LISTENBRAINZ,
    ),
    LAST_FM(
        AppPreferences.Keys.LASTFM_ENABLED,
        R.string.lastfm_platform,
        R.string.parser_lastfm_scrobble,
        ListeningDestination.LAST_FM,
    ),
}

internal enum class ListeningSyncTab(@StringRes val label: Int) {
    OVERVIEW(R.string.listening_sync_overview),
    HISTORY(R.string.listening_sync_history),
    CHARTS(R.string.listening_sync_charts),
}

internal enum class ListeningSyncOverlay { ACCOUNT, CREDENTIALS, DISCONNECT, HISTORY_CONSENT }

@Composable
internal fun rememberListeningSyncSettingsState(): ListeningSyncSettingsState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val state = remember(context, scope) { ListeningSyncSettingsState(context, scope = scope) }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val restoreCount by state.restoredCredentials.collectAsState()
    val footprint by state.footprint.collectAsState()
    val dashboard by state.dashboard.collectAsState()
    val calendar = footprintCalendar(rememberListeningClock())
    DisposableEffect(state) {
        val prefs = AppPreferences.of(context)
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        val networkListener = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                state.historyNetworkAvailable = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }

            override fun onLost(network: Network) {
                state.historyNetworkAvailable = false
            }
        }
        state.historyNetworkAvailable = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        connectivity.registerDefaultNetworkCallback(networkListener, Handler(Looper.getMainLooper()))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == AppPreferences.Keys.LISTENING_SYNC_ENABLED ||
                key == AppPreferences.Keys.LASTFM_ENABLED || key == AppPreferences.Keys.LISTENBRAINZ_ENABLED ||
                key == OfflineModeManager.KEY_FULLY_OFFLINE_MODE
            ) state.refreshPreferences()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            connectivity.unregisterNetworkCallback(networkListener)
        }
    }
    LaunchedEffect(state, restoreCount) { state.loadAccount() }
    val localRevision = footprint.takeIf { it.account == state.listenBrainzAccount }?.history?.revision
        ?: dashboard.takeIf { it.account == state.listenBrainzAccount }?.localRevision
    val localRequest = if (localRevision != null && state.visibleTab == ListeningSyncTab.HISTORY) state.localHistoryRequest
        else LocalHistoryRequest()
    val chart = state.chartLoadKey(local = localRevision != null)
    LaunchedEffect(
        state.platform, state.listenBrainzAccount, state.visibleTab, chart,
        state.historyOffline, state.refreshRequest, state.initializing, state.cleaningHistory, started,
        localRevision, localRequest, calendar.takeIf { localRevision != null },
    ) {
        if (started) state.loadHistory(chart, localRequest)
    }
    LaunchedEffect(
        state, state.platform, state.listenBrainzAccount, state.historyOffline, state.footprintRequest,
        state.initializing, state.cleaningHistory, started,
    ) {
        if (started) state.loadFootprint()
    }
    LaunchedEffect(state, state.platform, state.listenBrainzAccount, calendar) {
        state.updateFootprintCalendar(calendar)
    }
    LaunchedEffect(state, started, state.platform, state.listenBrainzAccount, state.historyOffline) {
        if (started && state.platform == ListeningSyncPlatform.LISTENBRAINZ && !state.historyOffline) {
            state.observeSubmissions()
        }
    }
    val hasFootprint = footprint.account == state.listenBrainzAccount && (footprint.history?.stats?.total ?: 0) > 0L
    val showingOverview = state.hasTabs && state.visibleTab == ListeningSyncTab.OVERVIEW
    LaunchedEffect(
        state, showingOverview, state.listenBrainzAccount, state.footprintRange,
        state.historyOffline, state.regionRefreshRequest, hasFootprint, started,
    ) {
        if (showingOverview && hasFootprint && started) state.loadFootprintRegion()
    }
    return state
}

internal class ListeningSyncSettingsState(
    private val context: Context,
    private val listenBrainzApi: ListenBrainzApiClient =
        ListenBrainzApiClient { !OfflineModeManager.isEnabled(context) },
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main.immediate),
) {
    private val prefs = AppPreferences.of(context)
    private val lastFmStore = LastFmSecureStore(context)
    private val listenBrainzStore = ListenBrainzSecureStore(context)
    private val lastFmApi = LastFmApiClient(networkAllowed = { !OfflineModeManager.isEnabled(context) })
    private val repository by lazy { ListeningSyncReadRepository.of(context) }
    private val notices = mutableStateMapOf<ListeningSyncPlatform, Int>()
    private var handledRefreshRequest = 0
    private var handledFootprintRequest = 0
    private var handledRegionRequest = 0
    private var footprintCommand = FootprintCommand.OPEN
    private var historyPageLoad by mutableStateOf<Job?>(null)

    val dashboard = repository.dashboard
    val footprint = repository.footprint.state
    val restoredCredentials = repository.restoredCredentials

    var initializing by mutableStateOf(true)
        private set
    var enabled by mutableStateOf(AppPreferences.isListeningSyncEnabled(prefs))
        private set
    var offline by mutableStateOf(OfflineModeManager.isEnabled(context))
        private set
    var historyNetworkAvailable by mutableStateOf(true)
    val historyOffline: Boolean get() = offline || !historyNetworkAvailable
    private var lastFmSelected by mutableStateOf(AppPreferences.isLastFmEnabled(prefs))
    private var listenBrainzSelected by mutableStateOf(AppPreferences.isListenBrainzEnabled(prefs))

    var platform by mutableStateOf(ListeningSyncPlatform.LISTENBRAINZ)
        private set
    private var tab by mutableStateOf(ListeningSyncTab.OVERVIEW)
    val hasTabs get() = platform == ListeningSyncPlatform.LISTENBRAINZ && connected
    val visibleTab get() = if (hasTabs) tab else ListeningSyncTab.OVERVIEW
    val tabs: List<ListeningSyncTab>
        get() = if (hasTabs) ListeningSyncTab.entries else emptyList()

    var chartRange by mutableStateOf(ListeningChartRange.WEEK)
    var chartDimension by mutableStateOf(ListeningChartDimension.SONG)
    var chartLimit by mutableIntStateOf(20)
    val selectedChart: ListeningChartKey get() = ListeningChartKey(chartRange, chartDimension, chartLimit)
    fun chartLoadKey(local: Boolean): ListeningChartKey? = when {
        visibleTab != ListeningSyncTab.CHARTS -> null
        local || chartRange == ListeningChartRange.ALL_TIME -> selectedChart
        else -> ListeningChartKey(chartRange)
    }
    var collapseRepeats by mutableStateOf(true)
        private set
    private var groupSizes by mutableStateOf<Map<Pair<Long, String>, Int>>(emptyMap())
    val expandedGroups get() = groupSizes.keys
    val localHistoryRequest get() = LocalHistoryRequest(historyPage, collapseRepeats, groupSizes)
    var historyPage by mutableIntStateOf(1)
        private set
    val loadingHistoryPage: Boolean get() {
        if (visibleTab != ListeningSyncTab.HISTORY) return false
        val page = dashboard.value.takeIf { it.account == listenBrainzAccount }?.localPage
        return historyPageLoad != null || page != null &&
            (page.request.page != historyPage || page.request.collapse != collapseRepeats)
    }
    var refreshRequest by mutableIntStateOf(0)
        private set
    var footprintRequest by mutableIntStateOf(0)
        private set
    var regionRefreshRequest by mutableIntStateOf(0)
        private set
    var footprintRange by mutableStateOf(FootprintRange.MONTH)

    var overlay by mutableStateOf<ListeningSyncOverlay?>(null)
        private set
    var helpExpanded by mutableStateOf(false)
    var cleaningHistory by mutableStateOf(false)
        private set
    var lastFmCredentials by mutableStateOf(LastFmCredentials("", ""))
        private set
    var lastFmPending by mutableStateOf(false)
        private set
    var listenBrainzAccount by mutableStateOf<ListenBrainzSecureStore.Account?>(null)
        private set

    var apiKey by mutableStateOf("")
    var apiSecret by mutableStateOf("")
    var token by mutableStateOf("")

    val busy: Boolean get() = busyPlatforms[platform] == true
    val notice: Int? get() = notices[platform]
    val connected: Boolean get() = isConnected(platform)
    val reporting get() = connected && enabled && isSelected(platform) && !historyOffline
    val hasCredentials get() = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> listenBrainzAccount != null
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.hasApiCredentials
    }
    val verifiedListenBrainz: Boolean get() = listenBrainzAccount?.userName != null
    val userName: String? get() = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> listenBrainzAccount?.userName
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.username
    }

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

    fun isSelected(platform: ListeningSyncPlatform): Boolean =
        if (platform == ListeningSyncPlatform.LAST_FM) lastFmSelected else listenBrainzSelected

    fun setTarget(value: Boolean) {
        if (!enabled) return
        AppPreferences.setListeningSyncTarget(prefs, platform.preference, value)
        refreshPreferences()
    }

    fun isConnected(platform: ListeningSyncPlatform): Boolean = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> verifiedListenBrainz
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.isConnected
    }

    @StringRes
    fun connectionLabel(platform: ListeningSyncPlatform): Int = when {
        isConnected(platform) -> R.string.listening_sync_connected
        platform == ListeningSyncPlatform.LAST_FM && lastFmCredentials.hasApiCredentials ->
            R.string.listening_sync_awaiting_authorization
        platform == ListeningSyncPlatform.LISTENBRAINZ && listenBrainzAccount != null ->
            R.string.listening_sync_awaiting_verification
        else -> R.string.lastfm_not_connected
    }

    @StringRes
    fun platformSwitchHint(): Int? = R.string.listening_sync_platform_enable_master.takeUnless { enabled }

    @StringRes
    fun accountStatus(): Int = when {
        initializing -> R.string.listening_sync_loading
        !connected -> connectionLabel(platform)
        historyOffline -> R.string.listening_sync_status_offline
        reporting -> R.string.listening_sync_status_active
        else -> R.string.listening_sync_status_paused
    }

    suspend fun loadAccount() {
        val (lastFm, pending, listenBrainz) = withContext(Dispatchers.IO) {
            Triple(lastFmStore.getCredentials(), lastFmStore.getPendingAuthorization(), listenBrainzStore.getAccount())
        }
        if (listenBrainz?.userName != null) repository.resetOlderHistory(listenBrainz)
        lastFmCredentials = lastFm
        lastFmPending = pending != null
        apiKey = lastFm.apiKey
        apiSecret = lastFm.apiSecret
        listenBrainzAccount = listenBrainz

        if (initializing) {
            val remembered = ListeningSyncPlatform.entries.firstOrNull { it.name == prefs.getString(LAST_PLATFORM, null) }
            platform = remembered?.takeIf(::isConnected)
                ?: ListeningSyncPlatform.entries.firstOrNull(::isConnected)
                ?: remembered
                ?: ListeningSyncPlatform.entries.firstOrNull { connectionLabel(it) != R.string.lastfm_not_connected }
                ?: ListeningSyncPlatform.LISTENBRAINZ
        }
        initializing = false
        if (listenBrainz?.userName != null && platform == ListeningSyncPlatform.LISTENBRAINZ) offerHistory(listenBrainz)
    }

    fun selectPlatform(value: ListeningSyncPlatform) {
        if (value == platform) return
        closeOverlay()
        resetHistoryPage()
        tab = ListeningSyncTab.OVERVIEW
        platform = value
        prefs.edit { putString(LAST_PLATFORM, value.name) }
        if (value == ListeningSyncPlatform.LISTENBRAINZ) {
            listenBrainzAccount?.takeIf { it.userName != null }?.let { account -> scope.launch { offerHistory(account) } }
        }
    }

    fun selectTab(value: ListeningSyncTab) {
        if (value in tabs) tab = value
    }

    fun toggleCollapse() {
        collapseRepeats = !collapseRepeats
        resetHistoryPage()
    }

    fun toggleGroup(key: Pair<Long, String>) {
        groupSizes = if (key in groupSizes) groupSizes - key else groupSizes + (key to LOCAL_HISTORY_GROUP_BATCH)
    }

    fun loadMoreGroup(key: Pair<Long, String>) {
        val count = groupSizes[key] ?: return
        groupSizes = groupSizes + (key to (count + LOCAL_HISTORY_GROUP_BATCH))
    }

    fun refreshHistory() {
        if (visibleTab == ListeningSyncTab.OVERVIEW) regionRefreshRequest++ else refreshRequest++
        requestFootprint(FootprintCommand.REFRESH)
    }

    fun startFootprint(rebuild: Boolean = false) {
        if (!hasTabs || cleaningHistory) return
        saveHistoryChoice(allow = true, onlyIfOffered = false,
            command = if (rebuild) FootprintCommand.REBUILD else FootprintCommand.START)
    }

    fun chooseHistory(allow: Boolean) {
        if (overlay == ListeningSyncOverlay.HISTORY_CONSENT) saveHistoryChoice(allow, onlyIfOffered = true)
    }

    private fun saveHistoryChoice(allow: Boolean, onlyIfOffered: Boolean, command: FootprintCommand = FootprintCommand.START) {
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        accountAction(ListeningSyncPlatform.LISTENBRAINZ, R.string.listening_sync_history_choice_failed) {
            check(repository.footprint.chooseHistory(account, allow, onlyIfOffered))
            if (platform == ListeningSyncPlatform.LISTENBRAINZ && listenBrainzAccount == account) {
                closeOverlay()
                if (allow) {
                    tab = ListeningSyncTab.OVERVIEW
                    requestFootprint(command)
                }
            }
        }
    }

    suspend fun observeSubmissions() {
        repository.successfulSubmissions.collectLatest { account ->
            if (account != listenBrainzAccount) return@collectLatest
            delay(5_000)
            val current = footprint.value
            if (!cleaningHistory && current.account == account && current.history?.revision != null &&
                !current.needsHistoryConfirmation && current.phase == null && current.pending == null
            ) requestFootprint(FootprintCommand.REFRESH)
        }
    }

    fun cancelFootprint() {
        val account = listenBrainzAccount ?: return
        scope.launch { repository.footprint.cancel(account) }
    }

    private fun requestFootprint(command: FootprintCommand) {
        footprintCommand = command
        footprintRequest++
    }

    suspend fun loadFootprint() {
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        if (platform != ListeningSyncPlatform.LISTENBRAINZ || initializing || cleaningHistory) return
        val command = if (handledFootprintRequest != footprintRequest) footprintCommand else FootprintCommand.OPEN
        if (!historyOffline) handledFootprintRequest = footprintRequest
        repository.footprint.load(account, online = !historyOffline, command = command)
    }

    suspend fun updateFootprintCalendar(calendar: FootprintCalendar) {
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        if (platform == ListeningSyncPlatform.LISTENBRAINZ) repository.footprint.updateCalendar(account, calendar)
    }

    suspend fun loadFootprintRegion() {
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        if (!hasTabs || visibleTab != ListeningSyncTab.OVERVIEW || cleaningHistory) return
        val force = handledRegionRequest != regionRefreshRequest
        handledRegionRequest = regionRefreshRequest
        repository.footprint.loadRegion(account, footprintRange, online = !historyOffline, force = force)
    }

    suspend fun loadHistory(chart: ListeningChartKey?, request: LocalHistoryRequest) {
        val account = listenBrainzAccount ?: return
        if (account.userName == null || platform != ListeningSyncPlatform.LISTENBRAINZ || initializing || cleaningHistory) return
        val force = refreshRequest != handledRefreshRequest
        handledRefreshRequest = refreshRequest
        repository.load(
            account = account,
            overview = visibleTab == ListeningSyncTab.HISTORY,
            chart = chart,
            force = force,
            refreshAllowed = !historyOffline,
            localRequest = request,
        )
    }

    fun showHistoryPage(page: Int) {
        historyPageLoad?.cancel()
        historyPageLoad = null
        historyPage = page
        groupSizes = emptyMap()
    }

    private fun resetHistoryPage() {
        showHistoryPage(1)
    }

    fun nextHistoryPage(pages: ListeningHistoryPages) {
        if (loadingHistoryPage || cleaningHistory) return
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        val current = dashboard.value
        if (platform != ListeningSyncPlatform.LISTENBRAINZ || current.account != account) return

        val nextPage = pages.loadedPage(historyPage) + 1
        if (pages.isLocal) {
            if (pages.hasPage(nextPage)) showHistoryPage(nextPage)
            return
        }
        val canLoad = canLoadOlderHistory(current)
        // Fill an incomplete online page before opening it so a later batch does not hide rows on that page.
        if (pages.hasPage(nextPage) && (!canLoad || pages.hasFullPage(nextPage))) {
            showHistoryPage(nextPage)
            return
        }
        if (!canLoad) return

        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                repository.loadOlder(account)
                currentCoroutineContext().ensureActive()
                val updated = dashboard.value
                if (updated.account == account && visibleTab == ListeningSyncTab.HISTORY &&
                    ListeningHistoryPages(updated.history, collapseRepeats).hasPage(nextPage)
                ) historyPage = nextPage
            } finally {
                if (historyPageLoad === currentCoroutineContext().job) {
                    historyPageLoad = null
                }
            }
        }
        historyPageLoad = job
        job.start()
    }

    fun canLoadOlderHistory(dashboard: ListeningDashboard): Boolean =
        !loadingHistoryPage && !historyOffline && !cleaningHistory && !dashboard.refreshing && !dashboard.older.loading &&
            dashboard.localRevision == null && !dashboard.historyExhausted && dashboard.snapshot.recent != null

    @StringRes
    fun olderHistoryHint(dashboard: ListeningDashboard, pages: ListeningHistoryPages, page: Int): Int? = when {
        pages.isLocal -> R.string.listening_sync_history_end.takeUnless { pages.hasPage(page + 1) }
        !pages.hasPage(page + 1) && historyOffline -> R.string.listening_sync_history_offline
        !pages.hasPage(page + 1) && dashboard.historyExhausted -> R.string.listening_sync_history_end
        !pages.hasFullPage(page + 1) && !historyOffline -> dashboard.older.issue?.label
        else -> null
    }

    fun openSettings() {
        notices.remove(platform)
        helpExpanded = false
        overlay = ListeningSyncOverlay.ACCOUNT
    }

    fun login() {
        helpExpanded = false
        editCredentials()
    }

    fun editCredentials() {
        notices.remove(platform)
        if (platform == ListeningSyncPlatform.LAST_FM) {
            apiKey = lastFmCredentials.apiKey
            apiSecret = lastFmCredentials.apiSecret
        } else {
            token = ""
        }
        overlay = ListeningSyncOverlay.CREDENTIALS
    }

    fun closeOverlay() {
        if (overlay == ListeningSyncOverlay.CREDENTIALS) {
            token = ""
            apiKey = lastFmCredentials.apiKey
            apiSecret = lastFmCredentials.apiSecret
        }
        overlay = null
    }

    fun confirmDisconnect() {
        closeOverlay()
        overlay = ListeningSyncOverlay.DISCONNECT
    }

    fun cancelDisconnect() {
        overlay = ListeningSyncOverlay.ACCOUNT
    }

    fun openProfile(launchContext: Context) {
        val name = userName?.let(Uri::encode)
        val url = when (platform) {
            ListeningSyncPlatform.LISTENBRAINZ -> name?.let { "https://listenbrainz.org/user/$it/" }
            ListeningSyncPlatform.LAST_FM -> name?.let { "https://www.last.fm/user/$it" } ?: LAST_FM_HOME
        }
        url?.let { openLink(launchContext, it) }
    }

    fun openLink(launchContext: Context, url: String) {
        openLink(launchContext, url, platform)
    }

    fun openPlayerPermissions(launchContext: Context) {
        launchContext.startActivity(Intent(launchContext, ParserRuleActivity::class.java))
    }

    fun saveLastFmCredentials() {
        val draft = lastFmDraft() ?: return
        val expected = lastFmCredentials
        accountAction(ListeningSyncPlatform.LAST_FM, R.string.lastfm_connect_failed) {
            withContext(Dispatchers.IO) { lastFmStore.saveApiCredentials(draft, expected) }
            updateLastFm()
            notices[ListeningSyncPlatform.LAST_FM] = R.string.lastfm_saved
        }
    }

    fun authorizeLastFm(launchContext: Context, useDraft: Boolean) {
        val expected = lastFmCredentials
        val draft = if (useDraft) lastFmDraft() ?: return else expected
        if (!draft.hasApiCredentials || offline) return
        accountAction(ListeningSyncPlatform.LAST_FM, R.string.lastfm_connect_failed) {
            val authorization = withContext(Dispatchers.IO) {
                val active = if (useDraft && !expected.isConnected && expected != draft) {
                    lastFmStore.saveApiCredentials(draft, expected)
                    draft
                } else expected
                val pending = lastFmStore.getPendingAuthorization()
                val token = lastFmApi.getToken(draft).getOrThrow()
                currentCoroutineContext().ensureActive()
                LastFmSecureStore.PendingAuthorization(draft.copy(sessionKey = null, username = null), token)
                    .also { lastFmStore.savePendingAuthorization(it, active, pending) }
            }
            updateLastFm()
            notices[ListeningSyncPlatform.LAST_FM] = R.string.lastfm_auth_opened
            if (platform == ListeningSyncPlatform.LAST_FM) {
                openLink(launchContext, lastFmApi.authUrl(authorization.credentials.apiKey, authorization.token),
                    ListeningSyncPlatform.LAST_FM)
            }
        }
    }

    fun finishLastFmAuthorization() {
        if (offline) return
        val expected = lastFmCredentials
        accountAction(ListeningSyncPlatform.LAST_FM, R.string.lastfm_connect_failed) {
            withContext(Dispatchers.IO) {
                val pending = requireNotNull(lastFmStore.getPendingAuthorization())
                val session = lastFmApi.getSession(pending.credentials, pending.token).getOrThrow()
                currentCoroutineContext().ensureActive()
                ListeningSyncManager.of(context).changeAccount(ListeningDestination.LAST_FM) {
                    lastFmStore.saveSession(session, pending, expected)
                }
            }
            updateLastFm()
            if (platform == ListeningSyncPlatform.LAST_FM) closeOverlay()
            notices[ListeningSyncPlatform.LAST_FM] = R.string.lastfm_connect_success
        }
    }

    fun verifyListenBrainz() {
        accountAction(ListeningSyncPlatform.LISTENBRAINZ, R.string.listenbrainz_account_failed) {
            check(connect())
            if (platform == ListeningSyncPlatform.LISTENBRAINZ) {
                closeOverlay()
                listenBrainzAccount?.let { offerHistory(it) }
            }
            notices[ListeningSyncPlatform.LISTENBRAINZ] = R.string.listening_sync_account_verified
        }
    }

    private suspend fun offerHistory(account: ListenBrainzSecureStore.Account) {
        val choice = withContext(Dispatchers.IO) { listenBrainzStore.historyConsent(account) }
        if (choice == ListeningHistoryConsent.OFFER && listenBrainzAccount == account &&
            platform == ListeningSyncPlatform.LISTENBRAINZ
        ) overlay = ListeningSyncOverlay.HISTORY_CONSENT
    }

    suspend fun connect(): Boolean {
        val previous = listenBrainzAccount
        val draft = token.trim().ifEmpty { previous?.token.orEmpty() }
        if (draft.isBlank() || OfflineModeManager.isEnabled(context)) return false
        return try {
            val name = listenBrainzApi.validateToken(draft).getOrThrow()
            val verified = ListenBrainzSecureStore.Account(draft, name)
            if (previous == verified) {
                withContext(Dispatchers.IO) { listenBrainzStore.saveVerified(draft, name, previous) }
            } else {
                repository.invalidate(previous, removeSnapshot = previous?.userName != name) { remove ->
                    ListeningSyncManager.of(context).changeAccount(ListeningDestination.LISTENBRAINZ) {
                        listenBrainzStore.saveVerified(draft, name, previous, remove)
                    }
                }
            }
            listenBrainzAccount = verified
            if (previous?.userName != name) tab = ListeningSyncTab.OVERVIEW
            token = ""
            resetHistoryPage()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    fun clearHistory() {
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        accountAction(ListeningSyncPlatform.LISTENBRAINZ, R.string.listening_sync_clear_failed) {
            cleaningHistory = true
            resetHistoryPage()
            try {
                withContext(NonCancellable) { repository.clearHistory(account) }
                notices[ListeningSyncPlatform.LISTENBRAINZ] = R.string.listening_sync_cache_cleared
            } finally {
                cleaningHistory = false
            }
        }
    }

    fun disconnect() {
        val selectedPlatform = platform
        val expectedLastFm = lastFmCredentials
        val expectedListenBrainz = listenBrainzAccount
        resetHistoryPage()
        closeOverlay()
        accountAction(selectedPlatform, R.string.listening_sync_disconnect_failed, replace = true) {
            when (selectedPlatform) {
                ListeningSyncPlatform.LAST_FM -> {
                    withContext(NonCancellable + Dispatchers.IO) {
                        ListeningSyncManager.of(context).changeAccount(selectedPlatform.destination) {
                            lastFmStore.clearAll(expectedLastFm)
                        }
                    }
                    updateLastFm()
                }
                ListeningSyncPlatform.LISTENBRAINZ -> if (expectedListenBrainz != null) {
                    cleaningHistory = true
                    try {
                        withContext(NonCancellable) {
                            repository.invalidate(expectedListenBrainz) { deleteSnapshot ->
                                ListeningSyncManager.of(context).changeAccount(selectedPlatform.destination) {
                                    listenBrainzStore.clear(expectedListenBrainz, deleteSnapshot)
                                }
                            }
                        }
                        listenBrainzAccount = null
                        tab = ListeningSyncTab.OVERVIEW
                        token = ""
                    } finally {
                        cleaningHistory = false
                    }
                }
            }
            notices[selectedPlatform] = R.string.listening_sync_disconnected
        }
    }

    private fun openLink(launchContext: Context, url: String, target: ListeningSyncPlatform) {
        try {
            launchContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            notices[target] = R.string.listening_sync_link_unavailable
        }
    }

    private fun lastFmDraft(): LastFmCredentials? =
        LastFmCredentials(apiKey.trim(), apiSecret.trim()).takeIf { it.hasApiCredentials }
            .also { if (it == null) notices[ListeningSyncPlatform.LAST_FM] = R.string.lastfm_missing_credentials }

    private suspend fun updateLastFm() {
        val (credentials, pending) = withContext(Dispatchers.IO) {
            lastFmStore.getCredentials() to lastFmStore.getPendingAuthorization()
        }
        lastFmCredentials = credentials
        lastFmPending = pending != null
        apiKey = pending?.credentials?.apiKey ?: credentials.apiKey
        apiSecret = pending?.credentials?.apiSecret ?: credentials.apiSecret
    }

    private fun accountAction(
        platform: ListeningSyncPlatform,
        @StringRes failureMessage: Int,
        replace: Boolean = false,
        action: suspend () -> Unit,
    ) {
        val previous = accountTasks[platform]
        if (previous?.isActive == true && !replace) return
        previous?.cancel()
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                notices.remove(platform)
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (platform == ListeningSyncPlatform.LAST_FM) updateLastFm()
                notices[platform] = failureMessage
            } finally {
                if (accountTasks[platform] === currentCoroutineContext().job) {
                    accountTasks.remove(platform)
                    busyPlatforms.remove(platform)
                }
            }
        }
        accountTasks[platform] = job
        busyPlatforms[platform] = true
        job.start()
    }

    companion object {
        const val LAST_FM_HOME = "https://www.last.fm/"
        private const val LAST_PLATFORM = "listening_sync_last_viewed_platform"
        // Both settings entry points run account operations on the main thread.
        private val accountTasks = mutableMapOf<ListeningSyncPlatform, Job>()
        private val busyPlatforms = mutableStateMapOf<ListeningSyncPlatform, Boolean>()
    }
}

internal val listeningChartRangeOptions = listOf(
    ListeningChartRange.ALL_TIME, ListeningChartRange.WEEK, ListeningChartRange.MONTH,
)

internal val ListeningChartRange.label: Int
    @StringRes get() = when (this) {
        ListeningChartRange.WEEK -> R.string.listening_sync_week
        ListeningChartRange.MONTH -> R.string.listening_sync_month
        ListeningChartRange.ALL_TIME -> R.string.listening_sync_all_time
    }

internal val ListeningChartRange.compactLabel: Int
    @StringRes get() = if (this == ListeningChartRange.ALL_TIME) R.string.listening_sync_all_time_short else label

internal val ListeningChartDimension.label: Int
    @StringRes get() = when (this) {
        ListeningChartDimension.ARTIST -> R.string.listening_sync_chart_artists
        ListeningChartDimension.ALBUM -> R.string.listening_sync_chart_albums
        ListeningChartDimension.SONG -> R.string.listening_sync_chart_songs
    }

internal val ListeningReadIssue.label: Int
    @StringRes get() = when (this) {
        ListeningReadIssue.ERROR -> R.string.listening_sync_refresh_failed
        ListeningReadIssue.RATE_LIMITED -> R.string.listening_sync_rate_limited
        ListeningReadIssue.NOT_READY -> R.string.listening_sync_chart_pending
    }

@Composable
internal fun rememberListeningClock(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1_000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis() / 1_000
        }
    }
    return now
}

internal fun ListeningDashboard.currentTrack(now: Long, offline: Boolean): ListeningTrack? =
    playingNow?.takeIf { !offline && now - it.updatedAt in -30L until ListeningSyncReadRepository.NOW_PLAYING_TTL }?.value

@Composable
internal fun relativeListeningTime(now: Long, at: Long): String {
    val seconds = now - at
    return when {
        seconds < 60 -> stringResource(R.string.listening_sync_just_now)
        seconds < 3_600 -> stringResource(R.string.listening_sync_minutes, seconds / 60)
        seconds < 86_400 -> stringResource(R.string.listening_sync_hours, seconds / 3_600)
        else -> stringResource(R.string.listening_sync_days, seconds / 86_400)
    }
}

@Composable
internal fun listeningCount(value: Long?): String {
    if (value == null) return stringResource(R.string.listening_sync_no_count)
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    return format.format(value)
}

internal data class ListeningHistoryRow(
    val record: ListeningRecord,
    val repeatCount: Long = 1,
    val expanded: Boolean = false,
    val child: Boolean = false,
    val moreFrom: Pair<Long, String>? = null,
)

@Composable
internal fun rememberListeningHistoryPages(
    dashboard: ListeningDashboard,
    collapse: Boolean,
): ListeningHistoryPages = remember(dashboard.snapshot.recent, dashboard.older.records, dashboard.localPage, collapse) {
    ListeningHistoryPages(dashboard.history, collapse, dashboard.localPage)
}

@Composable
internal fun rememberListeningHistoryListState(page: Int, showHistory: Boolean, showNotice: Boolean): LazyListState {
    val state = rememberLazyListState()
    var previousPage by remember { mutableIntStateOf(page) }
    LaunchedEffect(page) {
        val changed = previousPage != page
        previousPage = page
        if (changed && showHistory) {
            // The account card, tabs, and optional notice precede the history header.
            state.scrollToItem(if (showNotice) 3 else 2)
        }
    }
    return state
}

@Composable
internal fun listeningHistoryPageLabel(page: Int, totalPages: Long?): String =
    if (totalPages == null) stringResource(R.string.listening_sync_history_page, listeningCount(page.toLong()))
    else stringResource(R.string.listening_sync_history_page_total, listeningCount(page.toLong()), listeningCount(totalPages))

internal class ListeningHistoryPages(
    private val records: List<ListeningRecord>,
    private val collapse: Boolean,
    private val local: LocalHistoryPage? = null,
) {
    private val groups = if (collapse && local == null) groupListeningRecords(records) else null
    private val itemCount = groups?.size ?: records.size
    private val pageCount = pageCount(itemCount.toLong()).toInt()

    val isLocal get() = local != null

    fun loadedPage(page: Int): Int = local?.number ?: page.coerceIn(1, pageCount)

    fun hasPage(page: Int): Boolean = page.toLong() in 1..(local?.totalPages ?: pageCount.toLong())

    fun hasFullPage(page: Int): Boolean = if (isLocal) hasPage(page) else page.toLong() * LOCAL_HISTORY_PAGE_SIZE <= itemCount

    fun totalPages(allTime: Long?, exhausted: Boolean): Long? {
        local?.let { return it.totalPages }
        if (collapse || allTime == null) return null
        return if (exhausted) pageCount.toLong() else maxOf(pageCount.toLong(), pageCount(allTime))
    }

    fun rows(page: Int, expandedGroups: Set<Pair<Long, String>>): List<ListeningHistoryRow> {
        if (local != null) return buildList {
            for (group in local.groups) {
                val head = group.records.first()
                val expanded = head.key in expandedGroups
                add(ListeningHistoryRow(head, group.count, expanded))
                if (expanded) group.records.drop(1).forEachIndexed { index, child ->
                    val lastChild = index == group.records.size - 2
                    val more = head.key.takeIf { lastChild && group.records.size < group.count }
                    add(ListeningHistoryRow(child, child = true, moreFrom = more))
                }
            }
        }
        val start = (loadedPage(page) - 1) * LOCAL_HISTORY_PAGE_SIZE
        val end = start + minOf(LOCAL_HISTORY_PAGE_SIZE, itemCount - start)
        if (groups == null) return records.subList(start, end).map { ListeningHistoryRow(it) }
        return buildList {
            for (group in groups.subList(start, end)) {
                val head = group.records.first()
                val expanded = head.key in expandedGroups
                add(ListeningHistoryRow(head, group.records.size.toLong(), expanded))
                if (expanded) group.records.drop(1).forEach { add(ListeningHistoryRow(it, child = true)) }
            }
        }
    }

    private fun pageCount(count: Long): Long = (count.coerceAtLeast(1) - 1) / LOCAL_HISTORY_PAGE_SIZE + 1
}
