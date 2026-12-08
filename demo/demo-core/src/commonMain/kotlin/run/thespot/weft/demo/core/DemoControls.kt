package run.thespot.weft.demo.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftDialog
import run.thespot.weft.core.designsystem.WeftSwitch
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.core.designsystem.WeftTextRole

/**
 * The controls every demo screen composes the same way: a labelled option row, a labelled field, a
 * switch row, an empty state, and a destructive confirmation.
 *
 * Each one is the design system's own primitive arranged the way a Korean app arranges it, because
 * the library has no chip, segmented control, labelled field or empty-state component yet:
 *
 * - [DemoOptionRow] shows the choice in the button's fill instead of a `(selected)` suffix that
 *   changes the button's width when it is picked.
 * - [DemoTextField] keeps the label above the field, so a filled field still says what it is; the
 *   placeholder alone disappears on the first keystroke.
 * - [DemoSwitchRow] puts the label on the left and makes the whole row the toggle, not only the
 *   switch track.
 * - [DemoEmptyState] pairs the sentence with the action that fills it.
 * - [DemoDestructiveDialog] asks before a step that cannot be undone.
 *
 * A new primitive that no design system can draw belongs in `:weft-core` and every leaf, not here.
 */

/**
 * A labelled row of mutually exclusive options, each drawn as a weighted button.
 *
 * [optionsPerRow] caps one row at three buttons - the same layout the Bevy scene's SPEED row uses -
 * so a long list wraps instead of squeezing every label onto one line. The chosen option is the
 * Primary variant and nothing else changes, so selecting an option never reflows the row; the
 * `selected` semantics property carries the state that the missing suffix would have said.
 */
@Composable
public fun <T> DemoOptionRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionsPerRow: Int = 3,
    enabled: Boolean = true,
) {
    require(optionsPerRow > 0) { "optionsPerRow must be positive, was $optionsPerRow" }
    Column(modifier = modifier.fillMaxWidth()) {
        WeftText(label, role = WeftTextRole.Label)
        Spacer(Modifier.height(6.dp))
        options.chunked(optionsPerRow).forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                row.forEach { option ->
                    val chosen = option == selected
                    WeftButton(
                        text = optionLabel(option),
                        onClick = { onSelect(option) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) { this.selected = chosen },
                        enabled = enabled,
                        variant = if (chosen) {
                            WeftButtonVariant.Primary
                        } else {
                            WeftButtonVariant.Secondary
                        },
                    )
                }
            }
        }
    }
}

/**
 * A field with the label above it and, when [error] is set, the reason below it.
 *
 * The design system's field takes a placeholder only, which disappears as soon as the field has
 * text, so the label is composed here. The error stays with the field it belongs to instead of
 * collecting at the bottom of the card, where a reader has to guess which input it is about.
 */
@Composable
public fun DemoTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    error: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        WeftText(label, role = WeftTextRole.Label)
        Spacer(Modifier.height(6.dp))
        WeftTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = placeholder,
            enabled = enabled,
        )
        if (error != null) {
            Spacer(Modifier.height(4.dp))
            WeftText(
                text = error,
                role = WeftTextRole.Caption,
                color = LocalWeftTheme.current.colors.error,
            )
        }
    }
}

/**
 * A setting row: the label on the left, the switch on the right, and the whole row as the target.
 *
 * Tapping the label toggles the setting, which is what a Korean form does and what a 26dp switch
 * track does not offer on its own. The switch keeps its own tap target but gives up its semantics,
 * so a screen reader announces one switch per row instead of two nodes for one setting.
 */
@Composable
public fun DemoSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(label, role = WeftTextRole.Label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        WeftSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.clearAndSetSemantics {},
            enabled = enabled,
        )
    }
}

/**
 * An empty list's sentence plus the action that fills it.
 *
 * A bare "No image yet." tells a reader what is missing but not what to do; the action is the
 * Secondary variant rather than a text button because the design system's text variant keeps its
 * hit area at the label's size.
 */
@Composable
public fun DemoEmptyState(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WeftText(text, role = WeftTextRole.Caption)
        WeftButton(
            text = actionLabel,
            onClick = onAction,
            modifier = Modifier.fillMaxWidth(),
            variant = WeftButtonVariant.Secondary,
        )
    }
}

/**
 * The confirmation a step that cannot be undone asks for first.
 *
 * The body says what is lost, the confirm action is Primary and named after the step, and the
 * dismiss action is the quiet one - the same shape the map page uses for removing its provider.
 */
@Composable
public fun DemoDestructiveDialog(
    visible: Boolean,
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    dismissLabel: String = "Cancel",
) {
    WeftDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = {
            WeftButton(text = confirmLabel, onClick = onConfirm)
        },
        dismissButton = {
            WeftButton(
                text = dismissLabel,
                onClick = onDismissRequest,
                variant = WeftButtonVariant.Text,
            )
        },
    )
}

@Preview
@Composable
private fun DemoControlsPreview() {
    DemoPreview {
        var choice by remember { mutableStateOf("Medium") }
        var name by remember { mutableStateOf("demo-key") }
        var on by remember { mutableStateOf(true) }
        DemoCard(title = "Shared controls") {
            DemoOptionRow(
                label = "size",
                options = listOf("Small", "Medium", "Large", "Extra large"),
                selected = choice,
                optionLabel = { it },
                onSelect = { choice = it },
            )
            Spacer(Modifier.height(12.dp))
            DemoTextField(
                label = "Key",
                value = name,
                onValueChange = { name = it },
                placeholder = "demo-key",
                error = if (name.isBlank()) "A key is required." else null,
            )
            Spacer(Modifier.height(12.dp))
            DemoSwitchRow(label = "remember this device", checked = on, onCheckedChange = { on = it })
            Spacer(Modifier.height(12.dp))
            DemoEmptyState(
                text = "Nothing here yet.",
                actionLabel = "Load it",
                onAction = {},
            )
        }
    }
}

@Preview
@Composable
private fun DemoDestructiveDialogPreview() {
    DemoPreview {
        DemoCard(title = "Confirmation") {
            DemoDestructiveDialog(
                visible = true,
                title = "Clear every stored value?",
                text = "Every key is removed from the store. This cannot be undone.",
                confirmLabel = "Clear all",
                onConfirm = {},
                onDismissRequest = {},
            )
        }
    }
}
