package dev.communicator.helmchatrisen.data

import dev.communicator.helmchatrisen.jitsi.JitsiServer
import dev.communicator.helmchatrisen.jitsi.JitsiServers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerCatalogTest {

    @Test
    fun merge_defaultPreferencesReturnsCuratedPresets() {
        assertEquals(
            JitsiServers.presets,
            mergeServerCatalog(preferences = ServerCatalogPreferences()),
        )
    }

    /** Verifies that removing a preset hides it from the picker without touching the others. */
    @Test
    fun merge_removedPresetIsHidden() {
        val removedKey = canonicalServerKey("https://meet.ffmuc.net")

        val servers = mergeServerCatalog(
            preferences = ServerCatalogPreferences(removedServers = listOf(removedKey)),
        )

        assertTrue(servers.none { canonicalServerKey(it.url) == removedKey })
        assertEquals(JitsiServers.presets.size - 1, servers.size)
    }

    @Test
    fun merge_appendsAddedServersInInsertionOrder() {
        val servers = mergeServerCatalog(
            preferences = ServerCatalogPreferences(
                addedServers = listOf(
                    "https://moj-serwer.pl",
                    "https://drugi-serwer.pl",
                ),
            ),
        )

        assertEquals(JitsiServers.presets.size + 2, servers.size)
        assertEquals("https://moj-serwer.pl", servers[servers.lastIndex - 1].url)
        assertEquals("https://drugi-serwer.pl", servers.last().url)
    }

    /** Verifies that case, a missing scheme and trailing slashes do not create duplicates. */
    @Test
    fun merge_deduplicatesEquivalentAddedServers() {
        val servers = mergeServerCatalog(
            preferences = ServerCatalogPreferences(
                addedServers = listOf(
                    "https://Moj-Serwer.pl",
                    "moj-serwer.pl/",
                    "https://moj-serwer.pl",
                ),
            ),
        )

        val addedCount = servers.count { canonicalServerKey(it.url) == "moj-serwer.pl" }
        assertEquals(1, addedCount)
    }

    @Test
    fun merge_addedServerThatIsAVisiblePresetIsIgnored() {
        val servers = mergeServerCatalog(
            preferences = ServerCatalogPreferences(
                addedServers = listOf("https://meet.systemli.org"),
            ),
        )

        assertEquals(JitsiServers.presets, servers)
    }

    /** Verifies that corrupt stored URLs are dropped instead of crashing the picker. */
    @Test
    fun merge_invalidStoredUrlsAreIgnored() {
        val servers = mergeServerCatalog(
            preferences = ServerCatalogPreferences(
                addedServers = listOf("", "   ", "https://", "https://moj serwer.pl"),
            ),
        )

        assertEquals(JitsiServers.presets, servers)
    }

    @Test
    fun merge_addedServerHasNoDescriptionResource() {
        val server = mergeServerCatalog(
            preferences = ServerCatalogPreferences(
                addedServers = listOf("https://moj-serwer.pl"),
            ),
        ).last()

        assertNull(server.descriptionRes)
        assertEquals("moj-serwer.pl", server.host)
    }

    @Test
    fun addServer_invalidUrlReturnsNull() {
        assertNull(
            addServerToCatalog(
                preferences = ServerCatalogPreferences(),
                url = "https://",
            ),
        )
    }

    @Test
    fun addServer_urlWithWhitespaceReturnsNull() {
        assertNull(
            addServerToCatalog(
                preferences = ServerCatalogPreferences(),
                url = "https://moj serwer.pl",
            ),
        )
    }

    @Test
    fun addServer_visiblePresetReturnsNull() {
        assertNull(
            addServerToCatalog(
                preferences = ServerCatalogPreferences(),
                url = "meet.ffmuc.net",
            ),
        )
    }

    /** Verifies that adding a previously removed preset restores it instead of duplicating it. */
    @Test
    fun addServer_restoresRemovedPreset() {
        val removedKey = canonicalServerKey("https://meet.ffmuc.net")
        val preferences = ServerCatalogPreferences(removedServers = listOf(removedKey))

        val updated = addServerToCatalog(
            preferences = preferences,
            url = "https://meet.ffmuc.net/",
        )

        assertNotNull(updated)
        assertTrue(updated!!.removedServers.isEmpty())
        assertTrue(updated.addedServers.isEmpty())
    }

    @Test
    fun addServer_normalizesCustomUrl() {
        val updated = addServerToCatalog(
            preferences = ServerCatalogPreferences(),
            url = "  moj-serwer.pl/  ",
        )

        assertEquals(listOf("https://moj-serwer.pl"), updated?.addedServers)
    }

    @Test
    fun addServer_duplicateCustomUrlReturnsNull() {
        val preferences = ServerCatalogPreferences(
            addedServers = listOf("https://moj-serwer.pl"),
        )

        assertNull(
            addServerToCatalog(
                preferences = preferences,
                url = "moj-serwer.pl/",
            ),
        )
    }

    @Test
    fun removeServer_presetIsStoredAsCanonicalKey() {
        val updated = removeServerFromCatalog(
            preferences = ServerCatalogPreferences(),
            url = "HTTPS://MEET.FFMUC.NET/",
        )

        assertEquals(listOf("meet.ffmuc.net"), updated.removedServers)
    }

    @Test
    fun removeServer_customEntryIsDeleted() {
        val preferences = ServerCatalogPreferences(
            addedServers = listOf("https://moj-serwer.pl", "https://drugi-serwer.pl"),
        )

        val updated = removeServerFromCatalog(
            preferences = preferences,
            url = "https://moj-serwer.pl/",
        )

        assertEquals(listOf("https://drugi-serwer.pl"), updated.addedServers)
    }

    @Test
    fun removeServer_unknownUrlIsNoOp() {
        val preferences = ServerCatalogPreferences()

        val updated = removeServerFromCatalog(
            preferences = preferences,
            url = "https://nieznany-serwer.pl",
        )

        assertEquals(preferences, updated)
        assertEquals(JitsiServers.presets, mergeServerCatalog(preferences = updated))
    }

    /** Verifies the host helper also works for rider-added servers. */
    @Test
    fun addedServer_hostStripsSchemeAndTrailingSlash() {
        val server = JitsiServer(url = "http://moj-serwer.pl/")

        assertEquals("moj-serwer.pl", server.host)
    }
}
