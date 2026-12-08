package run.thespot.weft.share

import androidx.core.content.FileProvider

/**
 * The module's own `FileProvider`.
 *
 * The share sheet hands a target app a content URI for each shared file, and the authority is the
 * app's `${applicationId}.weft.share`. The class exists because a manifest cannot declare
 * `androidx.core.content.FileProvider` twice: an app that also consumes `weft-media`, or any other
 * library that declares the same class with its own authority, fails the manifest merge with
 * "Attribute provider#androidx.core.content.FileProvider@authorities ... is also present at ...".
 * A class per module lets each module keep its own authority in the same app.
 */
public class WeftShareFileProvider : FileProvider()
