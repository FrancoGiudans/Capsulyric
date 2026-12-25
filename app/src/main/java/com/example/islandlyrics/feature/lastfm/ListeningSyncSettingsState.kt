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
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.core.content.edit
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.islandlyrics.R
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzUploads
import com.example.islandlyrics.integration.listenbrainz.ListeningHistoryConsent
import com.example.islandlyrics.integration.listenbrainz.PendingListenBrainzListen
import com.example.islandlyrics.integration.listenbrainz.PendingListenPhase
import com.example.islandlyrics.integration.scrobble.FootprintCalendar
import com.example.islandlyrics.integration.scrobble.FootprintCommand
import com.example.islandlyrics.integration.scrobble.FootprintRange
import com.example.islandlyrics.integration.scrobble.HistoryTransferCloudPlan
import com.example.islandlyrics.integration.scrobble.HistoryTransferCounts
import com.example.islandlyrics.integration.scrobble.HistoryTransferDirection
import com.example.islandlyrics.integration.scrobble.HistoryTransferFailure
import com.example.islandlyrics.integration.scrobble.HistoryTransferIssue
import com.example.islandlyrics.integration.scrobble.HistoryTransferPhase
import com.example.islandlyrics.integration.scrobble.HistoryTransferProgress
import com.example.islandlyrics.integration.scrobble.ListeningHistoryTransfer
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningChartKey
import com.example.islandlyrics.integration.scrobble.ListeningChartRange
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningDestination
import com.example.islandlyrics.integration.scrobble.ListeningFootprint
import com.example.islandlyrics.integration.scrobble.ListeningHistoryScope
import com.example.islandlyrics.integration.scrobble.ListeningReadIssue
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningSyncManager
import com.example.islandlyrics.integration.scrobble.ListeningSyncReadRepository
import com.example.islandlyrics.integration.scrobble.LOCAL_HISTORY_GROUP_BATCH
import com.example.islandlyrics.integration.scrobble.LOCAL_HISTORY_PAGE_SIZE
import com.example.islandlyrics.integration.scrobble.LocalHistoryPage
import com.example.islandlyrics.integration.scrobble.LocalHistoryRequest
import com.example.islandlyrics.integration.scrobble.LocalListeningHistoryRepository
import com.example.islandlyrics.integration.scrobble.LocalMergeKind
import com.example.islandlyrics.integration.scrobble.footprintCalendar
import com.example.islandlyrics.integration.scrobble.listeningDayRecords
import com.example.islandlyrics.integration.scrobble.normalizeLocalProfileName
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.groupListeningRecords
import com.example.islandlyrics.rules.ParserRuleHelper
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt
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

internal data class HistoryTransferOption(
    val direction: HistoryTransferDirection,
    @StringRes val label: Int,
)

internal enum class ListeningSyncPlatform(
    val preference: String,
    @StringRes val label: Int,
    @StringRes val syncLabel: Int,
    val requiresAccount: Boolean = true,
    val hasHistory: Boolean = false,
    val hasRegions: Boolean = false,
    val usesNetwork: Boolean = true,
    val historyTransferOptions: List<HistoryTransferOption> = emptyList(),
) {
    LISTENBRAINZ(
        AppPreferences.Keys.LISTENBRAINZ_ENABLED,
        R.string.listenbrainz_platform,
        R.string.parser_listenbrainz_scrobble,
        hasHistory = true,
        hasRegions = true,
        historyTransferOptions = listOf(
            HistoryTransferOption(HistoryTransferDirection.DEVICE_TO_BRAINZ, R.string.history_transfer_from_device),
            HistoryTransferOption(HistoryTransferDirection.BRAINZ_TO_DEVICE, R.string.history_transfer_to_device),
        ),
    ),
    LAST_FM(
        AppPreferences.Keys.LASTFM_ENABLED,
        R.string.lastfm_platform,
        R.string.parser_lastfm_scrobble,
    ),
    DEVICE(
        AppPreferences.Keys.LOCAL_LISTENING_ENABLED,
        R.string.local_listening_title,
        R.string.local_listening_enable,
        requiresAccount = false,
        hasHistory = true,
        usesNetwork = false,
        historyTransferOptions = listOf(
            HistoryTransferOption(HistoryTransferDirection.APPLE_TO_DEVICE, R.string.history_transfer_from_apple),
            HistoryTransferOption(HistoryTransferDirection.BRAINZ_TO_DEVICE, R.string.history_transfer_from_brainz),
            HistoryTransferOption(HistoryTransferDirection.DEVICE_TO_BRAINZ, R.string.history_transfer_to_brainz),
        ),
    );

    @get:StringRes
    val toolbarLabel: Int get() = if (this == DEVICE) R.string.local_listening_toolbar else label
}

internal const val LOCAL_LISTENING_SEARCH_TARGET = "local_listening_status"

internal enum class ListeningSyncTab(@StringRes val label: Int) {
    OVERVIEW(R.string.listening_sync_overview),
    HISTORY(R.string.listening_sync_history),
    CHARTS(R.string.listening_sync_charts),
}

internal enum class ListeningSyncOverlay {
    ACCOUNT, CREDENTIALS, DISCONNECT, HISTORY_CONSENT,
    LOCAL_SETTINGS, LOCAL_PROFILE, LOCAL_DELETE, LOCAL_CLEAR, LOCAL_CLEAR_CONFIRM, LOCAL_MERGE_MANAGER,
    HISTORY_TRANSFER,
}

@Composable
internal fun rememberLocalProgressEditor(state: ListeningSyncSettingsState) =
    remember(state, state.localSelected, state.localProgressPercent) { LocalProgressEditor(state) }

internal class LocalProgressEditor(private val state: ListeningSyncSettingsState) {
    val enabled = state.localSelected
    val default = AppPreferences.Defaults.LOCAL_LISTENING_PROGRESS_PERCENT
    private val saved = state.localProgressPercent
    var value by mutableIntStateOf(saved)
        private set
    private var awaitingRelease = false

    fun preview(raw: Float) {
        value = raw.roundToInt().coerceIn(1, 99)
    }

    fun finish() {
        if (enabled && !awaitingRelease && state.localProgressPercent == saved) state.updateLocalProgressPercent(value)
        value = state.localProgressPercent
        awaitingRelease = false
    }

    fun sliderModifier(label: String) = Modifier
        // Both sliders can call onValueChangeFinished on cancellation. Observe release only;
        // the library owns all gesture handling, snapping and haptics.
        .pointerInput(this) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Press -> awaitingRelease = true
                        PointerEventType.Release -> awaitingRelease = event.changes.any { it.isConsumed }
                    }
                }
            }
        }
        .semantics {
            stateDescription = label
            if (enabled) setProgress { raw ->
                val next = raw.roundToInt().coerceIn(1, 99)
                if (next == value) false else {
                    state.updateLocalProgressPercent(next)
                    true
                }
            }
        }
}

@Composable
internal fun rememberLocalProfileAvatar(revision: Long): ImageBitmap? {
    val appContext = LocalContext.current.applicationContext
    var avatar by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(appContext, revision) {
        avatar = LocalListeningHistoryRepository.of(appContext).loadProfileAvatar()?.asImageBitmap()
    }
    return avatar
}

@StringRes
internal fun HistoryTransferDirection.label(): Int = when (this) {
    HistoryTransferDirection.APPLE_TO_DEVICE -> R.string.history_transfer_from_apple
    HistoryTransferDirection.BRAINZ_TO_DEVICE -> R.string.history_transfer_from_brainz
    HistoryTransferDirection.DEVICE_TO_BRAINZ -> R.string.history_transfer_to_brainz
}

