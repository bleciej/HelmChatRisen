package dev.communicator.helmchatrisen.jitsi

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Detects whether a Jitsi deployment requires a signed-in moderator before a new room can be
 * started.
 *
 * The pinned Jitsi Android SDK does not surface that requirement before a join:
 * authentication and lobby failures are marked recoverable, and the mobile external API only
 * forwards non-recoverable `CONFERENCE_FAILED` events to the native client. The deployment's
 * public `config.js` carries the same information, so the home screen reads it instead of relying
 * on the SDK. A deployment that actively configures a secure domain or token authentication URL
 * only lets guests join a room that a moderator has already started.
 *
 * The check is deliberately not domain-based: any server that adopts moderator authentication
 * later is detected the same way, and plain anonymous deployments never show the host prompt.
 */
object ServerAuthProbe {

    /** Connect and read timeout for the `config.js` download. */
    private const val TIMEOUT_MS = 5_000

    /** Maximum number of bytes read from `config.js` to avoid unbounded memory use. */
    private const val MAX_CONFIG_BYTES = 256 * 1024

    /** Maximum number of cached probe results kept in memory. */
    private const val MAX_CACHE_ENTRIES = 64

    /** JavaScript marker that identifies a real Jitsi configuration file. */
    private val CONFIG_MARKER = Regex("""(?:var|let|const)\s+config\s*=""")

    /** Matches an active (not commented out) secure-domain or token-auth setting. */
    private val AUTH_KEY = Regex("""\b(?:tokenAuthUrl|authdomain|anonymousdomain|authurl|verifyfqdn)\s*:""")

    /** Removes block comments, so documented-but-disabled settings are ignored. */
    private val BLOCK_COMMENT = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)

    /** Parsed results, keyed by normalized server URL, to avoid probing on every screen visit. */
    private val cache = ConcurrentHashMap<String, Boolean>()

    /** Dispatcher used for blocking network reads; overridable in tests. */
    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO

    /**
     * Checks whether [serverUrl] requires a moderator to sign in before starting a room.
     *
     * Network and parsing failures are reported as "not required" and are not cached, so a later
     * visit retries the probe. Successful results are cached per server URL in a bounded in-memory
     * cache.
     *
     * @param serverUrl base URL of the Jitsi deployment; a missing scheme is treated as `https`.
     * @return `true` when the deployment configures moderator authentication.
     */
    suspend fun probe(serverUrl: String): Boolean =
        withContext(ioDispatcher) {
            val configUrl = configUrlFor(serverUrl) ?: return@withContext false
            val cacheKey = configUrl.toString()
            cache[cacheKey]?.let { return@withContext it }

            val configJs = fetch(configUrl) ?: return@withContext false
            val required = requiresModeratorSignIn(configJs)
            if (cache.size >= MAX_CACHE_ENTRIES) {
                cache.clear()
            }
            cache[cacheKey] = required
            required
        }

    /**
     * Parses the contents of a Jitsi `config.js` file.
     *
     * Commented-out example settings (the Jitsi template ships them in every deployment) are
     * ignored, so only a deployment that really enabled secure domain or token authentication
     * reports `true`.
     *
     * @param configJs the JavaScript configuration text.
     * @return `true` when an active moderator-authentication setting is present.
     */
    internal fun requiresModeratorSignIn(configJs: String): Boolean {
        if (!CONFIG_MARKER.containsMatchIn(configJs)) return false
        return BLOCK_COMMENT.replace(configJs, "")
            .lineSequence()
            .any { line -> AUTH_KEY.containsMatchIn(line.substringBefore("//")) }
    }

    /**
     * Builds the `config.js` address for [serverUrl].
     *
     * @param serverUrl base URL of the deployment, with or without a scheme.
     * @return the configuration URL, or `null` when the input cannot form an HTTP(S) URL.
     */
    internal fun configUrlFor(serverUrl: String): URL? {
        val normalized = normalizeServerUrl(serverUrl) ?: return null
        if (normalized.any(Char::isWhitespace)) return null
        return runCatching { URL("$normalized/config.js") }
            .getOrNull()
            ?.takeIf { it.protocol == "https" || it.protocol == "http" }
    }

    /**
     * Downloads [url], returning `null` on any network or protocol failure.
     *
     * @param url the configuration file to read.
     * @return the response body, or `null` when it cannot be read.
     */
    private fun fetch(url: URL): String? {
        val connection = runCatching { url.openConnection() as? HttpURLConnection }
            .getOrNull()
            ?: return null
        return try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/javascript, text/javascript, */*")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                val buffer = CharArray(8_192)
                val output = StringBuilder()
                var totalChars = 0
                while (totalChars < MAX_CONFIG_BYTES) {
                    val toRead = minOf(buffer.size, MAX_CONFIG_BYTES - totalChars)
                    val read = reader.read(buffer, 0, toRead)
                    if (read == -1) break
                    output.appendRange(buffer, 0, read)
                    totalChars += read
                }
                output.toString()
            }
        } catch (e: IOException) {
            Timber.w(e, "Cannot read Jitsi config from $url")
            null
        } finally {
            connection.disconnect()
        }
    }
}
