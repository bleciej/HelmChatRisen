package dev.communicator.helmchatrisen.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.serverCatalogDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "server_catalog",
)

/**
 * Persists the rider's additions to and removals from the curated server picker.
 *
 * The curated [JitsiServers.presets] remain the defaults, so a fresh installation shows exactly
 * those servers and later app updates can change them without overwriting the rider's choices.
 * The small preference payload is JSON so it can evolve without a database migration.
 *
 * @param context any context; only its application context is retained.
 */
class ServerListRepository(context: Context) {

    private val dataStore = context.applicationContext.serverCatalogDataStore

    /** The selectable servers, curated presets first and rider-added servers afterwards. */
    val servers: Flow<List<JitsiServer>> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences -> mergeServerCatalog(preferences = decode(preferences[KEY])) }

    /**
     * Adds [url] to the picker or restores a previously removed preset.
     *
     * @param url the server URL typed by the rider.
     * @return the server now shown in the picker, or `null` when [url] is invalid or already
     *   visible.
     */
    suspend fun addServer(url: String): JitsiServer? {
        val normalized = normalizeServerListEntry(url) ?: return null
        var addedServer: JitsiServer? = null
        dataStore.edit { preferences ->
            val updated = addServerToCatalog(
                preferences = decode(preferences[KEY]),
                url = normalized,
            ) ?: return@edit
            preferences[KEY] = encode(updated)
            addedServer = JitsiServers.byUrl(normalized) ?: JitsiServer(url = normalized)
        }
        return addedServer
    }

    /**
     * Removes [server] from the picker.
     *
     * @param server the entry the rider removed.
     */
    suspend fun removeServer(server: JitsiServer) {
        dataStore.edit { preferences ->
            preferences[KEY] = encode(
                removeServerFromCatalog(
                    preferences = decode(preferences[KEY]),
                    url = server.url,
                ),
            )
        }
    }

    /**
     * Parses the persisted JSON, falling back to the defaults when it is missing or corrupt.
     *
     * @param raw the stored JSON, or `null` when nothing was saved yet.
     * @return the decoded preferences, or [ServerCatalogPreferences] defaults when [raw] cannot be
     *   parsed.
     */
    private fun decode(raw: String?): ServerCatalogPreferences {
        if (raw.isNullOrBlank()) return ServerCatalogPreferences()
        return runCatching { json.decodeFromString(serializer, raw) }
            .getOrDefault(ServerCatalogPreferences())
    }

    /**
     * Serializes [preferences] to the JSON form persisted in the preference.
     *
     * @param preferences the preferences to serialize.
     * @return the JSON representation of [preferences].
     */
    private fun encode(preferences: ServerCatalogPreferences): String =
        json.encodeToString(serializer, preferences)

    private companion object {
        val KEY = stringPreferencesKey("server_catalog_v1")
        val serializer = ServerCatalogPreferences.serializer()
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