@StringRes
internal fun HistoryTransferPhase.label(): Int = when (this) {
    HistoryTransferPhase.READING_FILES -> R.string.history_transfer_phase_reading
    HistoryTransferPhase.SYNCING_CLOUD -> R.string.history_transfer_phase_syncing
    HistoryTransferPhase.EXPORTING_CLOUD -> R.string.history_transfer_phase_exporting
    HistoryTransferPhase.DOWNLOADING_CLOUD -> R.string.history_transfer_phase_downloading
    HistoryTransferPhase.MATCHING -> R.string.history_transfer_phase_matching
    HistoryTransferPhase.WRITING_LOCAL -> R.string.history_transfer_phase_writing
    HistoryTransferPhase.UPLOADING_CLOUD -> R.string.history_transfer_phase_uploading
    HistoryTransferPhase.VERIFYING_CLOUD -> R.string.history_transfer_phase_verifying
}

@Composable
internal fun rememberHistoryTransferPicker(state: ListeningSyncSettingsState): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        state.importAppleFiles(files)
    }
    return { picker.launch(arrayOf("*/*")) }
}

@Composable
internal fun historyTransferResultLines(state: ListeningSyncSettingsState): List<String> {
    val counts = state.transferResult ?: return emptyList()
    val direction = state.transferDirection ?: return emptyList()
    val lines = ArrayList<String>(4)
    if (direction == HistoryTransferDirection.DEVICE_TO_BRAINZ) {
        val user = state.listenBrainzAccount?.userName.orEmpty()
        if (counts.toAdd > 0) {
            lines.add(stringResource(R.string.history_transfer_push_done, user, counts.toAdd))
            if (counts.present > 0) lines.add(stringResource(R.string.history_transfer_skipped_existing, counts.present))
        } else if (!counts.incomplete && counts.rejected == 0) {
            lines.add(stringResource(R.string.history_transfer_push_none, user, counts.present))
        }
    } else {
        if (counts.toAdd > 0) {
            lines.add(stringResource(R.string.history_transfer_import_done, counts.toAdd))
            if (counts.present > 0) lines.add(stringResource(R.string.history_transfer_skipped_existing, counts.present))
        } else {
            lines.add(stringResource(R.string.history_transfer_import_none, counts.present))
        }
    }
    if (counts.review > 0) {
        lines.add(stringResource(R.string.history_transfer_skipped_review, counts.review))
    }
    if (direction == HistoryTransferDirection.APPLE_TO_DEVICE &&
        (counts.short != 0 || counts.missingArtist != 0 || counts.invalid != 0 || counts.skipped != 0)
    ) {
        lines.add(stringResource(R.string.history_transfer_skips, counts.short, counts.missingArtist,
            counts.invalid + counts.skipped))
    }
    if (counts.pending > 0) lines.add(stringResource(R.string.history_transfer_waiting, counts.pending))
    if (counts.rejected > 0) lines.add(stringResource(R.string.history_transfer_rejected, counts.rejected))
    if (counts.incomplete) lines.add(stringResource(R.string.history_transfer_incomplete))
    return lines
}

@Composable
internal fun historyTransferCloudPlanLines(plan: HistoryTransferCloudPlan): List<String> {
    val user = plan.account.userName.orEmpty()
    val counts = plan.counts
    return buildList {
        add(stringResource(R.string.history_transfer_account, user))
        add(stringResource(R.string.history_transfer_cloud_confirm_count, counts.toAdd))
        if (counts.present > 0 || counts.review > 0) {
            add(stringResource(R.string.history_transfer_cloud_confirm_excluded, counts.present, counts.review))
        }
        add(stringResource(R.string.history_transfer_cloud_confirm_note))
    }
}

internal data class LocalListeningConfirmation(
    @StringRes val title: Int,
    @StringRes val message: Int,
    @StringRes val action: Int,
    val destructive: Boolean,
    val record: ListeningRecord? = null,
    val onConfirm: () -> Unit,
) {
    @Composable
    fun description(): String = if (record == null) stringResource(message)
        else stringResource(message, record.track.title, footprintDateTime(record.listenedAt, ZoneId.systemDefault()))
}

