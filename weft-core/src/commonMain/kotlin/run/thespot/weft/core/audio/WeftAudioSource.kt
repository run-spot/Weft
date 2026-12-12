package run.thespot.weft.core.audio

/**
 * Where a sound's bytes come from.
 *
 * The contract names a location, never a loader: an engine leaf resolves [Asset] inside the app
 * bundle and [Remote] over the network with the platform facilities it already has, so a screen can
 * describe a sound without knowing whether it is packaged or fetched.
 *
 * A source is public content. Never put a signed URL with a token, a player identifier, or any
 * credential in a [Remote]: the engine logs sources in diagnostics, and a URL that carries a secret
 * becomes a secret in a log.
 */
public sealed interface WeftAudioSource {
    /**
     * A file the app ships: a path relative to the app's audio folder, for example
     * `audio/engine_idle.ogg`.
     *
     * An Android engine resolves it in `assets`, an Apple engine in the app bundle, a Desktop engine
     * against the application directory, and a Web engine against the app's served resources. A
     * leading `/` is not required and is ignored, so one constant works on every target.
     */
    public data class Asset(
        public val path: String,
    ) : WeftAudioSource {
        init {
            require(path.isNotBlank()) { "An audio asset needs a path." }
        }
    }

    /**
     * A sound the app fetches over HTTPS, for example an episode's music bed.
     *
     * Only `https` and `http` are accepted: an engine hands the URL to a platform player, and any
     * other scheme would be a file or an intent the app did not describe.
     */
    public data class Remote(
        public val url: String,
    ) : WeftAudioSource {
        init {
            require(url.startsWith("https://") || url.startsWith("http://")) {
                "An audio URL must use http or https, but was ${url.take(SCHEME_HINT_LENGTH)}."
            }
        }

        private companion object {
            /** Enough of a rejected value to recognise it, without echoing a whole URL into a log. */
            const val SCHEME_HINT_LENGTH = 24
        }
    }
}
