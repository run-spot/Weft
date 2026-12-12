package run.thespot.weft.audio.system

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.Volatile
import run.thespot.weft.core.audio.WeftAudioBus
import run.thespot.weft.core.audio.WeftAudioCue
import run.thespot.weft.core.audio.WeftAudioEngine
import run.thespot.weft.core.audio.WeftAudioSource

private object AndroidAudioRuntime {
    @Volatile
    var applicationContext: Context? = null
}

/**
 * Supplies the application context used by [SystemAudio] on Android.
 *
 * Call this once from `Application.onCreate` before building the Weft runtime. Without it, the
 * engine is unavailable and every cue fails with this initialization instruction.
 */
public fun initializeWeftAudio(context: Context): Unit {
    AndroidAudioRuntime.applicationContext = context.applicationContext ?: context
}

internal actual val weftAudioPlatformName: String = "Android"

internal actual fun createAudioBackend(config: SystemAudioConfig): AudioBackend? {
    val context = AndroidAudioRuntime.applicationContext ?: return null
    return AndroidAudioBackend(context, config)
}

/** Android's framework player host; short cues use SoundPool and longer music uses MediaPlayer. */
private class AndroidAudioBackend(
    private val context: Context,
    private val config: SystemAudioConfig,
) : AudioBackend {
    private val lock = Any()
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    // Short UI, SFX, and voice cues share SoundPool's bounded, low-latency sample streams.
    private var soundPool: SoundPool? = null
    private val loadedSoundIds = ConcurrentHashMap<String, Int>()
    private val inFlightLoads = mutableMapOf<String, SoundLoad>()
    private val loadingBySoundId = mutableMapOf<Int, SoundLoad>()
    private val earlyLoadResults = mutableMapOf<Int, Int>()
    private val poolVoices = mutableSetOf<PoolVoice>()

    // Music uses MediaPlayer because a soundtrack can be longer than SoundPool's sample window.
    private val musicVoices = mutableSetOf<MusicVoice>()
    private val focusedMusicVoices = mutableSetOf<MusicVoice>()
    @Volatile
    private var host: AudioBackendHost? = null
    @Volatile
    private var disposed: Boolean = false
    private var focusHeld: Boolean = false
    private var focusRequest: AudioFocusRequest? = null
    private var registeredApplication: Application? = null
    private var lifecycleCallbacks: Application.ActivityLifecycleCallbacks? = null
    private var startedActivities: Int = 0

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            host?.onInterrupted(WeftAudioEngine.SUSPEND_REASON_FOCUS_LOST)
        }
    }

    override fun attach(host: AudioBackendHost) {
        this.host = host
        if (!config.autoSuspendOnBackground) return
        val application = context.applicationContext as? Application ?: return
        val callbacks = createLifecycleCallbacks()
        synchronized(lock) {
            if (disposed || lifecycleCallbacks != null) return
            registeredApplication = application
            lifecycleCallbacks = callbacks
            application.registerActivityLifecycleCallbacks(callbacks)
        }
    }

    override fun open(
        cue: WeftAudioCue,
        gain: Float,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit,
    ): AudioVoice {
        val asset = cue.source as? WeftAudioSource.Asset
        if (asset == null) {
            onFailed("The system audio leaf plays packaged assets only.")
            return SilentVoice
        }
        val path = asset.path.removePrefix("/")
        return if (cue.bus == WeftAudioBus.Music) {
            openMusicVoice(path, cue, gain, onStarted, onFailed)
        } else {
            openPoolVoice(path, cue, gain, onStarted, onFailed)
        }
    }

    override fun dispose() {
        val voices: List<AudioVoice>
        val pool: SoundPool?
        val application: Application?
        val callbacks: Application.ActivityLifecycleCallbacks?
        synchronized(lock) {
            if (disposed) return
            disposed = true
            voices = poolVoices.toList() + musicVoices.toList()
            poolVoices.clear()
            musicVoices.clear()
            focusedMusicVoices.clear()
            inFlightLoads.clear()
            loadingBySoundId.clear()
            earlyLoadResults.clear()
            loadedSoundIds.clear()
            pool = soundPool
            soundPool = null
            application = registeredApplication
            callbacks = lifecycleCallbacks
            registeredApplication = null
            lifecycleCallbacks = null
            abandonFocusLocked()
        }
        voices.forEach(AudioVoice::stop)
        pool?.setOnLoadCompleteListener(null)
        pool?.release()
        if (application != null && callbacks != null) {
            application.unregisterActivityLifecycleCallbacks(callbacks)
        }
        host = null
    }

    private fun openPoolVoice(
        path: String,
        cue: WeftAudioCue,
        gain: Float,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit,
    ): AudioVoice {
        val requestToLoad: SoundLoad?
        val loadedSoundId: Int?
        val pool: SoundPool
        val voice = PoolVoice(cue, gain, onStarted, onFailed)
        synchronized(lock) {
            if (disposed) {
                onFailed("The Android audio backend was disposed.")
                return SilentVoice
            }
            pool = soundPoolLocked()
            poolVoices += voice
            loadedSoundId = loadedSoundIds[path]
            if (loadedSoundId == null) {
                val currentLoad = inFlightLoads[path]
                if (currentLoad == null) {
                    requestToLoad = SoundLoad(path, pool).also { request ->
                        request.voices += voice
                        inFlightLoads[path] = request
                    }
                } else {
                    requestToLoad = null
                    currentLoad.voices += voice
                }
            } else {
                requestToLoad = null
            }
        }
        if (loadedSoundId != null) {
            voice.onLoaded(loadedSoundId)
        } else if (requestToLoad != null) {
            loadSound(requestToLoad)
        }
        return voice
    }

    private fun soundPoolLocked(): SoundPool = soundPool ?: SoundPool.Builder()
        .setAudioAttributes(audioAttributes)
        .setMaxStreams(config.resolvedMaxVoices())
        .build()
        .also { pool ->
            soundPool = pool
            pool.setOnLoadCompleteListener { _, sampleId, status -> onSoundLoadComplete(sampleId, status) }
        }

    private fun loadSound(request: SoundLoad) {
        val sampleId = try {
            context.assets.openFd(request.path).use { assetFileDescriptor ->
                request.pool.load(assetFileDescriptor, 1)
            }
        } catch (_: Exception) {
            0
        }
        if (sampleId == 0) {
            failLoad(request)
            return
        }
        val earlyResult = synchronized(lock) {
            if (disposed) return@synchronized null
            loadingBySoundId[sampleId] = request
            earlyLoadResults.remove(sampleId)
        }
        if (disposed) return
        if (earlyResult != null) onSoundLoadComplete(sampleId, earlyResult)
    }

    private fun onSoundLoadComplete(sampleId: Int, status: Int) {
        val request = synchronized(lock) {
            val loaded = loadingBySoundId.remove(sampleId)
            if (loaded == null) {
                if (!disposed) earlyLoadResults[sampleId] = status
                return
            }
            if (inFlightLoads[loaded.path] === loaded) inFlightLoads.remove(loaded.path)
            if (status == 0 && !disposed) loadedSoundIds[loaded.path] = sampleId
            loaded
        }
        if (status == 0 && !disposed) {
            request.voices.toList().forEach { voice -> voice.onLoaded(sampleId) }
        } else {
            request.voices.toList().forEach { voice ->
                voice.fail("The packaged audio asset could not be loaded.")
            }
        }
    }

    private fun failLoad(request: SoundLoad) {
        val voices = synchronized(lock) {
            if (inFlightLoads[request.path] === request) inFlightLoads.remove(request.path)
            request.voices.toList()
        }
        voices.forEach { voice -> voice.fail("The packaged audio asset could not be opened.") }
    }

    private fun openMusicVoice(
        path: String,
        cue: WeftAudioCue,
        gain: Float,
        onStarted: () -> Unit,
        onFailed: (String) -> Unit,
    ): AudioVoice {
        val player = MediaPlayer()
        val voice = MusicVoice(player, cue, gain, onStarted, onFailed)
        synchronized(lock) {
            if (disposed) {
                player.release()
                onFailed("The Android audio backend was disposed.")
                return SilentVoice
            }
            musicVoices += voice
        }
        try {
            player.setAudioAttributes(audioAttributes)
            context.assets.openFd(path).use { assetFileDescriptor: AssetFileDescriptor ->
                player.setDataSource(assetFileDescriptor)
            }
            player.isLooping = cue.loop
            player.setVolume(gain, gain)
            player.setOnPreparedListener { voice.onPrepared() }
            player.setOnCompletionListener { voice.stop() }
            player.setOnErrorListener { _, _, _ ->
                voice.fail("Android could not decode the packaged music asset.")
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            voice.fail("The packaged music asset could not be opened.")
        }
        return voice
    }

    private fun beginMusicVoice(voice: MusicVoice): Boolean = synchronized(lock) {
        if (disposed) return@synchronized false
        if (focusedMusicVoices.isEmpty() && !requestFocusLocked()) return@synchronized false
        focusedMusicVoices += voice
        true
    }

    private fun endMusicVoice(voice: MusicVoice) {
        synchronized(lock) {
            musicVoices.remove(voice)
            focusedMusicVoices.remove(voice)
            if (focusedMusicVoices.isEmpty()) abandonFocusLocked()
        }
    }

    private fun requestFocusLocked(): Boolean {
        if (!config.requestAudioFocus) return true
        val manager = audioManager ?: return false
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = request
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        focusHeld = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return focusHeld
    }

    private fun abandonFocusLocked() {
        if (!focusHeld) {
            focusRequest = null
            return
        }
        val manager = audioManager
        val request = focusRequest
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            manager.abandonAudioFocusRequest(request)
        } else if (manager != null) {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusListener)
        }
        focusRequest = null
        focusHeld = false
    }

    private fun removePoolVoice(voice: PoolVoice) {
        synchronized(lock) { poolVoices.remove(voice) }
    }

    private fun createLifecycleCallbacks(): Application.ActivityLifecycleCallbacks =
        object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                val currentHost = synchronized(lock) {
                    startedActivities += 1
                    host
                }
                currentHost?.onReturnedToForeground()
            }

            override fun onActivityStopped(activity: Activity) {
                val currentHost = synchronized(lock) {
                    startedActivities = (startedActivities - 1).coerceAtLeast(0)
                    if (startedActivities == 0) host else null
                }
                currentHost?.onWentToBackground()
            }

            override fun onActivityCreated(activity: Activity, state: android.os.Bundle?) = Unit

            override fun onActivityResumed(activity: Activity) = Unit

            override fun onActivityPaused(activity: Activity) = Unit

            override fun onActivitySaveInstanceState(activity: Activity, outState: android.os.Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) = Unit
        }

    private class SoundLoad(
        val path: String,
        val pool: SoundPool,
        val voices: MutableList<PoolVoice> = mutableListOf(),
    )

    /** A short cue voice whose stream can be changed until stop wins the race. */
    private inner class PoolVoice(
        private val cue: WeftAudioCue,
        gain: Float,
        private val onStarted: () -> Unit,
        private val onFailed: (String) -> Unit,
    ) : AudioVoice {
        private var ended: Boolean = false
        private var streamId: Int = 0
        private var gain: Float = gain
        private var rate: Float = cue.rate

        fun onLoaded(soundId: Int) {
            val started = synchronized(this) {
                if (ended) return
                val pool = synchronized(lock) { soundPool }
                if (pool == null || disposed) {
                    return@synchronized false
                }
                val stream = pool.play(
                    soundId,
                    gain,
                    gain,
                    1,
                    if (cue.loop) -1 else 0,
                    rate,
                )
                if (stream == 0) {
                    return@synchronized false
                }
                streamId = stream
                pool.setVolume(stream, gain, gain)
                pool.setRate(stream, rate)
                true
            }
            if (started) {
                onStarted()
            } else {
                val error = if (disposed) {
                    "The Android audio backend was disposed."
                } else {
                    "Android could not start the packaged audio asset."
                }
                fail(error)
            }
        }

        fun fail(reason: String) {
            val notifyFailure = synchronized(this) {
                if (ended) return
                ended = true
                streamId = 0
                true
            }
            if (notifyFailure) {
                removePoolVoice(this)
                onFailed(reason)
            }
        }

        override fun setGain(gain: Float) {
            synchronized(this) {
                if (ended) return
                this.gain = gain
                if (streamId != 0) synchronized(lock) { soundPool }?.setVolume(streamId, gain, gain)
            }
        }

        override fun setRate(rate: Float) {
            synchronized(this) {
                if (ended) return
                this.rate = rate
                if (streamId != 0) synchronized(lock) { soundPool }?.setRate(streamId, rate)
            }
        }

        override fun stop() {
            val stream = synchronized(this) {
                if (ended) return
                ended = true
                streamId.also { streamId = 0 }
            }
            if (stream != 0) {
                synchronized(lock) { soundPool }?.let { pool ->
                    pool.pause(stream)
                    pool.stop(stream)
                }
            }
            removePoolVoice(this)
        }
    }

    /** A soundtrack player voice that acquires focus only when preparation completes. */
    private inner class MusicVoice(
        private val player: MediaPlayer,
        private val cue: WeftAudioCue,
        gain: Float,
        private val onStarted: () -> Unit,
        private val onFailed: (String) -> Unit,
    ) : AudioVoice {
        private var ended: Boolean = false
        private var prepared: Boolean = false
        private var started: Boolean = false
        private var gain: Float = gain
        private var rate: Float = cue.rate

        fun onPrepared() {
            synchronized(this) {
                if (ended) return
                prepared = true
            }
            if (!beginMusicVoice(this)) {
                fail("Android audio focus was not granted for the music voice.")
                return
            }
            val didStart = synchronized(this) {
                if (ended || disposed) return@synchronized false
                try {
                    player.setVolume(gain, gain)
                    player.playbackParams = player.playbackParams.setSpeed(rate)
                    player.start()
                    started = true
                    true
                } catch (_: Exception) {
                    false
                }
            }
            if (didStart) {
                onStarted()
            } else {
                fail("Android could not start the packaged music asset.")
            }
        }

        fun fail(reason: String) {
            val notifyFailure = synchronized(this) {
                if (ended) return
                ended = true
                true
            }
            if (notifyFailure) {
                ignorePlayerException { player.release() }
                endMusicVoice(this)
                onFailed(reason)
            }
        }

        override fun setGain(gain: Float) {
            synchronized(this) {
                if (ended) return
                this.gain = gain
                if (prepared) ignorePlayerException { player.setVolume(gain, gain) }
            }
        }

        override fun setRate(rate: Float) {
            synchronized(this) {
                if (ended) return
                this.rate = rate
                if (prepared) {
                    ignorePlayerException { player.playbackParams = player.playbackParams.setSpeed(rate) }
                }
            }
        }

        override fun stop() {
            synchronized(this) {
                if (ended) return
                ended = true
                if (started) ignorePlayerException { player.pause() }
                ignorePlayerException { player.release() }
            }
            endMusicVoice(this)
        }
    }

    private object SilentVoice : AudioVoice {
        override fun setGain(gain: Float) = Unit

        override fun setRate(rate: Float) = Unit

        override fun stop() = Unit
    }
}

private inline fun ignorePlayerException(action: () -> Unit) {
    try {
        action()
    } catch (_: Exception) {
        // The player may already have completed or been released by a concurrent lifecycle event.
    }
}