@Composable
internal fun rememberListeningSyncSettingsState(targetItemKey: String? = null): ListeningSyncSettingsState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val state = remember(context, scope, targetItemKey) {
        ListeningSyncSettingsState(context, scope = scope, openDevice = targetItemKey == LOCAL_LISTENING_SEARCH_TARGET)
    }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val restoreCount by state.restoredCredentials.collectAsState()
    val footprint by state.footprint.collectAsState()
    val dashboard by state.dashboard.collectAsState()
    val deviceRevision by state.deviceRevision.collectAsStateWithLifecycle()
    val devicePlaying by state.devicePlaying.collectAsStateWithLifecycle()
    val pendingUploadRevision by state.pendingUploadRevision.collectAsStateWithLifecycle()
    val now = rememberListeningClock()
    val calendar = footprintCalendar(now)
    DisposableEffect(state) {
        val prefs = AppPreferences.of(context)
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        val networkListener = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                state.updateNetwork(capabilities)
            }

            override fun onLost(network: Network) {
                state.updateNetwork(null)
            }
        }
        state.updateNetwork(connectivity.getNetworkCapabilities(connectivity.activeNetwork))
        connectivity.registerDefaultNetworkCallback(networkListener, Handler(Looper.getMainLooper()))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == AppPreferences.Keys.LISTENING_SYNC_ENABLED ||
                key == AppPreferences.Keys.LASTFM_ENABLED || key == AppPreferences.Keys.LISTENBRAINZ_ENABLED ||
                key == OfflineModeManager.KEY_FULLY_OFFLINE_MODE || key == AppPreferences.Keys.LOCAL_LISTENING_ENABLED ||
                key == AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT ||
                key == AppPreferences.Keys.LOCAL_LISTENING_AUTO_NORMALIZE || key == AppPreferences.Keys.LOCAL_LISTENING_SPLIT_ARTISTS ||
                key == AppPreferences.Keys.LOCAL_LISTENING_USERNAME || key == AppPreferences.Keys.LOCAL_LISTENING_AVATAR_REV ||
                key == AppPreferences.Keys.PARSER_RULES_JSON || key == "service_enabled"
            ) state.refreshPreferences()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state.devicePreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            state.disposeTransfer()
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
            state.devicePreferences.unregisterOnSharedPreferenceChangeListener(listener)
            connectivity.unregisterNetworkCallback(networkListener)
        }
    }
    LaunchedEffect(state, restoreCount) { state.loadAccount() }
    LaunchedEffect(state, started, state.platform, state.visibleTab, state.listenBrainzAccount, pendingUploadRevision) {
        if (started && state.platform == ListeningSyncPlatform.LISTENBRAINZ && state.visibleTab == ListeningSyncTab.HISTORY) {
            state.loadPendingUploads()
        }
    }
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
        if (started && !state.isDevice) state.loadHistory(chart, localRequest)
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
    LaunchedEffect(state, state.isDevice, started, state.localPreferenceRevision) {
        if (state.isDevice && started) state.updateDeviceAvailability()
    }
    val deviceRequest = if (state.isDevice && state.visibleTab == ListeningSyncTab.HISTORY) state.localHistoryRequest
        else LocalHistoryRequest()
    val deviceChart = if (state.isDevice) state.chartLoadKey(local = true) else null
    LaunchedEffect(state, state.isDevice, started, state.visibleTab, deviceRevision, deviceRequest,
        deviceChart, calendar, devicePlaying, state.localSelected
    ) {
        if (state.isDevice && started) state.loadDeviceHistory(deviceChart, deviceRequest, calendar, now, devicePlaying)
    }
    LaunchedEffect(state, state.isDevice, started, state.visibleTab, deviceRevision, calendar) {
        if (state.isDevice && started && state.visibleTab == ListeningSyncTab.OVERVIEW) {
            state.loadDeviceFootprint(calendar)
        }
    }
    LaunchedEffect(
        state, state.isDevice, started, state.visibleTab, deviceRevision, state.overlay, state.deviceChartReady,
    ) {
        if (state.isDevice && started && (
                (state.visibleTab == ListeningSyncTab.CHARTS && state.deviceChartReady) ||
                    state.overlay == ListeningSyncOverlay.LOCAL_SETTINGS ||
                    state.overlay == ListeningSyncOverlay.LOCAL_MERGE_MANAGER
                )
        ) {
            state.mergeState.ensureSummary(deviceRevision)
        }
    }
    LaunchedEffect(state, started, state.platform, state.listenBrainzAccount, state.historyOffline) {
        if (started && state.platform == ListeningSyncPlatform.LISTENBRAINZ && !state.historyOffline) {
            state.observeSubmissions()
        }
    }
    val hasFootprint = footprint.account == state.listenBrainzAccount && (footprint.history?.stats?.total ?: 0) > 0L
    val showingOverview = state.platform.hasRegions && state.hasTabs && state.visibleTab == ListeningSyncTab.OVERVIEW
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
    private val openDevice: Boolean = false,
) {
    private val prefs = AppPreferences.of(context)
    private val lastFmStore = LastFmSecureStore(context)
    private val listenBrainzStore = ListenBrainzSecureStore(context)
    private val lastFmApi = LastFmApiClient(networkAllowed = { !OfflineModeManager.isEnabled(context) })
    private val repository by lazy { ListeningSyncReadRepository.of(context) }
    private val device = LocalListeningHistoryRepository.of(context)
    private val transfer by lazy { ListeningHistoryTransfer(context) }
    private val pendingQueue = ListenBrainzUploads.of(context).pending
    private val notices = mutableStateMapOf<ListeningSyncPlatform, Int>()
    private var handledRefreshRequest = 0
    private var handledFootprintRequest = 0
    private var handledRegionRequest = 0
    private var footprintCommand = FootprintCommand.OPEN
    private var historyPageLoad by mutableStateOf<Job?>(null)

    val dashboard = repository.dashboard
    val footprint = repository.footprint.state
    val restoredCredentials = repository.restoredCredentials
    val devicePreferences = device.recordingPreferences
    val deviceRevision = device.revision
    val devicePlaying = device.playing
    val pendingUploadRevision = pendingQueue.revision
    private var pendingUploadOwner by mutableStateOf<String?>(null)
    private var pendingUploads by mutableStateOf(emptyList<PendingListenBrainzListen>())
    private var deviceDashboard by mutableStateOf(ListeningDashboard(historyScope = ListeningHistoryScope.Device))
    private var deviceFootprint by mutableStateOf(ListeningFootprint(historyScope = ListeningHistoryScope.Device))
    private var deviceFootprintLoaded by mutableStateOf(false)
    var localPreferenceRevision by mutableIntStateOf(0)
        private set
    var localSelected by mutableStateOf(device.enabled)
        private set
    var localProgressPercent by mutableIntStateOf(AppPreferences.localListeningProgressPercent(prefs))
        private set
    var localAutoNormalize by mutableStateOf(device.autoNormalizeEnabled)
        private set
    var localSplitArtists by mutableStateOf(device.splitArtistsEnabled)
        private set
    var keepMergeRulesOnClear by mutableStateOf(false)
    val mergeState = LocalListeningMergeState(
        device,
        scope,
        onGlobalNotice = { notices[ListeningSyncPlatform.DEVICE] = it },
        onRuleSaved = {
            notices.remove(ListeningSyncPlatform.DEVICE)
            Toast.makeText(context, R.string.local_merge_saved, Toast.LENGTH_SHORT).show()
        },
    )
    private var devicePauseReason by mutableStateOf<Int?>(null)
    private var pendingLocalRecord by mutableStateOf<ListeningRecord?>(null)
    private var deviceLoadGeneration = 0L

    val deviceChartReady: Boolean
        get() {
            val chart = chartLoadKey(local = true) ?: return false
            return deviceDashboard.localRevision == device.revision.value &&
                deviceDashboard.snapshot.chart(chart, coveredOnly = true) != null
        }

    var initializing by mutableStateOf(true)
        private set
    var enabled by mutableStateOf(AppPreferences.isListeningSyncEnabled(prefs))
        private set
    var offline by mutableStateOf(OfflineModeManager.isEnabled(context))
        private set
    private var historyNetworkAvailable by mutableStateOf(true)
    private var validatedNetwork by mutableStateOf(false)
    val historyOffline: Boolean get() = offline || !historyNetworkAvailable
    val coverNetworkAllowed: Boolean get() = platform.usesNetwork && !offline && validatedNetwork && !cleaningHistory
    private var lastFmSelected by mutableStateOf(AppPreferences.isLastFmEnabled(prefs))
    private var listenBrainzSelected by mutableStateOf(AppPreferences.isListenBrainzEnabled(prefs))

    var platform by mutableStateOf(if (openDevice) ListeningSyncPlatform.DEVICE else ListeningSyncPlatform.LISTENBRAINZ)
        private set
    private var tab by mutableStateOf(ListeningSyncTab.OVERVIEW)
    val isDevice get() = platform == ListeningSyncPlatform.DEVICE
    val hasTabs get() = platform.hasHistory && (!platform.requiresAccount || connected)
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
        val page = dashboardFor(dashboard.value).localPage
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
    var transferDirection by mutableStateOf<HistoryTransferDirection?>(null)
        private set
    var transferProgress by mutableStateOf<HistoryTransferProgress?>(null)
        private set
    var transferCloudPlan by mutableStateOf<HistoryTransferCloudPlan?>(null)
        private set
    var transferResult by mutableStateOf<HistoryTransferCounts?>(null)
        private set
    var transferError by mutableStateOf<Int?>(null)
        private set
    var transferNeedsAccount by mutableStateOf(false)
        private set
    var transferNeedsConsent by mutableStateOf(false)
        private set
    private var transferJob by mutableStateOf<Job?>(null)
    val transferBusy get() = transferJob != null
    var helpExpanded by mutableStateOf(false)
    var cleaningHistory by mutableStateOf(false)
        private set
    var lastFmCredentials by mutableStateOf(LastFmCredentials("", ""))
        private set
    var lastFmPending by mutableStateOf(false)
        private set
    var listenBrainzAccount by mutableStateOf<ListenBrainzSecureStore.Account?>(null)
        private set

    var localProfileName by mutableStateOf(device.profileUserName)
        private set
    var localAvatarRevision by mutableLongStateOf(device.avatarRevision)
        private set
    var localProfileNameDraft by mutableStateOf("")
    var localProfileSaving by mutableStateOf(false)
        private set
    var localAvatarCrop by mutableStateOf<LocalAvatarCropState?>(null)
        private set
    var localProfileError by mutableStateOf<Int?>(null)
        private set
    private var returnToSettingsFromProfile = false

    var apiKey by mutableStateOf("")
    var apiSecret by mutableStateOf("")
    var token by mutableStateOf("")

    val busy: Boolean get() = busyPlatforms[platform] == true
    val notice: Int? get() = notices[platform]
    val connected: Boolean get() = isConnected(platform)
    val reporting get() = if (isDevice) localSelected && devicePauseReason == null
        else connected && enabled && isSelected(platform) && !historyOffline
    val canRefresh get() = hasTabs && platform.usesNetwork
    val settingsLabel get() = if (isDevice) R.string.local_listening_settings else R.string.listening_sync_settings_title
    val canDeleteRecord get() = isDevice && !cleaningHistory && !busy
    val canClearLocal get() = !busy && (deviceDashboard.issue == ListeningReadIssue.ERROR ||
        (deviceDashboard.snapshot.allTime?.value ?: 0L) > 0L)
    val hasDeviceHistory get() = (deviceDashboard.snapshot.allTime?.value ?: 0L) > 0L
    val deviceHint get() = if (localSelected) devicePauseReason else null
    val deviceEmptyLabel get() = if (localSelected) R.string.local_listening_empty else R.string.local_listening_disabled
    val localConfirmation: LocalListeningConfirmation? get() = when (overlay) {
        ListeningSyncOverlay.LOCAL_DELETE -> pendingLocalRecord?.let { record ->
            LocalListeningConfirmation(R.string.local_listening_delete, R.string.local_listening_delete_message,
                R.string.local_listening_delete, destructive = true, record = record, onConfirm = ::deleteLocalRecord)
        }
        ListeningSyncOverlay.LOCAL_CLEAR -> LocalListeningConfirmation(
            R.string.local_listening_clear,
            if (verifiedListenBrainz) R.string.local_listening_clear_keep_covers else R.string.local_listening_clear_with_covers,
            R.string.local_listening_continue, destructive = false, onConfirm = ::confirmLocalClear,
        )
        ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM -> LocalListeningConfirmation(
            R.string.local_listening_clear, R.string.local_listening_clear_confirm,
            R.string.local_listening_clear, destructive = true, onConfirm = ::clearLocalRecords,
        )
        else -> null
    }
    val hasCredentials get() = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> listenBrainzAccount != null
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.hasApiCredentials
        ListeningSyncPlatform.DEVICE -> false
    }
    val verifiedListenBrainz: Boolean get() = listenBrainzAccount?.userName != null
    val userName: String? get() = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> listenBrainzAccount?.userName
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.username
        ListeningSyncPlatform.DEVICE -> localProfileName
    }

    val historyScope: ListeningHistoryScope?
        get() = if (isDevice) ListeningHistoryScope.Device else listenBrainzAccount?.userName?.let {
            ListeningHistoryScope.ListenBrainz(it)
        }?.takeIf { platform.hasHistory }

    fun dashboardFor(cloud: ListeningDashboard): ListeningDashboard =
        if (isDevice) deviceDashboard
        else cloud.takeIf { historyScope != null && it.historyScope == historyScope && it.account == listenBrainzAccount }
            ?: ListeningDashboard()

    fun footprintFor(cloud: ListeningFootprint): ListeningFootprint =
        if (isDevice) deviceFootprint
        else cloud.takeIf { historyScope != null && it.historyScope == historyScope && it.account == listenBrainzAccount }
            ?: ListeningFootprint()

    suspend fun loadFootprintDay(
        source: ListeningHistoryScope,
        calendar: FootprintCalendar,
        date: LocalDate,
        offset: Long,
        limit: Int,
    ): List<ListeningRecord>? {
        if (source != historyScope) return null
        return when (source) {
            ListeningHistoryScope.Device -> device.footprintDay(calendar, date, offset, limit)
            is ListeningHistoryScope.ListenBrainz -> {
                val account = listenBrainzAccount ?: return null
                withContext(Dispatchers.IO) {
                    repository.footprint.readLocal(account) { listeningDayRecords(calendar, date, offset, limit) }
                }
            }
        }
    }

    val showDeviceFootprintEmpty get() = isDevice && deviceFootprintLoaded && deviceFootprint.history == null

    fun updateNetwork(capabilities: NetworkCapabilities?) {
        historyNetworkAvailable = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        validatedNetwork = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }

    fun refreshPreferences() {
        enabled = AppPreferences.isListeningSyncEnabled(prefs)
        offline = OfflineModeManager.isEnabled(context)
        lastFmSelected = AppPreferences.isLastFmEnabled(prefs)
        listenBrainzSelected = AppPreferences.isListenBrainzEnabled(prefs)
        localSelected = device.enabled
        localProgressPercent = AppPreferences.localListeningProgressPercent(prefs)
        localAutoNormalize = device.autoNormalizeEnabled
        localSplitArtists = device.splitArtistsEnabled
        localProfileName = device.profileUserName
        localAvatarRevision = device.avatarRevision
        localPreferenceRevision++
    }

    fun updateLocalProgressPercent(value: Int) {
        if (!device.enabled || value !in 1..99 || value == localProgressPercent) return
        prefs.edit { putInt(AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT, value) }
        localProgressPercent = value
    }

    fun setSyncEnabled(value: Boolean) {
        if (value && OfflineModeManager.isEnabled(context)) return
        prefs.edit { putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, value) }
        refreshPreferences()
    }

    fun isSelected(platform: ListeningSyncPlatform): Boolean = when (platform) {
        ListeningSyncPlatform.LAST_FM -> lastFmSelected
        ListeningSyncPlatform.LISTENBRAINZ -> listenBrainzSelected
        ListeningSyncPlatform.DEVICE -> localSelected
    }

    fun setTarget(value: Boolean) {
        if (!enabled || isDevice) return
        AppPreferences.setListeningSyncTarget(prefs, platform.preference, value)
        refreshPreferences()
    }

    fun isConnected(platform: ListeningSyncPlatform): Boolean = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> verifiedListenBrainz
        ListeningSyncPlatform.LAST_FM -> lastFmCredentials.isConnected
        ListeningSyncPlatform.DEVICE -> false
    }

    @StringRes
    fun connectionLabel(platform: ListeningSyncPlatform): Int = when {
        platform == ListeningSyncPlatform.DEVICE -> deviceStatus()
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
        isDevice -> deviceStatus()
        !connected -> connectionLabel(platform)
        historyOffline -> R.string.listening_sync_status_offline
        reporting -> R.string.listening_sync_status_active
        else -> R.string.listening_sync_status_paused
    }

    @StringRes
    private fun deviceStatus(): Int = when {
        !localSelected -> R.string.local_listening_disabled
        devicePauseReason != null -> R.string.listening_sync_status_paused
        else -> R.string.local_listening_active
    }

    suspend fun updateDeviceAvailability() {
        devicePauseReason = withContext(Dispatchers.IO) {
            findDevicePauseReason(context, device)
        }
    }

    fun setLocalRecording(value: Boolean) {
        device.setEnabled(value)
        refreshPreferences()
    }

    fun updateLocalAutoNormalize(value: Boolean) {
        if (localAutoNormalize == value) return
        localAutoNormalize = value
        accountAction(ListeningSyncPlatform.DEVICE, R.string.local_merge_action_failed) {
            try {
                device.setAutoNormalize(value)
            } catch (failure: Exception) {
                localAutoNormalize = device.autoNormalizeEnabled
                throw failure
            }
        }
    }

    fun updateLocalSplitArtists(value: Boolean) {
        if (localSplitArtists == value) return
        localSplitArtists = value
        accountAction(ListeningSyncPlatform.DEVICE, R.string.local_merge_action_failed) {
            try {
                device.setSplitArtists(value)
            } catch (failure: Exception) {
                localSplitArtists = device.splitArtistsEnabled
                throw failure
            }
        }
    }

    fun openLocalProfile(returnToSettings: Boolean = false) {
        if (!isDevice || busy) return
        returnToSettingsFromProfile = returnToSettings
        localProfileNameDraft = localProfileName.orEmpty()
        localProfileError = null
        overlay = ListeningSyncOverlay.LOCAL_PROFILE
    }

    fun dismissLocalProfile() {
        if (overlay != ListeningSyncOverlay.LOCAL_PROFILE || localProfileSaving) return
        if (localAvatarCrop != null) {
            discardLocalAvatarCrop()
            return
        }
        val backToSettings = returnToSettingsFromProfile
        returnToSettingsFromProfile = false
        localProfileError = null
        closeOverlay()
        if (backToSettings) openSettings()
    }

    fun saveLocalProfileName() {
        if (overlay != ListeningSyncOverlay.LOCAL_PROFILE || localProfileSaving) return
        device.setProfileUserName(localProfileNameDraft)
        localProfileName = device.profileUserName
        dismissLocalProfile()
    }

    fun selectLocalAvatar(uri: Uri) {
        if (overlay != ListeningSyncOverlay.LOCAL_PROFILE || localProfileSaving || localAvatarCrop != null) return
        localProfileSaving = true
        localProfileError = null
        scope.launch {
            try {
                val source = device.decodeProfileAvatarSource(uri)
                if (overlay != ListeningSyncOverlay.LOCAL_PROFILE) return@launch
                if (source == null) {
                    localProfileError = R.string.local_listening_avatar_open_failed
                } else {
                    localAvatarCrop = LocalAvatarCropState(source)
                }
            } finally {
                localProfileSaving = false
            }
        }
    }

    fun discardLocalAvatarCrop() {
        if (localProfileSaving) return
        localAvatarCrop = null
        localProfileError = null
    }

    fun saveLocalAvatarCrop() {
        val crop = localAvatarCrop ?: return
        if (localProfileSaving) return
        val transform = crop.transform
        localProfileSaving = true
        localProfileError = null
        scope.launch {
            try {
                if (device.saveCroppedProfileAvatar(crop.source, transform)) {
                    localAvatarRevision = device.avatarRevision
                    localAvatarCrop = null
                } else {
                    localProfileError = R.string.local_listening_avatar_save_failed
                }
            } finally {
                localProfileSaving = false
            }
        }
    }

    fun clearLocalAvatar() {
        if (localProfileSaving) return
        localProfileSaving = true
        localProfileError = null
        scope.launch {
            try {
                device.clearProfileAvatar()
                localAvatarRevision = device.avatarRevision
            } finally {
                localProfileSaving = false
            }
        }
    }

    fun openLocalMergeManager(initialKind: LocalMergeKind? = null) {
        if (!isDevice) return
        val target = initialKind ?: if (visibleTab == ListeningSyncTab.CHARTS) {
            LocalMergeKind.fromDimension(chartDimension)
        } else LocalMergeKind.SONG
        overlay = ListeningSyncOverlay.LOCAL_MERGE_MANAGER
        mergeState.openManager(target)
    }

    suspend fun loadDeviceHistory(
        chart: ListeningChartKey?,
        request: LocalHistoryRequest,
        calendar: FootprintCalendar,
        now: Long,
        playing: ListeningTrack?,
    ) {
        val token = ++deviceLoadGeneration
        val current = deviceDashboard
        val revision = device.revision.value
        val needsChart = chart != null && (
            current.localRevision != revision ||
                current.snapshot.chart(chart, coveredOnly = true) == null
        )
        val needsPage = visibleTab == ListeningSyncTab.HISTORY && (
            current.localPage == null ||
                current.localPage.revision != revision ||
                current.localPage.request != request
        )
        if (current.localRevision == null || needsChart || needsPage) {
            deviceDashboard = current.copy(refreshing = true, issue = null)
        }
        try {
            val next = device.dashboard(
                previous = current,
                calendar = calendar,
                now = now,
                tabShowsHistory = visibleTab == ListeningSyncTab.HISTORY,
                chart = chart,
                request = request,
                playing = playing.takeIf { localSelected },
            )
            if (token == deviceLoadGeneration) {
                deviceDashboard = next.copy(refreshing = false)
            }
        } catch (cancelled: CancellationException) {
            if (token == deviceLoadGeneration && deviceDashboard.refreshing) {
                deviceDashboard = deviceDashboard.copy(refreshing = false)
            }
            throw cancelled
        } catch (_: Exception) {
            if (token == deviceLoadGeneration) {
                deviceDashboard = deviceDashboard.copy(refreshing = false, issue = ListeningReadIssue.ERROR)
                notices[ListeningSyncPlatform.DEVICE] = R.string.local_listening_read_failed
            }
        }
    }

    suspend fun loadDeviceFootprint(calendar: FootprintCalendar) {
        try {
            deviceFootprint = device.footprint(calendar)
            deviceFootprintLoaded = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            deviceFootprintLoaded = false
            notices[ListeningSyncPlatform.DEVICE] = R.string.local_listening_read_failed
        }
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
            platform = when {
                openDevice || remembered == ListeningSyncPlatform.DEVICE -> ListeningSyncPlatform.DEVICE
                else -> remembered?.takeIf(::isConnected)
                    ?: ListeningSyncPlatform.entries.firstOrNull(::isConnected)
                    ?: remembered?.takeIf { connectionLabel(it) != R.string.lastfm_not_connected }
                    ?: ListeningSyncPlatform.entries.firstOrNull {
                        it.requiresAccount && connectionLabel(it) != R.string.lastfm_not_connected
                    }
                    ?: ListeningSyncPlatform.DEVICE
            }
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

    suspend fun loadPendingUploads() {
        val user = listenBrainzAccount?.userName ?: return
        try {
            val records = withContext(Dispatchers.IO) { pendingQueue.records(user).asReversed() }
            if (listenBrainzAccount?.userName != user) return
            pendingUploadOwner = user
            pendingUploads = records
        } catch (failure: CancellationException) {
            throw failure
        } catch (_: Exception) {
            AppLogger.getInstance().e("ListenBrainz", "Could not read pending listens")
        }
    }

    fun pendingUploadsFor(page: Int, rows: List<ListeningHistoryRow>): List<PendingListenBrainzListen> {
        if (page != 1 || platform != ListeningSyncPlatform.LISTENBRAINZ || pendingUploadOwner != listenBrainzAccount?.userName) {
            return emptyList()
        }
        return pendingUploads.filterNot { entry -> rows.any { entry.matches(it.record) } }
    }

    suspend fun observeSubmissions() {
        repository.successfulSubmissions.collectLatest { account ->
            if (account != listenBrainzAccount) return@collectLatest
            delay(5_000)
            if (!cleaningHistory && account == listenBrainzAccount && footprint.value.history?.revision == null) {
                refreshRequest++
            }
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
        val nextPage = pages.loadedPage(historyPage) + 1
        if (pages.isLocal) {
            if (pages.hasPage(nextPage)) showHistoryPage(nextPage)
            return
        }
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: return
        val current = dashboard.value
        if (platform != ListeningSyncPlatform.LISTENBRAINZ || current.account != account) return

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
        !isDevice && !loadingHistoryPage && !historyOffline && !cleaningHistory && !dashboard.refreshing && !dashboard.older.loading &&
            dashboard.localRevision == null && !dashboard.historyExhausted && dashboard.snapshot.recent != null

    @StringRes
    fun olderHistoryHint(dashboard: ListeningDashboard, pages: ListeningHistoryPages, page: Int): Int? = when {
        isDevice || pages.isLocal -> R.string.listening_sync_history_end.takeUnless { pages.hasPage(page + 1) }
        !pages.hasPage(page + 1) && historyOffline -> R.string.listening_sync_history_offline
        !pages.hasPage(page + 1) && dashboard.historyExhausted -> R.string.listening_sync_history_end
        !pages.hasFullPage(page + 1) && !historyOffline -> dashboard.older.issue?.label
        else -> null
    }

    fun openSettings() {
        notices.remove(platform)
        helpExpanded = false
        overlay = if (isDevice) ListeningSyncOverlay.LOCAL_SETTINGS else ListeningSyncOverlay.ACCOUNT
    }

    @StringRes
    fun transferDialogTitle(): Int {
        val direction = transferDirection ?: return R.string.history_transfer_title
        return platform.historyTransferOptions.firstOrNull { it.direction == direction }?.label ?: direction.label()
    }

    fun openTransfer() {
        val settings = if (isDevice) ListeningSyncOverlay.LOCAL_SETTINGS else ListeningSyncOverlay.ACCOUNT
        if (overlay != settings || busy || platform.historyTransferOptions.isEmpty()) return
        disposeTransfer()
        overlay = ListeningSyncOverlay.HISTORY_TRANSFER
    }

    fun dismissTransfer() {
        if (overlay != ListeningSyncOverlay.HISTORY_TRANSFER) return
        closeOverlay()
        openSettings()
    }

    fun finishTransfer() {
        if (overlay != ListeningSyncOverlay.HISTORY_TRANSFER || transferBusy) return
        val pushedToBrainz = transferDirection == HistoryTransferDirection.DEVICE_TO_BRAINZ &&
            (transferResult?.toAdd ?: 0) > 0
        closeOverlay()
        if (pushedToBrainz && platform == ListeningSyncPlatform.LISTENBRAINZ) {
            refreshHistory()
        }
    }

    fun cancelTransfer() {
        if (overlay != ListeningSyncOverlay.HISTORY_TRANSFER) return
        transferJob?.cancel()
        transferJob = null
        dismissTransfer()
    }

    fun openApplePrivacyPage(launchContext: Context) {
        openLink(launchContext, APPLE_PRIVACY_URL, ListeningSyncPlatform.DEVICE)
    }

    fun selectTransferDirection(direction: HistoryTransferDirection) {
        if (overlay != ListeningSyncOverlay.HISTORY_TRANSFER || transferBusy ||
            platform.historyTransferOptions.none { it.direction == direction }
        ) return
        transferCloudPlan?.close()
        transferCloudPlan = null
        transferResult = null
        transferError = null
        transferNeedsAccount = false
        transferNeedsConsent = false
        transferDirection = direction
        if (direction == HistoryTransferDirection.APPLE_TO_DEVICE) return
        startBrainzTransferFlow(direction)
    }

    private fun startBrainzTransferFlow(direction: HistoryTransferDirection) {
        val account = listenBrainzAccount?.takeIf { it.userName != null }
        if (account == null) {
            transferNeedsAccount = true
            return
        }
        runTransfer {
            val allowed = withContext(Dispatchers.IO) {
                listenBrainzStore.historyConsent(account) == ListeningHistoryConsent.ALLOWED
            }
            if (!allowed) {
                transferNeedsConsent = true
                return@runTransfer
            }
            executeBrainzDirection(direction, account)
        }
    }

    fun allowAndContinueTransfer() {
        val direction = transferDirection ?: return
        val account = listenBrainzAccount?.takeIf { it.userName != null } ?: run {
            transferNeedsConsent = false
            transferNeedsAccount = true
            return
        }
        runTransfer {
            if (!repository.footprint.chooseHistory(account, allow = true, onlyIfOffered = false)) {
                throw HistoryTransferFailure(HistoryTransferIssue.ACCOUNT)
            }
            transferNeedsConsent = false
            executeBrainzDirection(direction, account)
        }
    }

    fun retryTransfer() {
        val direction = transferDirection ?: return
        if (transferBusy || direction == HistoryTransferDirection.APPLE_TO_DEVICE) return
        transferError = null
        transferResult = null
        startBrainzTransferFlow(direction)
    }

    private suspend fun executeBrainzDirection(
        direction: HistoryTransferDirection,
        account: ListenBrainzSecureStore.Account,
    ) {
        when (direction) {
            HistoryTransferDirection.BRAINZ_TO_DEVICE -> {
                transferResult = transfer.importBrainzToDevice(
                    account = account,
                    networkAvailable = historyNetworkAvailable,
                    onProgress = ::reportTransferProgress,
                )
            }
            HistoryTransferDirection.DEVICE_TO_BRAINZ -> {
                val plan = transfer.prepareDeviceToBrainz(
                    account = account,
                    networkAvailable = historyNetworkAvailable,
                    onProgress = ::reportTransferProgress,
                )
                if (plan.canConfirm) {
                    transferCloudPlan = plan
                } else {
                    val counts = plan.counts
                    plan.close()
                    transferResult = counts
                }
            }
            HistoryTransferDirection.APPLE_TO_DEVICE -> Unit
        }
    }

    fun openTransferAccount() {
        if (overlay != ListeningSyncOverlay.HISTORY_TRANSFER) return
        closeOverlay()
        selectPlatform(ListeningSyncPlatform.LISTENBRAINZ)
        login()
    }

    fun importAppleFiles(files: List<Uri>) {
        if (transferDirection != HistoryTransferDirection.APPLE_TO_DEVICE || files.isEmpty() || transferBusy) return
        runTransfer {
            transferResult = transfer.importAppleToDevice(files, ::reportTransferProgress)
        }
    }

    fun confirmTransfer() {
        if (transferBusy) return
        val plan = transferCloudPlan?.takeIf { it.canConfirm } ?: return
        runTransfer {
            transferCloudPlan = null
            try {
                transferResult = transfer.confirmDeviceToBrainz(
                    plan = plan,
                    networkAvailable = historyNetworkAvailable,
                    onProgress = ::reportTransferProgress,
                )
            } finally {
                plan.close()
            }
        }
    }

    private fun reportTransferProgress(progress: HistoryTransferProgress) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            transferProgress = progress
        } else {
            scope.launch(Dispatchers.Main.immediate) {
                if (transferBusy) transferProgress = progress
            }
        }
    }

    fun disposeTransfer() {
        transferJob?.cancel()
        transferJob = null
        transferCloudPlan?.close()
        transferCloudPlan = null
        transferProgress = null
        transferDirection = null
        transferResult = null
        transferError = null
        transferNeedsAccount = false
        transferNeedsConsent = false
    }

    private fun runTransfer(block: suspend () -> Unit) {
        if (transferBusy || overlay != ListeningSyncOverlay.HISTORY_TRANSFER) return
        transferError = null
        transferResult = null
        transferProgress = null
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: HistoryTransferFailure) {
                when (failure.issue) {
                    HistoryTransferIssue.ACCOUNT -> transferNeedsAccount = true
                    HistoryTransferIssue.CONSENT -> transferNeedsConsent = true
                    HistoryTransferIssue.FORMAT -> transferError = R.string.history_transfer_format_error
                    HistoryTransferIssue.CHANGED -> transferError = R.string.history_transfer_changed
                    HistoryTransferIssue.OFFLINE -> transferError = R.string.history_transfer_offline
                    HistoryTransferIssue.RATE_LIMITED -> transferError = R.string.listening_sync_rate_limited
                }
            } catch (failure: Exception) {
                transferError = R.string.history_transfer_failed
                AppLogger.getInstance().e("ListeningHistory", "Could not complete the history transfer", failure)
            } finally {
                if (transferJob === coroutineContext.job) {
                    transferJob = null
                    transferProgress = null
                }
            }
        }
        transferJob = job
        job.start()
    }

    fun requestLocalDelete(record: ListeningRecord) {
        if (!canDeleteRecord || record.localKey == null || busy) return
        pendingLocalRecord = record
        overlay = ListeningSyncOverlay.LOCAL_DELETE
    }

    private fun deleteLocalRecord() {
        val record = pendingLocalRecord ?: return
        if (!isDevice || overlay != ListeningSyncOverlay.LOCAL_DELETE) return
        closeOverlay()
        accountAction(ListeningSyncPlatform.DEVICE, R.string.local_listening_delete_failed) {
            device.delete(record)
            groupSizes = groupSizes - record.key
        }
    }

    fun requestLocalClear() {
        if (isDevice && canClearLocal) overlay = ListeningSyncOverlay.LOCAL_CLEAR
    }

    private fun confirmLocalClear() {
        if (overlay == ListeningSyncOverlay.LOCAL_CLEAR) {
            keepMergeRulesOnClear = false
            overlay = ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM
        }
    }

    private fun clearLocalRecords() {
        if (!isDevice || overlay != ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM) return
        val keepRules = keepMergeRulesOnClear
        closeOverlay()
        resetHistoryPage()
        accountAction(ListeningSyncPlatform.DEVICE, R.string.local_listening_clear_failed) {
            cleaningHistory = true
            try {
                withContext(NonCancellable) { device.clear(keepMergeRules = keepRules) }
                notices[ListeningSyncPlatform.DEVICE] = R.string.local_listening_cleared
            } finally {
                cleaningHistory = false
            }
        }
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
        if (overlay == ListeningSyncOverlay.HISTORY_TRANSFER) disposeTransfer()
        if (overlay == ListeningSyncOverlay.CREDENTIALS) {
            token = ""
            apiKey = lastFmCredentials.apiKey
            apiSecret = lastFmCredentials.apiSecret
        }
        pendingLocalRecord = null
        localAvatarCrop = null
        keepMergeRulesOnClear = false
        mergeState.dismissDialogs()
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
            ListeningSyncPlatform.DEVICE -> null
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
            platform == ListeningSyncPlatform.LISTENBRAINZ && overlay != ListeningSyncOverlay.HISTORY_TRANSFER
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
                        ListeningSyncManager.of(context).changeAccount(ListeningDestination.LAST_FM) {
                            lastFmStore.clearAll(expectedLastFm)
                        }
                    }
                    updateLastFm()
                }
                ListeningSyncPlatform.LISTENBRAINZ -> if (expectedListenBrainz != null) {
                    cleaningHistory = true
                    try {
                        withContext(NonCancellable) {
                            repository.disconnect(expectedListenBrainz)
                        }
                        listenBrainzAccount = null
                        tab = ListeningSyncTab.OVERVIEW
                        token = ""
                    } finally {
                        cleaningHistory = false
                    }
                }
                ListeningSyncPlatform.DEVICE -> return@accountAction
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
        const val APPLE_PRIVACY_URL = "https://privacy.apple.com/"
        internal const val LAST_PLATFORM = "listening_sync_last_viewed_platform"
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

