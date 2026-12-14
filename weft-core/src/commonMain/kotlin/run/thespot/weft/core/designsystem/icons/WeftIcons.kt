package run.thespot.weft.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The basic marks a Weft app draws without an icon dependency.
 *
 * An app that shows a chevron, a bin, or a bell needs a vector, and the dependency policy keeps
 * icon libraries out of an app module. This object is the set an app draws instead: 37 marks drawn
 * on the 24 unit grid at 24 dp with a 1.8f stroke, the same geometry `WeftTopBarItem`, `WeftNavItem`,
 * and `WeftStateView` already take as an `ImageVector`.
 *
 * Each value is a stroked vector in black with no tint, so the leaf that draws it colours it: pass
 * the vector to `Icon`/`Image` with the leaf's `ColorFilter`, or to a Weft component that tints the
 * glyph it is given. Nothing in a vector carries a token colour, because a colour baked into a
 * vector cannot follow a theme.
 *
 * The names are semantic rather than pictorial (`Back` rather than `ChevronLeft`, `Delete` rather
 * than `Trash`) so a screen reads as intent. The geometry, including the direction-aware [Back] and
 * [ChevronRight], comes from Lucide 1.2.163 under the ISC licence; see `THIRD_PARTY_NOTICES.md` at
 * the repository root for the notice and the glyph ids.
 *
 * ```kotlin
 * WeftTopBarItem(WeftIcons.Back, "Back", onClick = onBack)
 * WeftStateView(title = "No trips yet", icon = WeftIcons.Calendar, actionLabel = "Record one")
 * ```
 */
