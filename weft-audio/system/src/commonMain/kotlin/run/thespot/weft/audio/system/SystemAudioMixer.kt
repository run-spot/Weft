package run.thespot.weft.audio.system

import run.thespot.weft.core.audio.WeftAudioBus
import run.thespot.weft.core.audio.WeftAudioDuck

/** Pure bus and duck model shared by the engine and its common tests. */
internal class SystemAudioMixer(busGains: Map<WeftAudioBus, Float>) {
    private val baseGains = busGains.toMutableMap()
    private val activeDucks = mutableMapOf<WeftAudioBus, MutableList<ActiveDuck>>()

    /** Effective bus level after applying its deepest active duck. */
    fun busGain(bus: WeftAudioBus): Float {
        val deepestDuck = activeDucks[bus]?.minOfOrNull { duck -> duck.level }
        return baseGains.getValue(bus) * (deepestDuck ?: 1f)
    }

    /** Replaces a bus default after the engine validates the requested level. */
    fun setBusGain(bus: WeftAudioBus, gain: Float) {
        baseGains[bus] = gain
    }

    /** Adds a scoped duck whose release removes only that duck from the mix. */
    fun duck(bus: WeftAudioBus, level: Float): WeftAudioDuck {
        val activeDuck = ActiveDuck(level)
        activeDucks.getOrPut(bus) { mutableListOf() }.add(activeDuck)
        return object : WeftAudioDuck {
            override val bus: WeftAudioBus = bus
            override val level: Float = level

            override fun release(fadeMillis: Int) {
                require(fadeMillis >= 0) { "A duck release fade must not be negative, but was $fadeMillis." }
                if (activeDuck.released) return
                activeDuck.released = true
                val ducks = activeDucks[bus] ?: return
                ducks.remove(activeDuck)
                if (ducks.isEmpty()) activeDucks.remove(bus)
            }
        }
    }

    /** Applies a cue's level within the effective bus level. */
    fun gainOf(bus: WeftAudioBus, cueGain: Float): Float = busGain(bus) * cueGain

    private class ActiveDuck(
        val level: Float,
        var released: Boolean = false,
    )
}
