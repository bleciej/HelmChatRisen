package dev.communicator.helmchatrisen.data

import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import dev.communicator.helmchatrisen.jitsi.normalizeServerUrl
import kotlinx.serialization.Serializable

/**
 * Persisted changes the rider made to the curated server list.
 *
 * The curated [JitsiServers.presets] stay the source of truth for the default entries, so an app
 * update can add or retire public servers without losing the rider's own additions. Only the
 * differences are stored here.
 *
 * @param addedServers normalized URLs of servers the rider added, in insertion order.
 * @param removedServers canonical keys (see [canonicalServerKey]) of curated presets the rider
 *   removed from the picker.
 */
@Serializable
internal data class ServerCatalogPreferences(
    val addedServers: List<String> = emptyList(),
    val removedServers: List<String> = emptyList(),
)

/**
 * Combines the curated [presets] with the rider's [preferences] into the list shown in the picker.
 *
 * Presets keep their curated order and descriptions. Added servers are appended in insertion
 * order, deduplicated against the visible presets and each other, and have no description
 * resource ([JitsiServer.descriptionRes] is `null`).
 *
 * @param presets the default server list shipped with the app.
 * @param preferences the persisted additions and removals.
 * @return the visible servers, presets first and rider-added servers last.
 */
internal fun mergeServerCatalog(
    presets: List<JitsiServer> = JitsiServers.presets,
    preferences: ServerCatalogPreferences,
): List<JitsiServer> {
    val removedKeys = preferences.removedServers.toSet()
    val visiblePresets = presets.filterNot { canonicalServerKey(it.url) in removedKeys }
    val presetKeys = presets.map { canonicalServerKey(it.url) }.toSet()
    val seenKeys = visiblePresets.map { canonicalServerKey(it.url) }.toMutableSet()

    val addedServers = preferences.addedServers.mapNotNull { storedUrl ->
        val normalized = normalizeServerListEntry(storedUrl) ?: return@mapNotNull null
        val key = canonicalServerKey(normalized)
        if (key in seenKeys || key in presetKeys) return@mapNotNull null
        seenKeys += key
        JitsiServer(url = normalized)
    }

    return visiblePresets + addedServers
}

/**
 * Normalizes a URL typed into the "add server" dialog.
 *
 * Unlike [normalizeServerUrl], a URL containing whitespace is rejected because such a host can
 * never be reached by the Jitsi SDK.
 *
 * @param url the server URL typed by the rider.
 * @return the normalized URL, or `null` when [url] is blank, scheme-only or contains whitespace.
 */
internal fun normalizeServerListEntry(url: String): String? {
    val normalized = normalizeServerUrl(url) ?: return null
    return normalized.takeUnless { it.any(Char::isWhitespace) }
}

/**
 * Applies an "add server" request to [preferences].
 *
 * Adding a URL that is already visible is rejected. Adding a preset the rider removed earlier
 * restores that preset instead of creating a duplicate entry.
 *
 * @param preferences the persisted additions and removals.
 * @param presets the default server list shipped with the app.
 * @param url the server URL typed by the rider.
 * @return the updated preferences, or `null` when [url] is invalid or already visible.
 */
internal fun addServerToCatalog(
    preferences: ServerCatalogPreferences,
    presets: List<JitsiServer> = JitsiServers.presets,
    url: String,
): ServerCatalogPreferences? {
    val normalized = normalizeServerListEntry(url) ?: return null
    val key = canonicalServerKey(normalized)
    val isPreset = presets.any { canonicalServerKey(it.url) == key }

    return if (isPreset) {
        if (key !in preferences.removedServers) return null
        preferences.copy(removedServers = preferences.removedServers - key)
    } else {
        val alreadyAdded = preferences.addedServers.any { canonicalServerKey(it) == key }
        if (alreadyAdded) return null
        preferences.copy(addedServers = preferences.addedServers + normalized)
    }
}

/**
 * Applies a "remove server" request to [preferences].
 *
 * Removing a curated preset records it as hidden so the curated list can still be updated by app
 * updates. Removing a rider-added server deletes it outright. Unknown URLs are a no-op.
 *
 * @param preferences the persisted additions and removals.
 * @param presets the default server list shipped with the app.
 * @param url the URL of the server to remove.
 * @return the updated preferences.
 */
internal fun removeServerFromCatalog(
    preferences: ServerCatalogPreferences,
    presets: List<JitsiServer> = JitsiServers.presets,
    url: String,
): ServerCatalogPreferences {
    val key = canonicalServerKey(url)
    val isPreset = presets.any { canonicalServerKey(it.url) == key }
    return if (isPreset) {
        preferences.copy(removedServers = (preferences.removedServers + key).distinct())
    } else {
        preferences.copy(
            addedServers = preferences.addedServers.filterNot { canonicalServerKey(it) == key },
        )
    }
}