public object WeftIcons {
    /** A house: the app's home or start destination. */
    public val Home: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Home") {
            moveTo(15f, 21f)
            lineTo(15f, 13f)
            arcTo(1f, 1f, 0f, false, false, 14f, 12f)
            lineTo(10f, 12f)
            arcTo(1f, 1f, 0f, false, false, 9f, 13f)
            lineTo(9f, 21f)
            moveTo(3f, 10f)
            arcTo(2f, 2f, 0f, false, true, 3.709f, 8.472f)
            lineTo(10.709f, 2.472f)
            arcTo(2f, 2f, 0f, false, true, 13.291f, 2.472f)
            lineTo(20.291f, 8.472f)
            arcTo(2f, 2f, 0f, false, true, 21f, 10f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            close()
        }
    }

    /** A magnifier: search a field, a list, or the app. */
    public val Search: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Search") {
            moveTo(21f, 21f)
            lineTo(16.66f, 16.66f)
            moveTo(19f, 11f)
            arcTo(8f, 8f, 0f, false, true, 3f, 11f)
            arcTo(8f, 8f, 0f, true, true, 19f, 11f)
            close()
        }
    }

    /** A gear: settings and preferences. */
    public val Settings: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Settings") {
            moveTo(9.671f, 4.136f)
            arcTo(2.34f, 2.34f, 0f, false, true, 14.33f, 4.136f)
            arcTo(2.34f, 2.34f, 0f, false, false, 17.649f, 6.051f)
            arcTo(2.34f, 2.34f, 0f, false, true, 19.979f, 10.084f)
            arcTo(2.34f, 2.34f, 0f, false, false, 19.979f, 13.915f)
            arcTo(2.34f, 2.34f, 0f, false, true, 17.649f, 17.948f)
            arcTo(2.34f, 2.34f, 0f, false, false, 14.33f, 19.863f)
            arcTo(2.34f, 2.34f, 0f, false, true, 9.671f, 19.863f)
            arcTo(2.34f, 2.34f, 0f, false, false, 6.351f, 17.948f)
            arcTo(2.34f, 2.34f, 0f, false, true, 4.021f, 13.915f)
            arcTo(2.34f, 2.34f, 0f, false, false, 4.021f, 10.084f)
            arcTo(2.34f, 2.34f, 0f, false, true, 6.35f, 6.051f)
            arcTo(2.34f, 2.34f, 0f, false, false, 9.669f, 4.136f)
            moveTo(15f, 12f)
            arcTo(3f, 3f, 0f, false, true, 9f, 12f)
            arcTo(3f, 3f, 0f, true, true, 15f, 12f)
            close()
        }
    }

    /** Three rules: open the navigation drawer or a menu. */
    public val Menu: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Menu") {
            moveTo(4f, 5f)
            lineTo(20f, 5f)
            moveTo(4f, 12f)
            lineTo(20f, 12f)
            moveTo(4f, 19f)
            lineTo(20f, 19f)
        }
    }

    /** A chevron pointing back: the leading control of a pushed screen. */
    public val Back: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Back", autoMirror = true) {
            moveTo(15f, 18f)
            lineTo(9f, 12f)
            lineTo(15f, 6f)
        }
    }

    /** A chevron pointing forward: a row that opens another route. */
    public val ChevronRight: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.ChevronRight", autoMirror = true) {
            moveTo(9f, 18f)
            lineTo(15f, 12f)
            lineTo(9f, 6f)
        }
    }

    /** A chevron pointing down: expand a group or open a picker. */
    public val ChevronDown: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.ChevronDown") {
            moveTo(6f, 9f)
            lineTo(12f, 15f)
            lineTo(18f, 9f)
        }
    }

    /** A cross: dismiss the current surface. */
    public val Close: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Close") {
            moveTo(18f, 6f)
            lineTo(6f, 18f)
            moveTo(6f, 6f)
            lineTo(18f, 18f)
        }
    }

    /** Three dots: the overflow menu of a bar or a row. */
    public val More: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.More") {
            moveTo(13f, 12f)
            arcTo(1f, 1f, 0f, false, true, 11f, 12f)
            arcTo(1f, 1f, 0f, true, true, 13f, 12f)
            close()
            moveTo(20f, 12f)
            arcTo(1f, 1f, 0f, false, true, 18f, 12f)
            arcTo(1f, 1f, 0f, true, true, 20f, 12f)
            close()
            moveTo(6f, 12f)
            arcTo(1f, 1f, 0f, false, true, 4f, 12f)
            arcTo(1f, 1f, 0f, true, true, 6f, 12f)
            close()
        }
    }

    /** A plus: create an item. */
    public val Add: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Add") {
            moveTo(5f, 12f)
            lineTo(19f, 12f)
            moveTo(12f, 5f)
            lineTo(12f, 19f)
        }
    }

    /** A minus: take one away or collapse. */
    public val Remove: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Remove") {
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    /** A tick: a completed step or a confirmed choice. */
    public val Check: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Check") {
            moveTo(20f, 6f)
            lineTo(9f, 17f)
            lineTo(4f, 12f)
        }
    }

    /** A pencil: edit the value it sits beside. */
    public val Edit: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Edit") {
            moveTo(21.174f, 6.812f)
            arcTo(1f, 1f, 0f, false, false, 17.188f, 2.825f)
            lineTo(3.842f, 16.174f)
            arcTo(2f, 2f, 0f, false, false, 3.342f, 17.004f)
            lineTo(2.021f, 21.356f)
            arcTo(0.5f, 0.5f, 0f, false, false, 2.644f, 21.978f)
            lineTo(6.997f, 20.658f)
            arcTo(2f, 2f, 0f, false, false, 7.827f, 20.161f)
            close()
            moveTo(15f, 5f)
            lineTo(19f, 9f)
        }
    }

    /** A bin: remove the item, always with a confirmation. */
    public val Delete: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Delete") {
            moveTo(10f, 11f)
            lineTo(10f, 17f)
            moveTo(14f, 11f)
            lineTo(14f, 17f)
            moveTo(19f, 6f)
            lineTo(19f, 20f)
            arcTo(2f, 2f, 0f, false, true, 17f, 22f)
            lineTo(7f, 22f)
            arcTo(2f, 2f, 0f, false, true, 5f, 20f)
            lineTo(5f, 6f)
            moveTo(3f, 6f)
            lineTo(21f, 6f)
            moveTo(8f, 6f)
            lineTo(8f, 4f)
            arcTo(2f, 2f, 0f, false, true, 10f, 2f)
            lineTo(14f, 2f)
            arcTo(2f, 2f, 0f, false, true, 16f, 4f)
            lineTo(16f, 6f)
        }
    }

    /** Three connected dots: share to another app. */
    public val Share: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Share") {
            moveTo(21f, 5f)
            arcTo(3f, 3f, 0f, false, true, 15f, 5f)
            arcTo(3f, 3f, 0f, true, true, 21f, 5f)
            close()
            moveTo(9f, 12f)
            arcTo(3f, 3f, 0f, false, true, 3f, 12f)
            arcTo(3f, 3f, 0f, true, true, 9f, 12f)
            close()
            moveTo(21f, 19f)
            arcTo(3f, 3f, 0f, false, true, 15f, 19f)
            arcTo(3f, 3f, 0f, true, true, 21f, 19f)
            close()
            moveTo(8.59f, 13.51f)
            lineTo(15.42f, 17.49f)
            moveTo(15.41f, 6.51f)
            lineTo(8.59f, 10.49f)
        }
    }

    /** An arrow into a tray: save a file to the device. */
    public val Download: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Download") {
            moveTo(12f, 15f)
            lineTo(12f, 3f)
            moveTo(21f, 15f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 15f)
            moveTo(7f, 10f)
            lineTo(12f, 15f)
            lineTo(17f, 10f)
        }
    }

    /** An arrow out of a tray: send a file out. */
    public val Upload: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Upload") {
            moveTo(12f, 3f)
            lineTo(12f, 15f)
            moveTo(17f, 8f)
            lineTo(12f, 3f)
            lineTo(7f, 8f)
            moveTo(21f, 15f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 15f)
        }
    }

    /** Two arrows in a circle: reload the content. */
    public val Refresh: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Refresh") {
            moveTo(3f, 12f)
            arcTo(9f, 9f, 0f, false, true, 12f, 3f)
            arcTo(9.75f, 9.75f, 0f, false, true, 18.74f, 5.74f)
            lineTo(21f, 8f)
            moveTo(21f, 3f)
            lineTo(21f, 8f)
            lineTo(16f, 8f)
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, false, true, 12f, 21f)
            arcTo(9.75f, 9.75f, 0f, false, true, 5.26f, 18.26f)
            lineTo(3f, 16f)
            moveTo(8f, 16f)
            lineTo(3f, 16f)
            lineTo(3f, 21f)
        }
    }

    /** A funnel: narrow a list. */
    public val Filter: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Filter") {
            moveTo(22f, 3f)
            lineTo(2f, 3f)
            lineTo(10f, 12.46f)
            lineTo(10f, 19f)
            lineTo(14f, 21f)
            lineTo(14f, 12.46f)
            close()
        }
    }

    /** One head and shoulders: a person, or the signed-in account. */
    public val Person: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Person") {
            moveTo(19f, 21f)
            lineTo(19f, 19f)
            arcTo(4f, 4f, 0f, false, false, 15f, 15f)
            lineTo(9f, 15f)
            arcTo(4f, 4f, 0f, false, false, 5f, 19f)
            lineTo(5f, 21f)
            moveTo(16f, 7f)
            arcTo(4f, 4f, 0f, false, true, 8f, 7f)
            arcTo(4f, 4f, 0f, true, true, 16f, 7f)
            close()
        }
    }

    /** Two heads and shoulders: a group of people. */
    public val People: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.People") {
            moveTo(16f, 21f)
            lineTo(16f, 19f)
            arcTo(4f, 4f, 0f, false, false, 12f, 15f)
            lineTo(6f, 15f)
            arcTo(4f, 4f, 0f, false, false, 2f, 19f)
            lineTo(2f, 21f)
            moveTo(16f, 3.128f)
            arcTo(4f, 4f, 0f, false, true, 16f, 10.872f)
            moveTo(22f, 21f)
            lineTo(22f, 19f)
            arcTo(4f, 4f, 0f, false, false, 19f, 15.13f)
            moveTo(13f, 7f)
            arcTo(4f, 4f, 0f, false, true, 5f, 7f)
            arcTo(4f, 4f, 0f, true, true, 13f, 7f)
            close()
        }
    }

    /** A heart: a favourite or a like. */
    public val Heart: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Heart") {
            moveTo(2f, 9.5f)
            arcTo(5.5f, 5.5f, 0f, false, true, 11.591f, 5.824f)
            arcTo(0.56f, 0.56f, 0f, false, false, 12.409f, 5.824f)
            arcTo(5.49f, 5.49f, 0f, false, true, 22f, 9.5f)
            curveTo(22f, 11.79f, 20.5f, 13.5f, 19f, 15f)
            lineTo(13.508f, 20.313f)
            arcTo(2f, 2f, 0f, false, true, 10.508f, 20.332f)
            lineTo(5f, 15f)
            curveTo(3.5f, 13.5f, 2f, 11.8f, 2f, 9.5f)
        }
    }

    /** A star: a rating or a highlight. */
    public val Star: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Star") {
            moveTo(11.525f, 2.295f)
            arcTo(0.53f, 0.53f, 0f, false, true, 12.475f, 2.295f)
            lineTo(14.785f, 6.974f)
            arcTo(2.12f, 2.12f, 0f, false, false, 16.38f, 8.134f)
            lineTo(21.546f, 8.89f)
            arcTo(0.53f, 0.53f, 0f, false, true, 21.84f, 9.794f)
            lineTo(18.104f, 13.432f)
            arcTo(2.12f, 2.12f, 0f, false, false, 17.493f, 15.31f)
            lineTo(18.375f, 20.45f)
            arcTo(0.53f, 0.53f, 0f, false, true, 17.604f, 21.01f)
            lineTo(12.986f, 18.582f)
            arcTo(2.12f, 2.12f, 0f, false, false, 11.013f, 18.582f)
            lineTo(6.396f, 21.01f)
            arcTo(0.53f, 0.53f, 0f, false, true, 5.626f, 20.45f)
            lineTo(6.507f, 15.311f)
            arcTo(2.12f, 2.12f, 0f, false, false, 5.896f, 13.432f)
            lineTo(2.16f, 9.795f)
            arcTo(0.53f, 0.53f, 0f, false, true, 2.454f, 8.889f)
            lineTo(7.619f, 8.134f)
            arcTo(2.12f, 2.12f, 0f, false, false, 9.216f, 6.974f)
            close()
        }
    }

    /** A bookmark: save for later. */
    public val Bookmark: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Bookmark") {
            moveTo(17f, 3f)
            arcTo(2f, 2f, 0f, false, true, 19f, 5f)
            lineTo(19f, 20f)
            arcTo(1f, 1f, 0f, false, true, 17.504f, 20.868f)
            lineTo(12.992f, 18.29f)
            arcTo(2f, 2f, 0f, false, false, 11.008f, 18.29f)
            lineTo(6.496f, 20.868f)
            arcTo(1f, 1f, 0f, false, true, 5f, 20f)
            lineTo(5f, 5f)
            arcTo(2f, 2f, 0f, false, true, 7f, 3f)
            close()
        }
    }

    /** A bell: notifications and reminders. */
    public val Bell: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Bell") {
            moveTo(10.268f, 21f)
            arcTo(2f, 2f, 0f, false, false, 13.732f, 21f)
            moveTo(3.262f, 15.326f)
            arcTo(1f, 1f, 0f, false, false, 4f, 17f)
            lineTo(20f, 17f)
            arcTo(1f, 1f, 0f, false, false, 20.74f, 15.327f)
            curveTo(19.41f, 13.956f, 18f, 12.499f, 18f, 8f)
            arcTo(6f, 6f, 0f, false, false, 6f, 8f)
            curveTo(6f, 12.499f, 4.589f, 13.956f, 3.262f, 15.326f)
        }
    }

    /** A calendar page: a date or a schedule. */
    public val Calendar: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Calendar") {
            moveTo(8f, 2f)
            lineTo(8f, 5f)
            moveTo(16f, 2f)
            lineTo(16f, 5f)
            moveTo(5f, 3f)
            lineTo(19f, 3f)
            arcTo(2f, 2f, 0f, false, true, 21f, 5f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 5f)
            arcTo(2f, 2f, 0f, false, true, 5f, 3f)
            close()
            moveTo(3f, 9f)
            lineTo(21f, 9f)
        }
    }

    /** A clock face: a time or a duration. */
    public val Clock: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Clock") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, false, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            close()
            moveTo(12f, 6f)
            lineTo(12f, 12f)
            lineTo(16f, 14f)
        }
    }

    /** A camera: take a photo. */
    public val Camera: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Camera") {
            moveTo(13.997f, 4f)
            arcTo(2f, 2f, 0f, false, true, 15.757f, 5.05f)
            lineTo(16.243f, 5.95f)
            arcTo(2f, 2f, 0f, false, false, 18.003f, 7f)
            lineTo(20f, 7f)
            arcTo(2f, 2f, 0f, false, true, 22f, 9f)
            lineTo(22f, 18f)
            arcTo(2f, 2f, 0f, false, true, 20f, 20f)
            lineTo(4f, 20f)
            arcTo(2f, 2f, 0f, false, true, 2f, 18f)
            lineTo(2f, 9f)
            arcTo(2f, 2f, 0f, false, true, 4f, 7f)
            lineTo(5.997f, 7f)
            arcTo(2f, 2f, 0f, false, false, 7.756f, 5.952f)
            lineTo(8.245f, 5.048f)
            arcTo(2f, 2f, 0f, false, true, 10.004f, 4f)
            close()
            moveTo(15f, 13f)
            arcTo(3f, 3f, 0f, false, true, 9f, 13f)
            arcTo(3f, 3f, 0f, true, true, 15f, 13f)
            close()
        }
    }

    /** A framed picture: a photo or an image picker. */
    public val Image: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Image") {
            moveTo(5f, 3f)
            lineTo(19f, 3f)
            arcTo(2f, 2f, 0f, false, true, 21f, 5f)
            lineTo(21f, 19f)
            arcTo(2f, 2f, 0f, false, true, 19f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 5f)
            arcTo(2f, 2f, 0f, false, true, 5f, 3f)
            close()
            moveTo(11f, 9f)
            arcTo(2f, 2f, 0f, false, true, 7f, 9f)
            arcTo(2f, 2f, 0f, true, true, 11f, 9f)
            close()
            moveTo(21f, 15f)
            lineTo(17.914f, 11.914f)
            arcTo(2f, 2f, 0f, false, false, 15.086f, 11.914f)
            lineTo(6f, 21f)
        }
    }

    /** A play triangle: start playback. */
    public val Play: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Play") {
            moveTo(5f, 5f)
            arcTo(2f, 2f, 0f, false, true, 8.008f, 3.272f)
            lineTo(20.005f, 10.27f)
            arcTo(2f, 2f, 0f, false, true, 20.008f, 13.728f)
            lineTo(8.008f, 20.728f)
            arcTo(2f, 2f, 0f, false, true, 5f, 19f)
            close()
        }
    }

    /** Two bars: pause playback. */
    public val Pause: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Pause") {
            moveTo(15f, 3f)
            lineTo(18f, 3f)
            arcTo(1f, 1f, 0f, false, true, 19f, 4f)
            lineTo(19f, 20f)
            arcTo(1f, 1f, 0f, false, true, 18f, 21f)
            lineTo(15f, 21f)
            arcTo(1f, 1f, 0f, false, true, 14f, 20f)
            lineTo(14f, 4f)
            arcTo(1f, 1f, 0f, false, true, 15f, 3f)
            close()
            moveTo(6f, 3f)
            lineTo(9f, 3f)
            arcTo(1f, 1f, 0f, false, true, 10f, 4f)
            lineTo(10f, 20f)
            arcTo(1f, 1f, 0f, false, true, 9f, 21f)
            lineTo(6f, 21f)
            arcTo(1f, 1f, 0f, false, true, 5f, 20f)
            lineTo(5f, 4f)
            arcTo(1f, 1f, 0f, false, true, 6f, 3f)
            close()
        }
    }

    /** A microphone: record or speak. */
    public val Mic: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Mic") {
            moveTo(12f, 19f)
            lineTo(12f, 22f)
            moveTo(19f, 10f)
            lineTo(19f, 12f)
            arcTo(7f, 7f, 0f, false, true, 5f, 12f)
            lineTo(5f, 10f)
            moveTo(12f, 2f)
            lineTo(12f, 2f)
            arcTo(3f, 3f, 0f, false, true, 15f, 5f)
            lineTo(15f, 12f)
            arcTo(3f, 3f, 0f, false, true, 12f, 15f)
            lineTo(12f, 15f)
            arcTo(3f, 3f, 0f, false, true, 9f, 12f)
            lineTo(9f, 5f)
            arcTo(3f, 3f, 0f, false, true, 12f, 2f)
            close()
        }
    }

    /** A circled i: information about the screen. */
    public val Info: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Info") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, false, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            close()
            moveTo(12f, 16f)
            lineTo(12f, 12f)
            moveTo(12f, 8f)
            lineTo(12.01f, 8f)
        }
    }

    /** A triangle around an exclamation point: something needs attention. */
    public val Warning: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Warning") {
            moveTo(21.73f, 18f)
            lineTo(13.73f, 4f)
            arcTo(2f, 2f, 0f, false, false, 10.25f, 4f)
            lineTo(2.25f, 18f)
            arcTo(2f, 2f, 0f, false, false, 4f, 21f)
            lineTo(20f, 21f)
            arcTo(2f, 2f, 0f, false, false, 21.73f, 18f)
            moveTo(12f, 9f)
            lineTo(12f, 13f)
            moveTo(12f, 17f)
            lineTo(12.01f, 17f)
        }
    }

    /** A circled cross: the content failed to load. */
    public val Error: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Error") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, false, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            close()
            moveTo(15f, 9f)
            lineTo(9f, 15f)
            moveTo(9f, 9f)
            lineTo(15f, 15f)
        }
    }

    /** A circled tick: the action finished. */
    public val Success: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Success") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, false, true, 2f, 12f)
            arcTo(10f, 10f, 0f, true, true, 22f, 12f)
            close()
            moveTo(16f, 9f)
            lineTo(10.5f, 14.5f)
            lineTo(8f, 12f)
        }
    }

    /** A broken circle: work in progress. */
    public val Loading: ImageVector by lazy(LazyThreadSafetyMode.PUBLICATION) {
        weftIcon("WeftIcons.Loading") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 14.781f, 3.44f)
        }
    }
}
