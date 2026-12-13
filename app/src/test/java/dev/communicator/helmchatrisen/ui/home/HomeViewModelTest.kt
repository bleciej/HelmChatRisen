package dev.communicator.helmchatrisen.ui.home

import dev.communicator.helmchatrisen.MainDispatcherRule
import dev.communicator.helmchatrisen.data.RecentRoom
import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var viewModel: HomeViewModel

    /** Servers the fake probe reports as requiring a signed-in moderator. */
    private val moderatorServers = mutableSetOf<String>()

    @Before
    fun setUp() {
        viewModel = HomeViewModel(probeServerAuth = { url -> url in moderatorServers })
    }

    /** Runs the queued server-auth probes. */
    private fun runProbes() {
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun initialState_usesDefaultPreset() {
        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://meet.ffmuc.net", state.effectiveServerUrl)
        assertEquals("meet.ffmuc.net", state.selectedServer.host)
        assertFalse(state.canJoin)
    }

    /** Verifies that the generator fills the form with a valid three-word room name. */
    @Test
    fun onGenerateRoomName_fillsValidRoomName() {
        viewModel.onGenerateRoomName()

        val roomName = viewModel.uiState.value.roomName
        assertTrue(roomName.matches(Regex("[A-Z][a-z]+-[A-Z][a-z]+-[A-Z][a-z]+[0-9]")))
        assertEquals(25, roomName.length)
        assertTrue(viewModel.uiState.value.canJoin)
    }

    @Test
    fun canJoin_requiresRoomName() {
        viewModel.onRoomNameChange("   ")
        assertFalse(viewModel.uiState.value.canJoin)

        viewModel.onRoomNameChange("niedzielna-przejezdzajka")
        assertTrue(viewModel.uiState.value.canJoin)
    }

    @Test
    fun canInvite_requiresRoomName() {
        assertFalse(viewModel.uiState.value.canInvite)

        viewModel.onRoomNameChange("   ")
        assertFalse(viewModel.uiState.value.canInvite)

        viewModel.onRoomNameChange("niedzielna-przejezdzajka")
        assertTrue(viewModel.uiState.value.canInvite)
    }

    @Test
    fun customServer_withWhitespace_isInvalid() {
        viewModel.onRoomNameChange("ride")
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://moj serwer.pl")

        assertFalse(viewModel.uiState.value.isServerUrlValid)
        assertFalse(viewModel.uiState.value.canJoin)
    }

    @Test
    fun createCallRequest_usesDefaultServerAndTrimsValues() {
        viewModel.onRoomNameChange("  ride  ")
        viewModel.onDisplayNameChange("  Burt  ")

        val request = viewModel.createCallRequest()

        assertEquals("ride", request?.roomName)
        assertEquals("https://meet.ffmuc.net", request?.serverUrl)
        assertEquals("Burt", request?.displayName)
    }

    @Test
    fun createCallRequest_sanitizesCustomServer() {
        viewModel.onRoomNameChange("ride")
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("moj-serwer.pl/")

        val request = viewModel.createCallRequest()

        assertEquals("https://moj-serwer.pl", request?.serverUrl)
    }

    @Test
    fun createCallRequest_returnsNullForIncompleteForm() {
        assertNull(viewModel.createCallRequest())
    }

    @Test
    fun applyRecentRoom_fillsFormWithDefaultServer() {
        viewModel.applyRecentRoom(
            RecentRoom(
                roomName = "niedzielna-przejezdzajka",
                serverUrl = "https://meet.ffmuc.net",
                displayName = "Burt",
            ),
        )

        val state = viewModel.uiState.value
        assertEquals("niedzielna-przejezdzajka", state.roomName)
        assertEquals("Burt", state.displayName)
        assertFalse(state.useCustomServer)
        assertEquals("https://meet.ffmuc.net", state.selectedServerUrl)
        assertEquals("", state.customServerUrl)
        assertTrue(state.canJoin)
    }

    @Test
    fun applyRecentRoom_usesCustomServerWhenDifferentFromDefault() {
        viewModel.applyRecentRoom(
            RecentRoom(
                roomName = "ride",
                serverUrl = "https://moj-serwer.pl/",
            ),
        )

        val state = viewModel.uiState.value
        assertTrue(state.useCustomServer)
        assertEquals("https://moj-serwer.pl", state.customServerUrl)
        assertEquals("https://moj-serwer.pl", state.effectiveServerUrl)
    }

    /** Verifies that a recent room on a removed preset reopens in custom-server mode. */
    @Test
    fun applyRecentRoom_fallsBackToCustomServerForRemovedPreset() {
        viewModel.applyRecentRoom(
            RecentRoom(
                roomName = "ride",
                serverUrl = "https://fairmeeting.net",
            ),
        )

        val state = viewModel.uiState.value
        assertTrue(state.useCustomServer)
        assertEquals("https://fairmeeting.net", state.customServerUrl)
        assertEquals("https://fairmeeting.net", state.effectiveServerUrl)
    }

    @Test
    fun applyRecentRoom_clearsJwtToken() {
        viewModel.onUseCustomServerChange(true)
        viewModel.onJwtTokenChange("secret-token")

        viewModel.applyRecentRoom(
            RecentRoom(roomName = "ride", serverUrl = "https://moj-serwer.pl"),
        )

        assertEquals("", viewModel.uiState.value.jwtToken)
    }

    @Test
    fun createCallRequest_includesJwtTokenForCustomServer() {
        viewModel.onRoomNameChange("ride")
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://jitsi.example.com")
        viewModel.onJwtTokenChange("  abc.def.ghi  ")

        val request = viewModel.createCallRequest()

        assertEquals("https://jitsi.example.com", request?.serverUrl)
        assertEquals("abc.def.ghi", request?.token)
    }

    @Test
    fun createCallRequest_ignoresJwtTokenForDefaultServer() {
        viewModel.onRoomNameChange("ride")
        viewModel.onJwtTokenChange("should-not-be-sent")

        assertNull(viewModel.createCallRequest()?.token)
    }

    @Test
    fun createCallRequest_defaultsToParticipantMode() {
        viewModel.onRoomNameChange("ride")

        assertFalse(viewModel.createCallRequest()!!.hostSetup)
        assertFalse(viewModel.createCallRequest()!!.conferenceAuthRequired)
    }

    @Test
    fun createCallRequest_marksHostSetupWhenRequested() {
        viewModel.onRoomNameChange("ride")

        assertTrue(viewModel.createCallRequest(hostSetup = true)!!.hostSetup)
    }

    @Test
    fun createCallRequest_carriesModeratorRequirement() {
        moderatorServers += "https://meet.jit.si"
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://meet.jit.si")
        runProbes()
        viewModel.onRoomNameChange("ride")

        assertTrue(viewModel.createCallRequest()!!.conferenceAuthRequired)

        viewModel.onCustomServerUrlChange("https://meet.ffmuc.net")
        runProbes()

        assertFalse(viewModel.createCallRequest()!!.conferenceAuthRequired)
    }

    @Test
    fun conferenceAuthRequired_followsServerConfig() {
        moderatorServers += "https://meet.jit.si"
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://meet.jit.si")
        runProbes()

        assertTrue(viewModel.uiState.value.conferenceAuthRequired)

        viewModel.onCustomServerUrlChange("https://meet.ffmuc.net")
        runProbes()

        assertFalse(viewModel.uiState.value.conferenceAuthRequired)
    }

    @Test
    fun conferenceAuthRequired_isFalseForAnonymousServer() {
        viewModel.onServerSelected(JitsiServers.byUrl("https://meet.ffmuc.net")!!)
        runProbes()

        assertFalse(viewModel.uiState.value.conferenceAuthRequired)
    }

    @Test
    fun conferenceAuthRequired_ignoresInvalidCustomUrl() {
        moderatorServers += "https://meet.jit.si"
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://meet.jit.si")
        runProbes()

        viewModel.onCustomServerUrlChange("moj serwer")

        assertFalse(viewModel.uiState.value.conferenceAuthRequired)
    }

    @Test
    fun selectingPreset_updatesEffectiveServer() {
        val systemli = JitsiServers.byUrl("https://meet.systemli.org")
        assertTrue(systemli != null)

        viewModel.onServerSelected(systemli!!)

        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://meet.systemli.org", state.effectiveServerUrl)
        assertEquals("meet.systemli.org", state.selectedServer.host)
    }

    /** Verifies that selecting a preset clears custom-server fields and the JWT token. */
    @Test
    fun selectingPreset_clearsCustomServerAndToken() {
        viewModel.onUseCustomServerChange(true)
        viewModel.onCustomServerUrlChange("https://moj-serwer.pl")
        viewModel.onJwtTokenChange("secret-token")

        viewModel.onServerSelected(JitsiServers.byUrl("https://freejitsi01.netcup.net")!!)

        val state = viewModel.uiState.value
        assertEquals("", state.customServerUrl)
        assertEquals("", state.jwtToken)
        assertEquals("https://freejitsi01.netcup.net", state.effectiveServerUrl)
    }

    @Test
    fun applyRecentRoom_selectsMatchingPreset() {
        viewModel.applyRecentRoom(
            RecentRoom(roomName = "ride", serverUrl = "https://meet.systemli.org/"),
        )

        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://meet.systemli.org", state.selectedServerUrl)
        assertEquals("", state.customServerUrl)
    }

    @Test
    fun applyRecentRoom_mapsHttpPresetEntryOntoPreset() {
        viewModel.applyRecentRoom(
            RecentRoom(roomName = "ride", serverUrl = "http://meet.ffmuc.net"),
        )

        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://meet.ffmuc.net", state.selectedServerUrl)
        assertEquals("https://meet.ffmuc.net", state.effectiveServerUrl)
        assertEquals("", state.customServerUrl)
    }

    @Test
    fun createCallRequest_usesSelectedPreset() {
        viewModel.onRoomNameChange("ride")
        viewModel.onServerSelected(JitsiServers.byUrl("https://webex.muc.ccc.de")!!)

        val request = viewModel.createCallRequest()

        assertEquals("https://webex.muc.ccc.de", request?.serverUrl)
        assertNull(request?.token)
    }

    /** Verifies the picker's preset list and the handling of servers removed from it. */
    @Test
    fun presets_containVisibleServers() {
        val hosts = JitsiServers.presets.map { it.host }

        assertEquals(
            listOf(
                "meet.ffmuc.net",
                "freejitsi01.netcup.net",
                "webex.muc.ccc.de",
                "meet.systemli.org",
                "meet.in-berlin.de",
                "meet.opensuse.org",
            ),
            hosts,
        )
        // Removed presets stay usable only through the custom-server form for old recent rooms.
        assertNull(JitsiServers.byUrl("https://fairmeeting.net"))
        // meet.jit.si needs a signed-in host and only starts rooms in a browser, so it is not curated.
        assertNull(JitsiServers.byUrl("https://meet.jit.si"))
        assertEquals("meet.ffmuc.net", JitsiServers.default.host)
    }

    /** Verifies that refreshing the server list keeps a still-available selection. */
    @Test
    fun onServersChanged_keepsSelectionWhenItIsStillAvailable() {
        viewModel.onServerSelected(JitsiServers.byUrl("https://meet.systemli.org")!!)

        viewModel.onServersChanged(JitsiServers.presets)

        assertEquals("https://meet.systemli.org", viewModel.uiState.value.selectedServerUrl)
    }

    /** Verifies that removing the selected server falls back to the first remaining entry. */
    @Test
    fun onServersChanged_fallsBackWhenSelectedServerIsRemoved() {
        val systemli = JitsiServers.byUrl("https://meet.systemli.org")!!
        viewModel.onServerSelected(systemli)

        viewModel.onServersChanged(JitsiServers.presets.filterNot { it == systemli })

        val state = viewModel.uiState.value
        assertEquals("https://meet.ffmuc.net", state.selectedServerUrl)
        assertEquals("meet.ffmuc.net", state.selectedServer.host)
    }

    /** Verifies that adding the first server selects it when the stored list was empty. */
    @Test
    fun onServersChanged_selectsFirstServerAfterEmptyList() {
        viewModel.onServersChanged(emptyList())
        val added = JitsiServer(url = "https://moj-serwer.pl")

        viewModel.onServersChanged(listOf(added))

        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://moj-serwer.pl", state.selectedServerUrl)
        assertEquals(added, state.selectedServer)
    }

    /** Verifies that an empty server list blocks joining until a valid custom URL is entered. */
    @Test
    fun emptyServerList_requiresValidCustomServerForJoinAndInvite() {
        viewModel.onRoomNameChange("ride")
        viewModel.onServersChanged(emptyList())

        assertFalse(viewModel.uiState.value.canJoin)
        assertFalse(viewModel.uiState.value.canInvite)

        viewModel.onUseCustomServerChange(true)
        assertFalse(viewModel.uiState.value.canJoin)

        viewModel.onCustomServerUrlChange("moj-serwer.pl")
        assertTrue(viewModel.uiState.value.canJoin)
        assertTrue(viewModel.uiState.value.canInvite)
    }

    /** Verifies that a recent room on a hidden preset reopens in custom-server mode. */
    @Test
    fun applyRecentRoom_usesCustomModeForHiddenPreset() {
        val hiddenPreset = JitsiServers.byUrl("https://meet.ffmuc.net")!!
        viewModel.onServersChanged(JitsiServers.presets.filterNot { it == hiddenPreset })

        viewModel.applyRecentRoom(
            RecentRoom(roomName = "ride", serverUrl = "https://meet.ffmuc.net"),
        )

        val state = viewModel.uiState.value
        assertTrue(state.useCustomServer)
        assertEquals("https://meet.ffmuc.net", state.customServerUrl)
        assertEquals("https://meet.ffmuc.net", state.effectiveServerUrl)
    }

    /** Verifies that a recent room on a stored custom server reopens in drop-down mode. */
    @Test
    fun applyRecentRoom_selectsStoredCustomServer() {
        viewModel.onServersChanged(
            JitsiServers.presets + JitsiServer(url = "https://moj-serwer.pl"),
        )

        viewModel.applyRecentRoom(
            RecentRoom(roomName = "ride", serverUrl = "https://moj-serwer.pl/"),
        )

        val state = viewModel.uiState.value
        assertFalse(state.useCustomServer)
        assertEquals("https://moj-serwer.pl", state.selectedServerUrl)
        assertEquals("", state.customServerUrl)
        assertEquals("https://moj-serwer.pl", state.effectiveServerUrl)
    }
}
