package dev.communicator.helmchatrisen.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber



/**
 * Minimal platform surface used by [BackgroundMediaController].
 *
 * Kept separate from Android's [AudioManager] so the observation and transport dispatch logic can
 * be tested on the JVM.
 */
internal interface BackgroundMediaOperations {

    /**
     * Reports whether any app is currently playing music.
     *
     * @return `true` when the platform reports active music playback.
     */
    fun isMusicActive(): Boolean

    /**
     * Reports whether any media-usage playback configuration is present.
     *
     * @return `true` when a background media app has an active or paused playback configuration.
     */
    fun hasMediaPlayback(): Boolean

    /**
     * Registers a callback notified when playback configurations change.
     *
     * @param callback the callback to register.
     */
    fun registerPlaybackCallback(callback: AudioManager.AudioPlaybackCallback)

    /**
     * Unregisters a previously registered playback callback.
     *
     * @param callback the callback to unregister.
     */
    fun unregisterPlaybackCallback(callback: AudioManager.AudioPlaybackCallback)

    /**
     * Dispatches a media key event to the active media session or app.
     *
     * @param keyCode the [KeyEvent] key code to dispatch.
     */
    fun dispatchMediaKey(keyCode: Int)
}

/**
 * Android implementation of [BackgroundMediaOperations] backed by [AudioManager].
 *
 * @param audioManager the system audio manager used for playback observation and media keys.
 */
private class PlatformBackgroundMediaOperations(
    private val audioManager: AudioManager,
) : BackgroundMediaOperations {

    /** Handler used to deliver playback callbacks on the main thread. */
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Reports whether any app is currently playing music.
     *
     * @return `true` when the platform reports active music playback.
     */
    override fun isMusicActive(): Boolean = audioManager.isMusicActive

    /**
     * Reports whether any media-usage playback configuration is present.
     *
     * @return `true` when a background media app has an active or paused playback configuration.
     */
    override fun hasMediaPlayback(): Boolean =
        audioManager.activePlaybackConfigurations.any { config ->
            config.audioAttributes?.usage == AudioAttributes.USAGE_MEDIA
        }

    /**
     * Registers a callback notified when playback configurations change.
     *
     * @param callback the callback to register.
     */
    override fun registerPlaybackCallback(callback: AudioManager.AudioPlaybackCallback) {
        audioManager.registerAudioPlaybackCallback(callback, mainHandler)
    }

    /**
     * Unregisters a previously registered playback callback.
     *
     * @param callback the callback to unregister.
     */
    override fun unregisterPlaybackCallback(callback: AudioManager.AudioPlaybackCallback) {
        audioManager.unregisterAudioPlaybackCallback(callback)
    }

    /**
     * Dispatches a down/up key-event pair for a media transport key.
     *
     * @param keyCode the [KeyEvent] key code to dispatch.
     */
    override fun dispatchMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}

/**
 * Observes background music playback and dispatches transport controls to the active media app.
 *
 * The controller is intentionally lightweight: it only exposes whether some other app is currently
 * playing music and forwards previous/play-pause/next key events through [AudioManager]. It does not
 * require notification-listener access and does not control HelmChat's own voice-call audio.
 *
 * @param operations the platform operations, injected for tests.
 */
