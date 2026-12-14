package run.thespot.weft.rive

/**
 * The `.riv` document a [WeftRive] plays.
 *
 * A Rive document is a binary export from the Rive editor, so the bytes are the one form every
 * target can consume: Android hands them to `rive-android` as a `RiveFileSource.Bytes`, iOS hands
 * them to `RiveRuntime` as `Data`, and the browser decodes them into an `ArrayBuffer`. Weft has no
 * shared asset registry - `weft-media` takes a request per capability and the maps take vendor
 * models - so a source names its bytes instead of resolving a resource path the library could not
 * check on three platforms.
 *
 * ```kotlin
 * val onboarding = WeftRiveSource.Bytes("onboarding", remember { File("onboarding.riv").readBytes() })
 * ```
 */
public sealed interface WeftRiveSource {
    /** A name a screen recognises in a log or an error message. */
    public val name: String

    /**
     * A document already in memory.
     *
     * Two sources with the same [name] and the same bytes are equal, so a screen that rebuilds the
     * source on every recomposition does not reload the file. Keep the `ByteArray` itself stable
     * (for example behind [remember]) and the identity comparison is a content comparison of one
     * array.
     *
     * @param data the `.riv` bytes, exactly as the editor exported them.
     */
    public class Bytes(
        override val name: String,
        public val data: ByteArray,
    ) : WeftRiveSource {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Bytes) return false
            return name == other.name && data.contentEquals(other.data)
        }

        override fun hashCode(): Int = 31 * name.hashCode() + data.contentHashCode()

        override fun toString(): String = "WeftRiveSource.Bytes(name=$name, size=${data.size})"
    }
}

/**
 * The bytes of the controller's document, as the one form every platform runtime accepts.
 *
 * The `when` has a single branch because [WeftRiveSource.Bytes] is the only source this version
 * ships; a second source would break this compilation on purpose, so no target can silently ignore
 * it.
 */
internal val WeftRiveController.documentBytes: ByteArray
    get() = when (val document = source) {
        is WeftRiveSource.Bytes -> document.data
    }
