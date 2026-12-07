package run.thespot.weft.share

/**
 * The Desktop entry point into the deep-link bridge.
 *
 * A Desktop launch can carry the link as an argument (`weft://record/42` on Linux, macOS, and a
 * registered handler on Windows). The module reads the arguments and returns the first one that
 * parses as an absolute link; a second instance launched from the OS is delivered to the running one
 * by the app or its packaging, which this module does not own.
 */
public object WeftDeepLinkDesktop {
    /**
     * The first argument that is an absolute link, or `null`.
     *
     * A Windows path such as `C:\Users` looks like a one-letter scheme, so a candidate scheme must be
     * at least two characters and the argument must parse as a link before it is returned.
     */
    public fun linkFrom(args: Array<String>): String? = args.firstOrNull(::isLinkArgument)

    /** Whether [argument] is an absolute link this bridge should adopt. */
    public fun isLinkArgument(argument: String): Boolean {
        val candidate = argument.trim()
        if (candidate.isEmpty() || candidate.startsWith('-')) return false
        val colon = candidate.indexOf(':')
        if (colon < 2) return false
        val scheme = candidate.substring(0, colon)
        if (!scheme.first().isLetter()) return false
        if (!scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) return false
        return WeftLink.parseOrNull(candidate) != null
    }
}