internal class BackgroundMediaController(
    private val operations: BackgroundMediaOperations,
) {

    private val _isMediaPlaying = MutableStateFlow(readMusicActive())
    private val _isMediaAvailable = MutableStateFlow(readMediaAvailable())

    /** Whether any app is currently playing background music. */
    val isMediaPlaying: StateFlow<Boolean> = _isMediaPlaying.asStateFlow()

    /** Whether a background media app has an active or paused playback configuration. */
    val isMediaAvailable: StateFlow<Boolean> = _isMediaAvailable.asStateFlow()

    /** Whether the playback callback is currently registered. */
    private var isStarted = false

    /** Optimistic play/pause state used until the platform reports the matching state. */
    private var optimisticPlaying: Boolean? = null

    /** Platform callback that refreshes the playing state after playback changes. */
    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        /**
         * Refreshes the playing state when the platform reports playback configuration changes.
         *
         * @param configs the current playback configurations, or `null` when unavailable.
         */
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            refreshMediaState()
        }
    }

    /**
     * Starts observing background music playback. Safe to call multiple times.
     */
    fun start() {
        if (isStarted) return
        isStarted = true
        try {
            operations.registerPlaybackCallback(playbackCallback)
        } catch (e: RuntimeException) {
            isStarted = false
            Timber.w(e, "Could not register background media playback callback")
            return
        }
        refreshMediaState()
    }

    /**
     * Stops observing background music playback. Safe to call when not started.
     */
    fun stop() {
        if (!isStarted) return
        isStarted = false
        optimisticPlaying = null
        try {
            operations.unregisterPlaybackCallback(playbackCallback)
        } catch (e: RuntimeException) {
            Timber.w(e, "Could not unregister background media playback callback")
        }
    }

    /** Dispatches a "previous track" media key event to the active media session/app. */
    fun previous() {
        dispatchTransportKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    /** Dispatches a play/pause media key event to the active media session/app. */
    fun togglePlayPause() {
        dispatchTransportKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        // Optimistic toggle: some players update isMusicActive with delay after a key event.
        val next = !_isMediaPlaying.value
        optimisticPlaying = next
        _isMediaPlaying.value = next
        _isMediaAvailable.value = true
    }

    /** Dispatches a "next track" media key event to the active media session/app. */
    fun next() {
        dispatchTransportKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    /**
     * Dispatches a transport key to the active media session or app.
     *
     * @param keyCode the [KeyEvent] key code to dispatch.
     */
    private fun dispatchTransportKey(keyCode: Int) {
        dispatchMediaKey(keyCode)
    }

    /**
     * Reads the current music-active and media-availability flags and publishes them.
     */
    internal fun refreshMediaState() {
        val playing = readMusicActive()
        val optimistic = optimisticPlaying
        val resolvedPlaying = when {
            optimistic == null -> playing
            optimistic == playing -> {
                optimisticPlaying = null
                playing
            }
            else -> optimistic
        }
        _isMediaPlaying.value = resolvedPlaying
        _isMediaAvailable.value = resolvedPlaying || playing || readMediaAvailable()
    }

    /**
     * Reads the current music-active flag, returning `false` when the platform query fails.
     *
     * @return `true` when the platform reports active music playback.
     */
    private fun readMusicActive(): Boolean = try {
        operations.isMusicActive()
    } catch (e: RuntimeException) {
        Timber.w(e, "Could not read background media playback state")
        false
    }

    /**
     * Reads whether a media playback configuration is present, returning `false` on failure.
     *
     * @return `true` when a background media app has an active or paused playback configuration.
     */
    private fun readMediaAvailable(): Boolean = try {
        operations.hasMediaPlayback()
    } catch (e: RuntimeException) {
        Timber.w(e, "Could not read background media playback availability")
        false
    }

    /**
     * Dispatches a transport key and logs failures without interrupting the call UI.
     *
     * @param keyCode the [KeyEvent] key code to dispatch.
     */
    private fun dispatchMediaKey(keyCode: Int) {
        try {
            operations.dispatchMediaKey(keyCode)
            Timber.d("Dispatched media key: $keyCode")
        } catch (e: RuntimeException) {
            Timber.w(e, "Could not dispatch media key: $keyCode")
        }
    }

    companion object {

        /**
         * Creates a controller backed by the platform audio manager.
         *
         * @param context any context; only its application context is retained.
         * @return a controller ready to observe and control background media playback.
         */
        fun from(context: Context): BackgroundMediaController {
            val audioManager =
                context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            return BackgroundMediaController(PlatformBackgroundMediaOperations(audioManager))
        }
    }
}
