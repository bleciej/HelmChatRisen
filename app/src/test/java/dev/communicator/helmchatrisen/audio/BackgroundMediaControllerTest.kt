package dev.communicator.helmchatrisen.audio

import android.media.AudioManager
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies background media observation and transport-key dispatch without an Android device.
 */
class BackgroundMediaControllerTest {

    /**
     * Fake platform operations that record callback registration and dispatched media keys.
     *
     * @param musicActive the value returned by [isMusicActive].
     * @param mediaPlaybackPresent the value returned by [hasMediaPlayback].
     * @param throwOnRegister whether [registerPlaybackCallback] should fail.
     * @param throwOnRead whether [isMusicActive] should fail.
     * @param throwOnDispatch whether [dispatchMediaKey] should fail.
     */
    private class FakeOperations(
        var musicActive: Boolean = false,
        var mediaPlaybackPresent: Boolean = false,
        private val throwOnRegister: Boolean = false,
        var throwOnRead: Boolean = false,
        private val throwOnDispatch: Boolean = false,
    ) : BackgroundMediaOperations {

        /** Number of registered playback callbacks. */
        var registerCount: Int = 0

        /** Number of unregistered playback callbacks. */
        var unregisterCount: Int = 0

        /** The last callback passed to [registerPlaybackCallback]. */
        var callback: AudioManager.AudioPlaybackCallback? = null

        /** Media key codes dispatched in order. */
        val dispatchedKeys = mutableListOf<Int>()

        /**
         * Reports whether any app is currently playing music.
         *
         * @return the configured music-active flag.
         * @throws IllegalStateException when configured to fail.
         */
        override fun isMusicActive(): Boolean {
            check(!throwOnRead) { "read failed" }
            return musicActive
        }

        /**
         * Reports whether any media-usage playback configuration is present.
         *
         * @return the configured media-playback presence flag.
         */
        override fun hasMediaPlayback(): Boolean = mediaPlaybackPresent

        /**
         * Records the registered callback.
         *
         * @param callback the callback to register.
         * @throws IllegalStateException when configured to fail.
         */
        override fun registerPlaybackCallback(callback: AudioManager.AudioPlaybackCallback) {
            check(!throwOnRegister) { "register failed" }
            registerCount++
            this.callback = callback
        }

        /**
         * Records the unregistered callback.
         *
         * @param callback the callback to unregister.
         */
        override fun unregisterPlaybackCallback(callback: AudioManager.AudioPlaybackCallback) {
            unregisterCount++
        }

        /**
         * Records a dispatched media key code.
         *
         * @param keyCode the [KeyEvent] key code to dispatch.
         * @throws IllegalStateException when configured to fail.
         */
        override fun dispatchMediaKey(keyCode: Int) {
            check(!throwOnDispatch) { "dispatch failed" }
            dispatchedKeys += keyCode
        }
    }

    @Test
    fun initialState_reflectsCurrentMusicPlayback() {
        val controller = BackgroundMediaController(
            FakeOperations(musicActive = true, mediaPlaybackPresent = true),
        )

        assertTrue(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun start_registersCallbackAndRefreshesState() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.start()

        assertEquals(1, operations.registerCount)
        assertTrue(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun start_whenAlreadyStarted_doesNotRegisterAgain() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.start()
        controller.start()

        assertEquals(1, operations.registerCount)
    }

    @Test
    fun start_whenRegistrationFails_leavesControllerStopped() {
        val operations = FakeOperations(musicActive = true, throwOnRegister = true)
        val controller = BackgroundMediaController(operations)

        controller.start()
        controller.stop()

        assertEquals(0, operations.unregisterCount)
    }

    @Test
    fun stop_unregistersRegisteredCallback() {
        val operations = FakeOperations()
        val controller = BackgroundMediaController(operations)
        controller.start()

        controller.stop()

        assertEquals(1, operations.unregisterCount)
    }

    @Test
    fun stop_whenNotStarted_doesNothing() {
        val operations = FakeOperations()
        val controller = BackgroundMediaController(operations)

        controller.stop()

        assertEquals(0, operations.unregisterCount)
    }

    @Test
    fun refreshMediaState_whenPausedButSessionPresent_keepsControlsAvailable() {
        val operations = FakeOperations(musicActive = false, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.refreshMediaState()

        assertFalse(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun refreshMediaState_whenNoPlayback_hidesControls() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        operations.musicActive = false
        operations.mediaPlaybackPresent = false
        controller.refreshMediaState()

        assertFalse(controller.isMediaPlaying.value)
        assertFalse(controller.isMediaAvailable.value)
    }

    @Test
    fun refreshMediaState_whenActiveReadFails_fallsBackToNotPlaying() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        operations.throwOnRead = true
        controller.refreshMediaState()

        assertFalse(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun togglePlayPause_optimisticallyFlipsPlayingState() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.togglePlayPause()

        assertFalse(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun refreshMediaState_whenPlatformStateIsStale_keepsOptimisticPause() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.togglePlayPause()
        // Platform still reports active (stale), but optimistic pause should win.
        controller.refreshMediaState()

        assertFalse(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun refreshMediaState_whenPlatformConfirmsOptimisticState_clearsOptimisticOverride() {
        val operations = FakeOperations(musicActive = true, mediaPlaybackPresent = true)
        val controller = BackgroundMediaController(operations)

        controller.togglePlayPause()
        operations.musicActive = false
        controller.refreshMediaState()

        assertFalse(controller.isMediaPlaying.value)
        assertTrue(controller.isMediaAvailable.value)
    }

    @Test
    fun transportControls_dispatchExpectedMediaKeys() {
        val operations = FakeOperations()
        val controller = BackgroundMediaController(operations)

        controller.previous()
        controller.togglePlayPause()
        controller.next()

        assertEquals(
            listOf(
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_NEXT,
            ),
            operations.dispatchedKeys,
        )
    }

    @Test
    fun dispatchMediaKey_whenPlatformFails_doesNotThrow() {
        val operations = FakeOperations(throwOnDispatch = true)
        val controller = BackgroundMediaController(operations)

        controller.togglePlayPause()

        assertTrue(operations.dispatchedKeys.isEmpty())
    }
}