internal val PendingListenPhase.label: Int
    @StringRes get() = when (this) {
        PendingListenPhase.READY -> R.string.listening_sync_pending_upload
        PendingListenPhase.UNCONFIRMED, PendingListenPhase.ACCEPTED -> R.string.listening_sync_pending_confirmation
        PendingListenPhase.REJECTED -> R.string.listening_sync_upload_rejected
    }

internal fun PendingListenBrainzListen.historyRow(): ListeningHistoryRow =
    ListeningHistoryRow(ListeningRecord(track, listenedAt, localKey = id))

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
    playingNow?.takeIf {
        historyScope == ListeningHistoryScope.Device ||
            !offline && now - it.updatedAt in -30L until ListeningSyncReadRepository.NOW_PLAYING_TTL
    }?.value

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

@StringRes
private fun findDevicePauseReason(
    context: Context,
    device: LocalListeningHistoryRepository,
): Int? = when {
    !device.playbackAvailable -> R.string.local_listening_service_paused
    context.packageName !in NotificationManagerCompat.getEnabledListenerPackages(context) ->
        R.string.local_listening_permission_paused
    ParserRuleHelper.loadRules(context).none { it.enabled && it.useLocalListening } ->
        R.string.local_listening_players_paused
    else -> null
}

internal enum class ListeningProfileTone { NONE, ACTIVE, WARNING, MUTED }

