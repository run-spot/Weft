package run.thespot.weft.rive

/**
 * One write a screen asked of the surface before it could reach the runtime.
 *
 * A command is both the queued form and the applied form: [applyTo] is what a surface receives, so
 * the controller needs no second switch when it flushes the queue.
 */
internal sealed interface WeftRiveCommand {
    /** Applies this command to [binding]; a runtime that rejects it throws and is reported as an error. */
    fun applyTo(binding: WeftRiveBinding)

    /**
     * True when [other] writes the same thing this command writes.
     *
     * A queued value for one property is superseded by a newer one, while play, pause, and reset keep
     * only the newest of their own kind.
     */
    fun sameTargetAs(other: WeftRiveCommand): Boolean

    data object Play : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.play()
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean = other is Play
    }

    data object Pause : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.pause()
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean = other is Pause
    }

    data object Reset : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.reset()
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean = other is Reset
    }

    data class SetBoolean(
        val path: String,
        val value: Boolean,
    ) : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.setBoolean(path, value)
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean =
            other is SetBoolean && other.path == path
    }

    data class SetNumber(
        val path: String,
        val value: Float,
    ) : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.setNumber(path, value)
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean =
            other is SetNumber && other.path == path
    }

    data class SetString(
        val path: String,
        val value: String,
    ) : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.setString(path, value)
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean =
            other is SetString && other.path == path
    }

    data class SetEnum(
        val path: String,
        val value: String,
    ) : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.setEnum(path, value)
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean =
            other is SetEnum && other.path == path
    }

    data class FireTrigger(
        val path: String,
    ) : WeftRiveCommand {
        override fun applyTo(binding: WeftRiveBinding) {
            binding.fireTrigger(path)
        }

        override fun sameTargetAs(other: WeftRiveCommand): Boolean =
            other is FireTrigger && other.path == path
    }
}
