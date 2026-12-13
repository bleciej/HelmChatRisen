package dev.communicator.helmchatrisen.jitsi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAuthProbeTest {

    /** Mirrors the public meet.jit.si configuration: guests may join only started rooms. */
    private val meetJitSiConfig = """
        var subdomain = "";
        var config = {
            hosts: {
                domain: 'meet.jit.si',
                anonymousdomain: 'guest.meet.jit.si',
                muc: 'conference.'+subdomainDot+'meet.jit.si',
            },

            tokenAuthUrl: 'https://meet.jit.si/v1/_cdn/auth-static/meet-jit-si/v1/signin.html?state={state}#room={room}',
            tokenAuthInline: true,
        };
    """.trimIndent()

    /** Mirrors a deployment that ships the template but keeps authentication disabled. */
    private val anonymousConfig = """
        var config = {
            hosts: {
                domain: 'meet.example.org',
                // anonymousdomain: 'guest.example.org',
                // authdomain: 'meet.example.org',
                muc: 'conference.meet.example.org',
            },
            // tokenAuthUrl: 'https://auth.example.org/?room={room}',
        };
    """.trimIndent()

    @Test
    fun requiresModeratorSignIn_detectsActiveTokenAuth() {
        assertTrue(ServerAuthProbe.requiresModeratorSignIn(meetJitSiConfig))
    }

    @Test
    fun requiresModeratorSignIn_detectsActiveSecureDomain() {
        val config = """
            var config = {
                hosts: {
                    domain: 'meet.example.org',
                    authdomain: 'meet.example.org',
                },
            };
        """.trimIndent()

        assertTrue(ServerAuthProbe.requiresModeratorSignIn(config))
    }

    @Test
    fun requiresModeratorSignIn_ignoresCommentedSettings() {
        assertFalse(ServerAuthProbe.requiresModeratorSignIn(anonymousConfig))
    }

    @Test
    fun requiresModeratorSignIn_ignoresSettingsInsideBlockComments() {
        val config = """
            var config = {
                hosts: {
                    domain: 'meet.example.org',
                },
                /* tokenAuthUrl: 'https://auth.example.org/', anonymousdomain: 'guest.example.org' */
            };
        """.trimIndent()

        assertFalse(ServerAuthProbe.requiresModeratorSignIn(config))
    }

    @Test
    fun requiresModeratorSignIn_ignoresNonJitsiContent() {
        assertFalse(ServerAuthProbe.requiresModeratorSignIn("<html>anonymousdomain:</html>"))
    }

    @Test
    fun configUrlFor_addsSchemeAndAppendsPath() {
        assertEquals(
            "https://meet.jit.si/config.js",
            ServerAuthProbe.configUrlFor("meet.jit.si")?.toString(),
        )
        assertEquals(
            "https://meet.jit.si/config.js",
            ServerAuthProbe.configUrlFor("https://meet.jit.si/")?.toString(),
        )
    }

    @Test
    fun configUrlFor_rejectsInvalidInput() {
        assertNull(ServerAuthProbe.configUrlFor(""))
        assertNull(ServerAuthProbe.configUrlFor("moj serwer.pl"))
    }
}
