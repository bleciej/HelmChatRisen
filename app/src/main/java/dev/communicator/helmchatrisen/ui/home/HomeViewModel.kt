package dev.communicator.helmchatrisen.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.communicator.helmchatrisen.data.RecentRoom
import dev.communicator.helmchatrisen.jitsi.JitsiCallManager
import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import dev.communicator.helmchatrisen.jitsi.ServerAuthProbe
import dev.communicator.helmchatrisen.jitsi.normalizeServerUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Immutable state of the home / join screen.
 */
data class HomeUiState(
    val roomName: String = "",
    val displayName: String = "",
    val useCustomServer: Boolean = false,
    val selectedServerUrl: String = JitsiCallManager.DEFAULT_SERVER_URL,
    val customServerUrl: String = "",
    val jwtToken: String = "",
    val servers: List<JitsiServer> = JitsiServers.presets,
    /**
     * Whether the selected server requires a signed-in moderator to start a new room.
     *
     * Set by [HomeViewModel] from the deployment's own `config.js`, so the host prompt only
     * appears for servers that really enable secure domain or token authentication. It is not
     * tied to any host name.
     */
    val conferenceAuthRequired: Boolean = false,
) {
    /** Server currently picked in the drop-down, falling back to the first available entry. */
    val selectedServer: JitsiServer
        get() = servers.firstOrNull { it.url.equals(selectedServerUrl, ignoreCase = true) }
            ?: servers.firstOrNull()
            ?: JitsiServers.default

    /** Server URL that will actually be used when joining. */
    val effectiveServerUrl: String
        get() = if (useCustomServer) {
            customServerUrl.trim()
        } else {
            selectedServerUrl
        }

    /** True when a custom URL or at least one stored server is available for joining. */
    val isServerUrlValid: Boolean
        get() = if (useCustomServer) {
            customServerUrl.isNotBlank() && customServerUrl.none(Char::isWhitespace)
        } else {
            servers.isNotEmpty()
        }

    /** True when the rider can share an invite link for the entered room. */
    val canInvite: Boolean
        get() = roomName.isNotBlank() && isServerUrlValid

    val canJoin: Boolean
        get() = roomName.isNotBlank() && isServerUrlValid
}

/**
 * Validated parameters for starting an audio-only call.
 *
 * @param roomName the validated Jitsi room to join.
 * @param serverUrl the base URL of the Jitsi deployment hosting the room.
 * @param displayName the rider's display name, or `null` to let the call layer use its default.
 * @param token an optional JWT for token-authenticated deployments.
 * @param hostSetup start with the embedded Jitsi UI visible; reserved for a future in-app
 *   token-auth flow.
 * @param conferenceAuthRequired whether the deployment needs a signed-in host to start the room,
 *   as detected by [ServerAuthProbe]. The call screen uses it to offer the browser host action
 *   while the participant waits for the room to start.
 */
data class CallRequest(
    val roomName: String,
    val serverUrl: String,
    val displayName: String?,
    val token: String? = null,
    val hostSetup: Boolean = false,
    val conferenceAuthRequired: Boolean = false,
)

/**
 * Holds the join form state. The actual call lifecycle is owned by the call layer
 * (JitsiCallManager / AudioCallService) and will be wired in a later step.
 *
 * @param probeServerAuth checks whether a server requires a signed-in moderator. It is a
 *   parameter so tests can replace the network lookup; production uses [ServerAuthProbe].
 */
