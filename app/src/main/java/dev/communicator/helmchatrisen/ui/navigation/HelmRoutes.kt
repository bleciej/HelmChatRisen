package dev.communicator.helmchatrisen.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation 3 destinations for HelmChatRisen.
 *
 * Keys are [Serializable] so the back stack survives configuration changes
 * (see `rememberNavBackStack`).
 */

/** Home / join screen: room name, rider name and server configuration. */
@Serializable
data object HomeRoute : NavKey

/** Active (or connecting) audio-only call screen. */
@Serializable
data class CallRoute(
    val roomName: String,
    val serverUrl: String,
    val displayName: String? = null,
    val token: String? = null,
    /**
     * When true the embedded Jitsi UI is shown interactively so the rider can sign in and
     * start a room as its moderator. Reserved for a future in-app token-auth flow; the current
     * host sign-in runs in the system browser.
     */
    val hostSetup: Boolean = false,
    /**
     * Whether the deployment needs a signed-in host to start the room. The call screen then
     * offers the browser host action while the rider waits for the room to start, and the
     * first-join watchdog keeps Jitsi's lobby retry alive instead of rebuilding the view.
     */
    val conferenceAuthRequired: Boolean = false,
) : NavKey