internal data class ListeningProfileSnapshot(
    val listenBrainzConnected: Boolean = false,
    val listenBrainzPending: Boolean = false,
    val listenBrainzUserName: String? = null,
    val listenBrainzSelected: Boolean = false,
    val lastFmConnected: Boolean = false,
    val lastFmPending: Boolean = false,
    val lastFmUserName: String? = null,
    val lastFmSelected: Boolean = false,
    val masterSyncEnabled: Boolean = false,
    val localEnabled: Boolean = false,
    val localPaused: Boolean = false,
    val offlineMode: Boolean = false,
    val lastViewedPlatform: ListeningSyncPlatform? = null,
    val localUserName: String? = null,
    val localAvatarRevision: Long = 0L,
)

internal sealed interface ListeningProfileSubtitle {
    data object Default : ListeningProfileSubtitle
    data object OfflineUnconfigured : ListeningProfileSubtitle
    data object LocalActive : ListeningProfileSubtitle
    data object LocalActiveCloudOffline : ListeningProfileSubtitle
    data class CloudSyncing(val platforms: List<ListeningSyncPlatform>) : ListeningProfileSubtitle
    data class MixedActive(val cloudPlatforms: List<ListeningSyncPlatform>) : ListeningProfileSubtitle
    data class CloudOffline(val platforms: List<ListeningSyncPlatform>) : ListeningProfileSubtitle
    data class Paused(val platforms: List<ListeningSyncPlatform>, val includesLocal: Boolean) : ListeningProfileSubtitle
    data class SinglePending(val platform: ListeningSyncPlatform) : ListeningProfileSubtitle
    data object BothPending : ListeningProfileSubtitle
}

