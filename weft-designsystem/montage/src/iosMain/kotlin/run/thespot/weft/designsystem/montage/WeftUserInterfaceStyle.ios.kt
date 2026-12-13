package run.thespot.weft.designsystem.montage

import platform.UIKit.UIUserInterfaceStyle

/**
 * Maps the active Weft theme polarity to UIKit's [UIUserInterfaceStyle] so native iOS 26
 * `UIGlassEffect` materials and system controls follow `WeftThemeProvider(isDarkTheme = ...)`
 * even when the app overrides the host device's appearance.
 */
internal fun Boolean.toUiUserInterfaceStyle(): UIUserInterfaceStyle =
    if (this) {
        UIUserInterfaceStyle.UIUserInterfaceStyleDark
    } else {
        UIUserInterfaceStyle.UIUserInterfaceStyleLight
    }
