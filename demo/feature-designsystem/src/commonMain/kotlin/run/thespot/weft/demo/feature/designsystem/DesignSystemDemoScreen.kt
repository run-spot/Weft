package run.thespot.weft.demo.feature.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftBottomSheet
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftDesignSystem
import run.thespot.weft.core.designsystem.WeftDialog
import run.thespot.weft.core.designsystem.WeftDivider
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftSwitch
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoDesignSystem
import run.thespot.weft.demo.core.DemoDetailRoute
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.navigation.WeftNavController

/**
 * The design-system tour.
 *
 * The switcher does not restyle this screen alone: the choice goes into [DemoSession], the app
 * rebuilds its Weft runtime with the selected leaf, and `WeftApp` re-applies that system's theme.
 * Every screen in the demo is written against `Weft*` components, so the whole app changes with it.
 */
@Composable
internal fun DesignSystemDemoScreen(
    session: DemoSession,
    controller: WeftNavController,
    onBack: () -> Unit,
) {
    val designSystem = LocalWeft.current.get<WeftDesignSystem>()
    val theme = LocalWeftTheme.current
    var fieldValue by remember { mutableStateOf("Weft is a KMP app framework") }
    var switchChecked by remember { mutableStateOf(true) }
    var sheetVisible by remember { mutableStateOf(false) }
    var dialogVisible by remember { mutableStateOf(false) }

    DemoPage(
        title = "Design systems",
        subtitle = "One Weft runtime installs one design system; the demo rebuilds it on every switch.",
        onBack = onBack,
    ) {
        DemoCard(title = "Installed design system") {
            WeftText(designSystem.displayName, role = WeftTextRole.Headline)
            Spacer(Modifier.height(10.dp))
            DemoValueRow("plugin id", designSystem.id)
            Spacer(Modifier.height(6.dp))
            DemoValueRow("theme id", theme.designSystemId)
            Spacer(Modifier.height(6.dp))
            DemoValueRow("dark scheme", theme.isDark.toString())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("preferred dark", designSystem.preferredDarkTheme?.toString() ?: "follow system")
        }

        DemoCard(
            title = "Switch at runtime",
            caption = "The app installs the selected leaf, so the tokens, buttons, cards and bars below are redrawn by that library.",
        ) {
            DemoDesignSystem.entries.forEach { option ->
                val active = option == session.designSystem
                WeftCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        session.selectDesignSystem(option)
                        // Rebuilding the runtime may recreate the navigation host, so re-state the
                        // current screen on the live stack: the switch then shows the same page - or
                        // the catalog - in the new design system instead of an empty history.
                        controller.replaceAll(DemoDetailRoute("design-system"))
                        session.snackbar.show("${option.label} installed")
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            WeftText(option.label, role = WeftTextRole.Label)
                            Spacer(Modifier.height(3.dp))
                            WeftText(option.note, role = WeftTextRole.Caption)
                        }
                        Spacer(Modifier.width(10.dp))
                        DemoPill(
                            label = if (active) "Installed" else "Install",
                            tone = if (active) DemoTone.Success else DemoTone.Neutral,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        DemoCard(title = "Type scale") {
            WeftText("Headline", role = WeftTextRole.Headline)
            Spacer(Modifier.height(6.dp))
            WeftText("Title", role = WeftTextRole.Title)
            Spacer(Modifier.height(6.dp))
            WeftText("Body text is drawn by the installed design system.", role = WeftTextRole.Body)
            Spacer(Modifier.height(6.dp))
            WeftText("Label", role = WeftTextRole.Label)
            Spacer(Modifier.height(6.dp))
            WeftText("Caption", role = WeftTextRole.Caption)
        }

        DemoCard(title = "Colour tokens") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ColorSwatch("primary", theme.colors.primary)
                ColorSwatch("secondary", theme.colors.secondary)
                ColorSwatch("surface", theme.colors.surfaceVariant)
                ColorSwatch("error", theme.colors.error)
            }
        }

        DemoCard(title = "Buttons") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = "Primary",
                    onClick = { session.snackbar.show("Primary pressed") },
                )
                WeftButton(
                    text = "Secondary",
                    onClick = { session.snackbar.show("Secondary pressed") },
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Text",
                    onClick = { session.snackbar.show("Text pressed") },
                    variant = WeftButtonVariant.Text,
                )
            }
            Spacer(Modifier.height(10.dp))
            WeftButton(
                text = "Disabled",
                enabled = false,
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }

        DemoCard(title = "Input") {
            WeftTextField(
                value = fieldValue,
                onValueChange = { fieldValue = it },
                placeholder = "Type something",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeftText("WeftSwitch", role = WeftTextRole.Label, modifier = Modifier.weight(1f))
                WeftSwitch(checked = switchChecked, onCheckedChange = { switchChecked = it })
            }
            Spacer(Modifier.height(6.dp))
            WeftText("checked = $switchChecked", role = WeftTextRole.Caption)
        }

        DemoCard(title = "Overlays") {
            WeftButton(
                text = "Open bottom sheet",
                onClick = { sheetVisible = true },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
            Spacer(Modifier.height(8.dp))
            WeftButton(
                text = "Open dialog",
                onClick = { dialogVisible = true },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
            Spacer(Modifier.height(8.dp))
            WeftButton(
                text = "Show snackbar",
                onClick = { session.snackbar.show("A design-system snackbar") },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
            Spacer(Modifier.height(14.dp))
            WeftDivider()
            Spacer(Modifier.height(10.dp))
            WeftText("The divider above is WeftDivider, not a box with a background.", role = WeftTextRole.Caption)
        }
    }

    WeftBottomSheet(
        visible = sheetVisible,
        onDismissRequest = { sheetVisible = false },
    ) {
        WeftText("Bottom sheet", role = WeftTextRole.Title)
        Spacer(Modifier.height(8.dp))
        WeftText("This sheet is drawn by ${designSystem.displayName}.", role = WeftTextRole.Body)
        Spacer(Modifier.height(14.dp))
        WeftButton(
            text = "Close",
            onClick = { sheetVisible = false },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    WeftDialog(
        visible = dialogVisible,
        onDismissRequest = { dialogVisible = false },
        title = "Confirm dialog",
        text = "A modal decision drawn by ${designSystem.displayName}.",
        confirmButton = {
            WeftButton(
                text = "Confirm",
                onClick = {
                    dialogVisible = false
                    session.snackbar.show("Confirmed")
                },
            )
        },
        dismissButton = {
            WeftButton(
                text = "Cancel",
                onClick = { dialogVisible = false },
                variant = WeftButtonVariant.Text,
            )
        },
    )
}

@Composable
private fun ColorSwatch(label: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        WeftSurface(color = color, shape = LocalWeftTheme.current.shapes.small) {
            Box(modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(4.dp))
        WeftText(label, role = WeftTextRole.Caption)
    }
}

@Preview
@Composable
private fun DesignSystemDemoScreenPreview() {
    DemoPreview {
        DesignSystemDemoScreen(
            session = remember { DemoSession() },
            controller = remember { WeftNavController() },
            onBack = {},
        )
    }
}