internal data class ListeningProfileSummary(
    val accountName: String? = null,
    val subtitle: ListeningProfileSubtitle = ListeningProfileSubtitle.Default,
    val tone: ListeningProfileTone = ListeningProfileTone.NONE,
    val localAvatarRevision: Long = 0L,
) {
    val avatarInitial: String?
        get() = firstAvatarGlyph(accountName)
}

internal fun firstAvatarGlyph(name: String?): String? {
    val trimmed = name?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return String(Character.toChars(trimmed.codePointAt(0))).uppercase(Locale.getDefault())
}

private fun pickAccountName(
    candidates: List<ListeningSyncPlatform>,
    lbName: String?,
    lfmName: String?,
    lastViewedPlatform: ListeningSyncPlatform?,
): String? {
    fun nameOf(platform: ListeningSyncPlatform): String? = when (platform) {
        ListeningSyncPlatform.LISTENBRAINZ -> lbName
        ListeningSyncPlatform.LAST_FM -> lfmName
        ListeningSyncPlatform.DEVICE -> null
    }
    val preferred = lastViewedPlatform?.takeIf { it in candidates }?.let(::nameOf)
    return preferred ?: candidates.firstNotNullOfOrNull(::nameOf)
}

internal fun resolveListeningProfileSummary(snapshot: ListeningProfileSnapshot): ListeningProfileSummary {
    val lbName = snapshot.listenBrainzUserName?.trim()?.takeIf(String::isNotEmpty)
        ?.takeIf { snapshot.listenBrainzConnected }
    val lfmName = snapshot.lastFmUserName?.trim()?.takeIf(String::isNotEmpty)
        ?.takeIf { snapshot.lastFmConnected }
    val connected = buildList {
        if (snapshot.listenBrainzConnected) add(ListeningSyncPlatform.LISTENBRAINZ)
        if (snapshot.lastFmConnected) add(ListeningSyncPlatform.LAST_FM)
    }
    val selectedConnected = buildList {
        if (snapshot.listenBrainzConnected && snapshot.listenBrainzSelected) add(ListeningSyncPlatform.LISTENBRAINZ)
        if (snapshot.lastFmConnected && snapshot.lastFmSelected) add(ListeningSyncPlatform.LAST_FM)
    }
    val activeCloud = if (snapshot.masterSyncEnabled && !snapshot.offlineMode) selectedConnected else emptyList()
    val offlineCloud = if (snapshot.masterSyncEnabled && snapshot.offlineMode) selectedConnected else emptyList()
    val pending = buildList {
        if (!snapshot.listenBrainzConnected && snapshot.listenBrainzPending) add(ListeningSyncPlatform.LISTENBRAINZ)
        if (!snapshot.lastFmConnected && snapshot.lastFmPending) add(ListeningSyncPlatform.LAST_FM)
    }
    val localActive = snapshot.localEnabled && !snapshot.localPaused
    val localPaused = snapshot.localEnabled && snapshot.localPaused
    val localName = normalizeLocalProfileName(snapshot.localUserName)
    val accountName = if (snapshot.lastViewedPlatform == ListeningSyncPlatform.DEVICE && localName != null) {
        localName
    } else {
        pickAccountName(
            candidates = activeCloud.ifEmpty { selectedConnected.ifEmpty { connected } },
            lbName = lbName,
            lfmName = lfmName,
            lastViewedPlatform = snapshot.lastViewedPlatform,
        ) ?: localName
    }
    val base = when {
        activeCloud.isNotEmpty() && localActive -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.MixedActive(activeCloud),
            tone = ListeningProfileTone.ACTIVE,
        )
        activeCloud.isNotEmpty() -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.CloudSyncing(activeCloud),
            tone = ListeningProfileTone.ACTIVE,
        )
        localActive && offlineCloud.isNotEmpty() -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.LocalActiveCloudOffline,
            tone = ListeningProfileTone.ACTIVE,
        )
        localActive -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.LocalActive,
            tone = ListeningProfileTone.ACTIVE,
        )
        localPaused -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.Paused(
                platforms = if (snapshot.offlineMode) emptyList() else selectedConnected,
                includesLocal = true,
            ),
            tone = ListeningProfileTone.WARNING,
        )
        offlineCloud.isNotEmpty() -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.CloudOffline(offlineCloud),
            tone = ListeningProfileTone.MUTED,
        )
        connected.isNotEmpty() -> ListeningProfileSummary(
            accountName = accountName,
            subtitle = ListeningProfileSubtitle.Paused(
                platforms = selectedConnected.ifEmpty { connected },
                includesLocal = false,
            ),
            tone = ListeningProfileTone.WARNING,
        )
        pending.size == 2 -> ListeningProfileSummary(
            subtitle = ListeningProfileSubtitle.BothPending,
            tone = ListeningProfileTone.WARNING,
        )
        pending.size == 1 -> ListeningProfileSummary(
            subtitle = ListeningProfileSubtitle.SinglePending(pending.first()),
            tone = ListeningProfileTone.WARNING,
        )
        snapshot.offlineMode -> ListeningProfileSummary(
            subtitle = ListeningProfileSubtitle.OfflineUnconfigured,
            tone = ListeningProfileTone.NONE,
        )
        else -> ListeningProfileSummary()
    }
    return base.copy(
        accountName = base.accountName ?: localName,
        localAvatarRevision = snapshot.localAvatarRevision,
    )
}

