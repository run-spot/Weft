package run.thespot.weft.audio.system

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile
import run.thespot.weft.core.audio.WeftAudioBus
import run.thespot.weft.core.audio.WeftAudioCue
import run.thespot.weft.core.audio.WeftAudioDuck
import run.thespot.weft.core.audio.WeftAudioEngine
import run.thespot.weft.core.audio.WeftAudioHandle
import run.thespot.weft.core.audio.WeftAudioParameters
import run.thespot.weft.core.audio.WeftAudioPlaybackState
import run.thespot.weft.core.audio.WeftAudioSource
import run.thespot.weft.core.audio.WeftAudioState

/** Shared engine logic that mixes cues and delegates playback to the target backend. */
internal class SystemAudioEngine(
    private val config: SystemAudioConfig,
    private val backend: AudioBackend?,
) : WeftAudioEngine, AudioBackendHost {
    override val id: String = "system"

    override val displayName: String = "System audio"

    private val mixer = SystemAudioMixer(config.resolvedBusGains())
    private val stateFlow = MutableStateFlow(initialState())
    override val state: StateFlow<WeftAudioState> = stateFlow.asStateFlow()

    private val voices = MutableStateFlow<List<LiveAudioHandle>>(emptyList())

    @Volatile
    private var disposed: Boolean = false

    init {
        backend?.attach(this)
    }

    override fun play(cue: WeftAudioCue): WeftAudioHandle {
        val handle = LiveAudioHandle(cue)
        if (disposed) return handle.fail(DISPOSED_REASON)
        if (cue.source is WeftAudioSource.Remote) {
            val unavailable = stateFlow.value as? WeftAudioState.Unavailable
            val reason = listOfNotNull(unavailable?.reason, REMOTE_AUDIO_REASON).joinToString(" ")
            return handle.fail(reason)
        }
        if (backend == null) {
            val unavailable = stateFlow.value as? WeftAudioState.Unavailable
            return handle.fail(unavailable?.reason ?: unavailableAudioReason(weftAudioPlatformName))
        }

        when (val currentState = stateFlow.value) {
            is WeftAudioState.Suspended -> {
                if (cue.loop) {
                    voices.update { it + handle }
                } else {
                    handle.fail("The audio engine is suspended (${currentState.reason}).")
                }
            }

            WeftAudioState.Ready -> {
                voices.update { it + handle }
                handle.open()
            }

            is WeftAudioState.Unavailable -> handle.fail(currentState.reason)
            is WeftAudioState.Error -> handle.fail(currentState.message)
        }
        return handle
    }

    override fun busGain(bus: WeftAudioBus): Float = mixer.busGain(bus)

    override fun setBusGain(bus: WeftAudioBus, gain: Float) {
        require(gain.isFinite() && gain in 0f..WeftAudioEngine.MAX_BUS_GAIN) {
            "A bus gain must be between 0f and ${WeftAudioEngine.MAX_BUS_GAIN}, but was $gain."
        }
        mixer.setBusGain(bus, gain)
        updateBusVoices(bus)
    }

    override fun duck(bus: WeftAudioBus, level: Float): WeftAudioDuck {
        require(level.isFinite() && level in 0f..1f) {
            "A duck level must be between 0f and 1f, but was $level."
        }
        val mixerDuck = mixer.duck(bus, level)
        updateBusVoices(bus)
        return object : WeftAudioDuck {
            @Volatile
            private var released = false

            override val bus: WeftAudioBus = bus
            override val level: Float = level

            override fun release(fadeMillis: Int) {
                require(fadeMillis >= 0) { "A duck release fade must not be negative, but was $fadeMillis." }
                if (released) return
                released = true
                mixerDuck.release(fadeMillis)
                updateBusVoices(bus)
            }
        }
    }

    override fun suspend(reason: String) {
        require(reason.isNotBlank()) { "A suspend reason must not be blank." }
        if (disposed || stateFlow.value !is WeftAudioState.Ready) return
        stateFlow.value = WeftAudioState.Suspended(reason)
        voices.value.forEach(LiveAudioHandle::suspendPlayback)
    }

    override fun resume() {
        if (disposed || stateFlow.value !is WeftAudioState.Suspended) return
        stateFlow.value = WeftAudioState.Ready
        voices.value.filter { handle -> handle.cue.loop }.forEach(LiveAudioHandle::open)
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        voices.value.forEach(LiveAudioHandle::stopForDisposal)
        voices.value = emptyList()
        try {
            backend?.dispose()
        } catch (_: Exception) {
            stateFlow.value = WeftAudioState.Unavailable(DISPOSED_REASON)
            return
        }
        stateFlow.value = WeftAudioState.Unavailable(DISPOSED_REASON)
    }

    override fun onInterrupted(reason: String) {
        suspend(reason)
    }

    override fun onWentToBackground() {
        if (config.autoSuspendOnBackground) suspend(WeftAudioEngine.SUSPEND_REASON_APP)
    }

    override fun onReturnedToForeground() {
        resume()
    }

    private fun initialState(): WeftAudioState = when {
        backend != null -> WeftAudioState.Ready
        weftAudioPlatformName == "Android" -> WeftAudioState.Unavailable(androidAudioInitializationReason())
        else -> WeftAudioState.Unavailable(unavailableAudioReason(weftAudioPlatformName))
    }

    private fun updateBusVoices(bus: WeftAudioBus) {
        voices.value.filter { handle -> handle.cue.bus == bus }.forEach(LiveAudioHandle::updateGain)
    }

    private fun removeVoice(handle: LiveAudioHandle) {
        voices.update { current -> current - handle }
    }

    private inner class LiveAudioHandle(
        override val cue: WeftAudioCue,
    ) : WeftAudioHandle {
        private val stateFlow = MutableStateFlow<WeftAudioPlaybackState>(WeftAudioPlaybackState.Preparing)
        override val state: StateFlow<WeftAudioPlaybackState> = stateFlow.asStateFlow()

        @Volatile
        private var platformVoice: AudioVoice? = null

        @Volatile
        private var terminal: Boolean = false

        @Volatile
        private var parameters: WeftAudioParameters = WeftAudioParameters(rate = cue.rate)

        override fun update(parameters: WeftAudioParameters) {
            if (!cue.loop || terminal) return
            this.parameters = parameters
            val voice = platformVoice ?: return
            if (terminal) return
            voice.setGain(currentGain())
            voice.setRate(parameters.rate)
        }

        override fun stop(fadeOutMillis: Int) {
            require(fadeOutMillis >= 0) {
                "A stop fade must not be negative, but was $fadeOutMillis."
            }
            if (terminal) return
            terminal = true
            stopPlatformVoice()
            stateFlow.value = WeftAudioPlaybackState.Stopped
            removeVoice(this)
        }

        fun open() {
            if (terminal || disposed || this@SystemAudioEngine.stateFlow.value != WeftAudioState.Ready) return
            stateFlow.value = WeftAudioPlaybackState.Preparing
            val openedVoice = try {
                backend?.open(
                    cue = cue,
                    gain = currentGain(),
                    onStarted = ::markStarted,
                    onFailed = { reason -> fail(reason) },
                )
            } catch (_: Exception) {
                fail("The platform audio player could not open this packaged asset.")
                null
            }
            if (openedVoice != null) attachVoice(openedVoice)
        }

        fun suspendPlayback() {
            if (terminal) return
            if (!cue.loop) {
                terminal = true
                stopPlatformVoice()
                stateFlow.value = WeftAudioPlaybackState.Stopped
                removeVoice(this)
                return
            }
            stopPlatformVoice()
            stateFlow.value = WeftAudioPlaybackState.Preparing
        }

        fun stopForDisposal() {
            if (stateFlow.value == WeftAudioPlaybackState.Stopped) return
            terminal = true
            stopPlatformVoice()
            stateFlow.value = WeftAudioPlaybackState.Stopped
        }

        fun updateGain() {
            if (terminal) return
            val voice = platformVoice ?: return
            if (!terminal) voice.setGain(currentGain())
        }

        fun fail(reason: String): LiveAudioHandle {
            if (terminal) return this
            terminal = true
            stopPlatformVoice()
            stateFlow.value = WeftAudioPlaybackState.Failed(reason)
            removeVoice(this)
            return this
        }

        private fun markStarted() {
            if (terminal || disposed || this@SystemAudioEngine.stateFlow.value != WeftAudioState.Ready) return
            stateFlow.value = WeftAudioPlaybackState.Playing
        }

        private fun attachVoice(voice: AudioVoice) {
            if (terminal || disposed) {
                voice.stop()
                return
            }
            platformVoice = voice
            if (terminal || disposed) {
                if (platformVoice === voice) platformVoice = null
                voice.stop()
                return
            }
            voice.setGain(currentGain())
            voice.setRate(parameters.rate)
            if (terminal || disposed) {
                if (platformVoice === voice) platformVoice = null
                voice.stop()
            }
        }

        private fun currentGain(): Float = mixer.gainOf(cue.bus, cue.gain * parameters.gain)

        private fun stopPlatformVoice() {
            val voice = platformVoice
            platformVoice = null
            if (voice != null) {
                try {
                    voice.stop()
                } catch (_: Exception) {
                    // A concurrent backend disposal may already have released this platform voice.
                }
            }
        }
    }

    private companion object {
        const val DISPOSED_REASON = "The audio engine was disposed."
        const val REMOTE_AUDIO_REASON =
            "The system leaf plays packaged assets; an engine leaf which streams remote audio is needed."
    }
}
