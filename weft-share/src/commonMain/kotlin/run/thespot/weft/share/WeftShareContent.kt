package run.thespot.weft.share

/**
 * The content one share request hands to the system share sheet.
 *
 * A request carries exactly one kind, because the platform sheets take one: Android switches
 * between `ACTION_SEND` and `ACTION_SEND_MULTIPLE`, iOS takes an `activityItems` array, and the Web
 * takes `{text}`, `{url}`, or `{files}`. A screen that wants to share several kinds makes several
 * requests, so no adapter has to guess which of them the user meant.
 */
public sealed interface WeftShareContent {
    /** Plain text, for example a note or an exported line of a record. */
    public data class Text(public val text: String) : WeftShareContent

    /**
     * A link, optionally with text a recipient reads before opening it.
     *
     * @param url the absolute URL the sheet shares; a platform that shares text only passes it
     *   verbatim.
     * @param text optional accompanying text, for example a title.
     */
    public data class Link(public val url: String, public val text: String? = null) : WeftShareContent

    /** One file. */
    public data class File(public val file: WeftShareFile) : WeftShareContent

    /** Several files, shared in one sheet. */
    public data class Files(public val files: List<WeftShareFile>) : WeftShareContent {
        init {
            require(files.isNotEmpty()) { "a share needs at least one file" }
        }
    }
}

/**
 * One file a share request carries.
 *
 * The bytes travel with the request, the same way `weft-media` carries a picked image, so a screen
 * can share content it generated without writing a file first. The class compares by content:
 * two instances with the same name, MIME type, and bytes are the same file.
 *
 * @param name the file name a recipient sees, including its extension.
 * @param mimeType the file's media type, `type/subtype`.
 * @param bytes the file body; an empty array is reported as [WeftShareFailureReason.EmptyContent]
 *   when the request is shared, not when it is built, so a screen can validate before presenting.
 */
public class WeftShareFile(
    public val name: String,
    public val mimeType: String,
    public val bytes: ByteArray,
) {
    init {
        require(name.isNotBlank()) { "a shared file needs a name" }
        require(mimeType.isNotBlank() && '/' in mimeType) { "mimeType must be type/subtype" }
    }

    /** The size of [bytes]. */
    public val sizeBytes: Int get() = bytes.size

    /** Compares the name, the media type, and the bytes. */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeftShareFile) return false
        return name == other.name &&
            mimeType == other.mimeType &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }

    override fun toString(): String =
        "WeftShareFile(name=$name, mimeType=$mimeType, sizeBytes=$sizeBytes)"
}

/**
 * One share request.
 *
 * A platform applies the fields it supports and ignores the rest, exactly as the platform APIs
 * behave: Android reads [subject], [previewTitle], and [chooserTitle]; iOS has no subject in its
 * activity items and ignores all three; the Web sheet takes a title.
 *
 * @param content what the sheet shares.
 * @param subject the subject line a mail or message target prefills (Android `EXTRA_SUBJECT`).
 * @param previewTitle the header the Android sheet shows above the preview (`EXTRA_TITLE`).
 * @param chooserTitle the title of the Android chooser dialog.
 * @param excludedTargets platform-neutral target kinds the sheet should hide when it can.
 */
public data class WeftShareRequest(
    public val content: WeftShareContent,
    public val subject: String? = null,
    public val previewTitle: String? = null,
    public val chooserTitle: String? = null,
    public val excludedTargets: Set<WeftShareTargetKind> = emptySet(),
)

/**
 * A platform-neutral class of share target a request can ask the sheet to leave out.
 *
 * Each adapter maps the kinds it can express and ignores the rest: Android can only exclude a set of
 * components, which a package name does not identify, so it ignores the field and says so in the
 * documentation; iOS maps every kind onto an `UIActivityType`; the Web API has no exclusion at all.
 */
public enum class WeftShareTargetKind {
    Clipboard,
    Print,
    SaveToDevice,
    Mail,
    Message,
}

/** The total size of the files this content carries; zero for text and links. */
internal fun WeftShareContent.totalSizeBytes(): Int = when (this) {
    is WeftShareContent.Text -> 0
    is WeftShareContent.Link -> 0
    is WeftShareContent.File -> file.sizeBytes
    is WeftShareContent.Files -> files.sumOf { it.sizeBytes }
}

/**
 * The failure a request carries before any platform code runs, or `null` when it can be shared.
 *
 * A blank text, a blank URL, and a zero-byte file are all [WeftShareFailureReason.EmptyContent]:
 * the platform would present an empty sheet, which reads as a bug rather than as an action.
 */
internal fun WeftShareRequest.emptyContentFailure(): WeftShareFailure? = when (val content = content) {
    is WeftShareContent.Text ->
        if (content.text.isBlank()) empty("the share text is blank") else null
    is WeftShareContent.Link ->
        if (content.url.isBlank()) empty("the shared link is blank") else null
    is WeftShareContent.File ->
        if (content.file.bytes.isEmpty()) {
            empty("the shared file ${content.file.name} is empty")
        } else {
            null
        }
    is WeftShareContent.Files -> {
        val emptyFile = content.files.firstOrNull { it.bytes.isEmpty() }
        if (emptyFile == null) null else empty("the shared file ${emptyFile.name} is empty")
    }
}

private fun empty(detail: String): WeftShareFailure = WeftShareFailure(
    reason = WeftShareFailureReason.EmptyContent,
    message = detail,
)