@Composable
internal fun rememberListeningProfileSummary(): ListeningProfileSummary {
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember(appContext) { AppPreferences.of(appContext) }
    val device = remember(appContext) { LocalListeningHistoryRepository.of(appContext) }
    val lastFmStore = remember(appContext) { LastFmSecureStore(appContext) }
    val listenBrainzStore = remember(appContext) { ListenBrainzSecureStore(appContext) }
    val repository = remember(appContext) { ListeningSyncReadRepository.of(appContext) }
    val restoreCount by repository.restoredCredentials.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }
    var summary by remember { mutableStateOf(ListeningProfileSummary()) }

    DisposableEffect(appContext, lifecycleOwner) {
        val mainHandler = Handler(Looper.getMainLooper())
        val triggerRefresh: () -> Unit = {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                refreshTick++
            } else {
                mainHandler.post { refreshTick++ }
            }
        }
        val appListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null ||
                key == AppPreferences.Keys.LISTENING_SYNC_ENABLED ||
                key == AppPreferences.Keys.LASTFM_ENABLED ||
                key == AppPreferences.Keys.LISTENBRAINZ_ENABLED ||
                key == OfflineModeManager.KEY_FULLY_OFFLINE_MODE ||
                key == AppPreferences.Keys.PARSER_RULES_JSON ||
                key == "service_enabled" ||
                key == ListeningSyncSettingsState.LAST_PLATFORM
            ) {
                triggerRefresh()
            }
        }
        val localListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null ||
                key == AppPreferences.Keys.LOCAL_LISTENING_ENABLED ||
                key == AppPreferences.Keys.LOCAL_LISTENING_USERNAME ||
                key == AppPreferences.Keys.LOCAL_LISTENING_AVATAR_REV
            ) {
                triggerRefresh()
            }
        }
        val secureListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            triggerRefresh()
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) triggerRefresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(appListener)
        device.recordingPreferences.registerOnSharedPreferenceChangeListener(localListener)
        val unregisterLastFm = lastFmStore.registerChangeListener(secureListener)
        val unregisterListenBrainz = listenBrainzStore.registerChangeListener(secureListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregisterListenBrainz()
            unregisterLastFm()
            device.recordingPreferences.unregisterOnSharedPreferenceChangeListener(localListener)
            prefs.unregisterOnSharedPreferenceChangeListener(appListener)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    LaunchedEffect(appContext, refreshTick, restoreCount) {
        val snapshot = withContext(Dispatchers.IO) {
            val listenBrainz = listenBrainzStore.getAccount()
            val lastFm = lastFmStore.getCredentials()
            val localEnabled = device.enabled
            val localPaused = localEnabled && findDevicePauseReason(appContext, device) != null
            val lastViewed = ListeningSyncPlatform.entries.firstOrNull {
                it.name == prefs.getString(ListeningSyncSettingsState.LAST_PLATFORM, null)
            }
            ListeningProfileSnapshot(
                listenBrainzConnected = listenBrainz?.userName != null,
                listenBrainzPending = listenBrainz != null && listenBrainz.userName == null,
                listenBrainzUserName = listenBrainz?.userName,
                listenBrainzSelected = AppPreferences.isListenBrainzEnabled(prefs),
                lastFmConnected = lastFm.isConnected,
                lastFmPending = lastFm.hasApiCredentials && !lastFm.isConnected,
                lastFmUserName = lastFm.username,
                lastFmSelected = AppPreferences.isLastFmEnabled(prefs),
                masterSyncEnabled = AppPreferences.isListeningSyncEnabled(prefs),
                localEnabled = localEnabled,
                localPaused = localPaused,
                offlineMode = OfflineModeManager.isEnabled(appContext),
                lastViewedPlatform = lastViewed,
                localUserName = device.profileUserName,
                localAvatarRevision = device.avatarRevision,
            )
        }
        summary = resolveListeningProfileSummary(snapshot)
    }

    return summary
}

