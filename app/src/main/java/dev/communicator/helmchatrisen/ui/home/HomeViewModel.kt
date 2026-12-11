package dev.communicator.helmchatrisen.ui.home

import androidx.lifecycle.ViewModel
import dev.communicator.helmchatrisen.data.RecentRoom
import dev.communicator.helmchatrisen.jitsi.JitsiCallManager
import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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

    /**
     * meet.jit.si requires the moderator to authenticate with Google/GitHub/Facebook before
     * a room can be started. The embedded, hidden Jitsi UI cannot show that prompt, so the
     * home screen offers a browser-based workaround instead.
     */
    val isMeetJitSiServer: Boolean
        get() = effectiveServerUrl.contains("meet.jit.si", ignoreCase = true)
}

/**
 * Validated parameters for starting an audio-only call.
 */
data class CallRequest(
    val roomName: String,
    val serverUrl: String,
    val displayName: String?,
    val token: String? = null,
    /** Start with the embedded Jitsi UI visible so the rider can sign in as moderator. */
    val hostSetup: Boolean = false,
)

/**
 * Holds the join form state. The actual call lifecycle is owned by the call layer
 * (JitsiCallManager / AudioCallService) and will be wired in a later step.
 */
class HomeViewModel : ViewModel() {

    private val callManager = JitsiCallManager.getInstance()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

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
    }

    fun onCustomServerUrlChange(value: String) {
        _uiState.update { it.copy(customServerUrl = value) }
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
    }

    /**
     * Builds a validated [CallRequest] or returns `null` when the form is incomplete.
     *
     * @param hostSetup when true the call screen opens with Jitsi's own UI on top so the
     *   rider can complete the meet.jit.si moderator sign-in flow in-app.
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
        )
    }
}