class HomeViewModel(
    private val probeServerAuth: suspend (String) -> Boolean,
) : ViewModel() {

    /** Creates the production view model that probes servers over the network. */
    constructor() : this(ServerAuthProbe::probe)

    private val callManager = JitsiCallManager.getInstance()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var moderatorProbeJob: Job? = null

    /** Server URL whose moderator-auth result is currently reflected in [uiState]. */
    private var lastProbedUrl: String? = null

    init {
        // Probe the default server on startup so the host prompt is ready before the first join.
        probeModeratorRequirement(_uiState.value.effectiveServerUrl)
    }

    fun onRoomNameChange(value: String) {
        _uiState.update { it.copy(roomName = value) }
    }

    /** Replaces the room name with a fresh random letter-only suggestion. */
    fun onGenerateRoomName() {
        _uiState.update { it.copy(roomName = RoomNameGenerator.generate()) }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update { it.copy(displayName = value) }
    }

    fun onUseCustomServerChange(enabled: Boolean) {
        _uiState.update { current ->
            current.copy(
                useCustomServer = enabled,
                customServerUrl = if (enabled) current.customServerUrl else "",
                jwtToken = if (enabled) current.jwtToken else "",
            )
        }
        probeModeratorRequirement(_uiState.value.effectiveServerUrl)
    }

    /**
     * Replaces the selectable server list, keeping the current choice when it is still available.
     *
     * When the rider removed the selected server, the first remaining server is selected so the
     * picker never shows a stale entry. An empty list leaves the URL untouched; the home screen
     * then asks the rider to add a server or use the custom-server form.
     *
     * @param servers the servers currently stored by the repository.
     */
    fun onServersChanged(servers: List<JitsiServer>) {
        _uiState.update { current ->
            val selectionStillAvailable = servers.any {
                it.url.equals(current.selectedServerUrl, ignoreCase = true)
            }
            current.copy(
                servers = servers,
                selectedServerUrl = if (selectionStillAvailable) {
                    current.selectedServerUrl
                } else {
                    servers.firstOrNull()?.url ?: current.selectedServerUrl
                },
            )
        }
        probeModeratorRequirement(_uiState.value.effectiveServerUrl)
    }

    /** Picks a server from the drop-down. */
    fun onServerSelected(server: JitsiServer) {
        _uiState.update {
            it.copy(
                selectedServerUrl = server.url,
                useCustomServer = false,
                customServerUrl = "",
                jwtToken = "",
            )
        }
        probeModeratorRequirement(server.url)
    }

    fun onCustomServerUrlChange(value: String) {
        _uiState.update { it.copy(customServerUrl = value) }
        probeModeratorRequirement(_uiState.value.effectiveServerUrl, debounceMs = CUSTOM_URL_DEBOUNCE_MS)
    }

    fun onJwtTokenChange(value: String) {
        _uiState.update { it.copy(jwtToken = value) }
    }

    /**
     * Pre-fills the join form with a previously used room, so starting a familiar ride
     * takes a single tap.
     */
    fun applyRecentRoom(room: RecentRoom) {
        val serverUrl = callManager.sanitizeServerUrl(room.serverUrl)
        _uiState.update { current ->
            val savedServer = JitsiServers.byUrl(serverUrl, current.servers)
            current.copy(
                roomName = room.roomName,
                displayName = room.displayName.orEmpty(),
                useCustomServer = savedServer == null,
                selectedServerUrl = savedServer?.url ?: JitsiServers.default.url,
                customServerUrl = if (savedServer == null) serverUrl else "",
                jwtToken = "",
            )
        }
        probeModeratorRequirement(_uiState.value.effectiveServerUrl)
    }

    /**
     * Builds a validated [CallRequest] or returns `null` when the form is incomplete.
     *
     * The request carries the last moderator-auth probe result, so an in-call host card appears
     * only on deployments that really require a signed-in host.
     *
     * @param hostSetup when true the call screen opens with Jitsi's own UI on top; reserved for a
     *   future in-app token-auth flow, the current host sign-in runs in the browser.
     */
    fun createCallRequest(hostSetup: Boolean = false): CallRequest? {
        val state = _uiState.value
        if (!state.canJoin) return null

        return CallRequest(
            roomName = state.roomName.trim(),
            serverUrl = callManager.sanitizeServerUrl(state.effectiveServerUrl),
            displayName = state.displayName.trim().ifBlank { null },
            token = if (state.useCustomServer) {
                state.jwtToken.trim().ifBlank { null }
            } else {
                null
            },
            hostSetup = hostSetup,
            conferenceAuthRequired = state.conferenceAuthRequired,
        )
    }

    /**
     * Re-checks whether [serverUrl] needs a signed-in moderator and updates the form state.
     *
     * Any pending check is cancelled first, so quickly switching servers or typing a custom URL
     * only applies the result for the current selection. Typing is debounced so the probe does
     * not run on every keystroke.
     *
     * @param serverUrl the server to inspect, as picked or typed by the rider.
     * @param debounceMs how long to wait before probing; `0` probes immediately.
     */
    private fun probeModeratorRequirement(serverUrl: String, debounceMs: Long = 0L) {
        moderatorProbeJob?.cancel()
        val normalized = normalizeServerUrl(serverUrl)
        if (normalized == null || normalized.any(Char::isWhitespace)) {
            lastProbedUrl = null
            _uiState.update { it.copy(conferenceAuthRequired = false) }
            return
        }
        if (!normalized.equals(lastProbedUrl, ignoreCase = true)) {
            // Do not keep showing the previous server's prompt while its replacement is probed.
            lastProbedUrl = normalized
            _uiState.update { it.copy(conferenceAuthRequired = false) }
        }
        moderatorProbeJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val required = runCatching { probeServerAuth(normalized) }.getOrDefault(false)
            _uiState.update { current ->
                val currentUrl = normalizeServerUrl(current.effectiveServerUrl)
                if (currentUrl != null && currentUrl.equals(normalized, ignoreCase = true)) {
                    current.copy(conferenceAuthRequired = required)
                } else {
                    current
                }
            }
        }
    }

    private companion object {
        /** Delay before probing a custom URL while the rider is still typing. */
        private const val CUSTOM_URL_DEBOUNCE_MS = 600L
    }
}