@Composable
internal fun ListeningProfileSummary.resolveSubtitleText(): String = when (val s = subtitle) {
    ListeningProfileSubtitle.Default -> stringResource(R.string.lastfm_settings_summary)
    ListeningProfileSubtitle.OfflineUnconfigured ->
        stringResource(R.string.listening_profile_offline_unconfigured)
    ListeningProfileSubtitle.LocalActive -> stringResource(
        R.string.listening_sync_account_subtitle,
        stringResource(R.string.local_listening_title),
        stringResource(R.string.local_listening_active),
    )
    ListeningProfileSubtitle.LocalActiveCloudOffline ->
        stringResource(R.string.listening_profile_local_cloud_offline)
    is ListeningProfileSubtitle.CloudSyncing -> stringResource(
        R.string.listening_sync_account_subtitle,
        joinPlatformLabels(s.platforms.map { stringResource(it.label) }),
        stringResource(R.string.listening_profile_syncing),
    )
    is ListeningProfileSubtitle.MixedActive -> joinPlatformLabels(
        s.cloudPlatforms.map { stringResource(it.label) } + stringResource(R.string.local_listening_toolbar)
    )
    is ListeningProfileSubtitle.CloudOffline -> stringResource(
        R.string.listening_sync_account_subtitle,
        joinPlatformLabels(s.platforms.map { stringResource(it.label) }),
        stringResource(R.string.listening_sync_status_offline),
    )
    is ListeningProfileSubtitle.Paused -> if (s.includesLocal) {
        val labels = if (s.platforms.isEmpty()) {
            listOf(stringResource(R.string.local_listening_title))
        } else {
            s.platforms.map { stringResource(it.label) } + stringResource(R.string.local_listening_toolbar)
        }
        stringResource(
            R.string.listening_sync_account_subtitle,
            joinPlatformLabels(labels),
            stringResource(R.string.listening_profile_paused),
        )
    } else {
        stringResource(
            R.string.listening_sync_account_subtitle,
            joinPlatformLabels(s.platforms.map { stringResource(it.label) }),
            stringResource(R.string.listening_sync_status_paused),
        )
    }
    is ListeningProfileSubtitle.SinglePending -> stringResource(
        R.string.listening_sync_account_subtitle,
        stringResource(s.platform.label),
        stringResource(s.platform.pendingStatusRes()),
    )
    ListeningProfileSubtitle.BothPending -> stringResource(R.string.listening_profile_two_pending)
}

@Composable
private fun joinPlatformLabels(labels: List<String>): String =
    labels.reduce { acc, item -> stringResource(R.string.listening_profile_platform_pair, acc, item) }

@StringRes
private fun ListeningSyncPlatform.pendingStatusRes(): Int =
    if (this == ListeningSyncPlatform.LISTENBRAINZ) {
        R.string.listening_sync_awaiting_verification
    } else {
        R.string.listening_sync_awaiting_authorization
    }
