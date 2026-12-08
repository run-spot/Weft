package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws the bottom sheet as the platform's own modal sheet, and reports whether it did.
 *
 * Every platform keeps the Compose sheet from [MontageDesignSystem]; this hook exists so iOS 26 and
 * newer can present a `UISheetPresentationController` page sheet, which the system gives the Liquid
 * Glass material, and host the sheet's content in a nested Compose scene inside it. The platform
 * without that path answers `false`, and the caller draws its Compose sheet unchanged.
 *
 * The hook runs whether or not [visible] is true: the sheet has to stay composed to animate a
 * dismissal when the screen sets `visible = false`, and the system controls that animation.
 *
 * Two behaviours belong to this path rather than to the Compose sheet:
 *
 * - **A tap on the dimmed area does not dismiss the sheet.** A page sheet has no public tap-outside
 *   dismissal; UIKit's dimming view is private. The grabber and a downward swipe dismiss it, and the
 *   presenter reports both through [onDismissRequest]. A screen that cannot give up tap-outside has
 *   no native equivalent and must keep the Compose sheet (see the rollback below).
 * - **The keyboard's overlap is reported, not applied.** The nested scene already receives Compose's
 *   IME insets, so moving it from the presenter as well would shift a focused field twice. The
 *   presenter's `onKeyboardOverlap` reports the covered points for a screen that needs to react.
 *
 * Rollback is one line: make the `iosMain` actual return `false` before it asks the façade (or
 * delete `WeftGlassSheet.ios.kt`'s native path) and every iOS version draws the Compose sheet
 * again. The version gate is inside the façade, not in this hook, so the rollback also covers a
 * future iOS where the native sheet regresses.
 *
 * - `iosMain` answers `true` only when the `WeftGlassKit` façade reports iOS 26; a system without
 *   the material keeps the Compose sheet, so a screen's dismissal behaviour does not change there.
 * - Android, Desktop, and Web answer `false`: their sheets stay the Compose sheet.
 */
@Composable
internal expect fun WeftGlassSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
): Boolean
