package dev.communicator.helmchatrisen.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalBrowserTest {

    @Test
    fun selectBrowserPackage_prefersDefaultBrowser() {
        assertEquals(
            "com.android.chrome",
            selectBrowserPackage(
                defaultBrowser = "com.android.chrome",
                viewHandlers = listOf(JITSI_MEET_APP_PACKAGE, "com.android.chrome"),
                ownPackage = "dev.communicator.helmchatrisen",
            ),
        )
    }

    @Test
    fun selectBrowserPackage_ignoresDefaultBrowserOwnedByTheApp() {
        assertEquals(
            "org.mozilla.firefox",
            selectBrowserPackage(
                defaultBrowser = "dev.communicator.helmchatrisen",
                viewHandlers = listOf("dev.communicator.helmchatrisen", "org.mozilla.firefox"),
                ownPackage = "dev.communicator.helmchatrisen",
            ),
        )
    }

    @Test
    fun selectBrowserPackage_skipsJitsiAppAndOwnPackageWithoutDefaultBrowser() {
        assertEquals(
            "org.mozilla.firefox",
            selectBrowserPackage(
                defaultBrowser = null,
                viewHandlers = listOf(
                    JITSI_MEET_APP_PACKAGE,
                    "dev.communicator.helmchatrisen",
                    "org.mozilla.firefox",
                ),
                ownPackage = "dev.communicator.helmchatrisen",
            ),
        )
    }

    @Test
    fun selectBrowserPackage_neverReturnsJitsiApp() {
        assertNull(
            selectBrowserPackage(
                defaultBrowser = JITSI_MEET_APP_PACKAGE,
                viewHandlers = listOf(JITSI_MEET_APP_PACKAGE),
                ownPackage = "dev.communicator.helmchatrisen",
            ),
        )
    }

    @Test
    fun selectBrowserPackage_returnsNullWithoutHandlers() {
        assertNull(
            selectBrowserPackage(
                defaultBrowser = null,
                viewHandlers = emptyList(),
                ownPackage = "dev.communicator.helmchatrisen",
            ),
        )
    }
}
