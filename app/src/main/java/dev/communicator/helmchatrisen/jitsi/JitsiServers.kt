package dev.communicator.helmchatrisen.jitsi

import androidx.annotation.StringRes
import dev.communicator.helmchatrisen.R

/**
 * A Jitsi Meet server offered in the server picker on the home screen.
 *
 * @param url base URL passed to the Jitsi SDK.
 * @param descriptionRes short, translated hint about the server's strengths, or `null` for a
 *   server the rider added to the list.
 */
data class JitsiServer(
    val url: String,
    @StringRes val descriptionRes: Int? = null,
) {
    /** Host shown in the picker, e.g. `meet.ffmuc.net`. */
    val host: String
        get() = url
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
}

/**
 * Curated list of free public Jitsi servers. All of them allow anonymous, audio-only
 * participants, which is what HelmChat needs. [default] stays in sync with
 * [JitsiCallManager.DEFAULT_SERVER_URL] and is used when the rider has not picked another one.
 *
 * `meet.jit.si` is intentionally not curated: it demands a signed-in moderator to start a room and
 * its browser sign-in returns to the official Jitsi Meet app, so the room can only be started in a
 * browser. Riders can still type it (or any other server requiring a moderator) as a custom
 * server; the host card then explains the browser flow.
 */
object JitsiServers {

    /** The selectable servers, in the order shown in the picker. */
    val presets: List<JitsiServer> = listOf(
        JitsiServer(
            url = "https://meet.ffmuc.net",
            descriptionRes = R.string.server_ffmuc_description,
        ),
        JitsiServer(
            url = "https://freejitsi01.netcup.net",
            descriptionRes = R.string.server_netcup_description,
        ),
        JitsiServer(
            url = "https://webex.muc.ccc.de",
            descriptionRes = R.string.server_ccc_description,
        ),
        JitsiServer(
            url = "https://meet.systemli.org",
            descriptionRes = R.string.server_systemli_description,
        ),
        JitsiServer(
            url = "https://meet.in-berlin.de",
            descriptionRes = R.string.server_inberlin_description,
        ),
        JitsiServer(
            url = "https://meet.opensuse.org",
            descriptionRes = R.string.server_opensuse_description,
        ),
    )

    /** The preset matching [JitsiCallManager.DEFAULT_SERVER_URL], used when the rider picks none. */
    val default: JitsiServer = presets.first {
        it.url.equals(JitsiCallManager.DEFAULT_SERVER_URL, ignoreCase = true)
    }

    /**
     * Finds the server matching [url] in [servers], ignoring case, a missing scheme and trailing
     * slashes.
     *
     * `http://` URLs never match an `https://` entry: presets are advertised over `https` only.
     * The join path upgrades a known host to its canonical `https` URL instead, see
     * [JitsiCallManager.sanitizeServerUrl].
     *
     * @param url the server URL to match, as typed by the rider or loaded from a recent room.
     * @param servers the list to search, defaulting to the curated [presets].
     * @return the matching server, or `null` when the URL is not in [servers].
     */
    fun byUrl(url: String, servers: List<JitsiServer> = presets): JitsiServer? {
        val candidate = normalizeServerUrl(url) ?: return null
        return servers.firstOrNull { server ->
            server.url.equals(candidate, ignoreCase = true)
        }
    }
}
