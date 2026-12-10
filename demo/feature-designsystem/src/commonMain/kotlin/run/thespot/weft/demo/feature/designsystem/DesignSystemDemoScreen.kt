package run.thespot.weft.demo.feature.designsystem

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftActionSheet
import run.thespot.weft.core.designsystem.WeftActionSheetItem
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertActionKind
import run.thespot.weft.core.designsystem.WeftAlertDialog
import run.thespot.weft.core.designsystem.WeftAlertTextField
import run.thespot.weft.core.designsystem.WeftAnnotatedText
import run.thespot.weft.core.designsystem.WeftBottomNavigation
import run.thespot.weft.core.designsystem.WeftBottomSheet
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftChip
import run.thespot.weft.core.designsystem.WeftConfirmDialog
import run.thespot.weft.core.designsystem.WeftDesignSystem
import run.thespot.weft.core.designsystem.WeftDialog
import run.thespot.weft.core.designsystem.WeftDivider
import run.thespot.weft.core.designsystem.WeftListItem
import run.thespot.weft.core.designsystem.WeftMenuItem
import run.thespot.weft.core.designsystem.WeftNavItem
import run.thespot.weft.core.designsystem.WeftPersistentSheet
import run.thespot.weft.core.designsystem.WeftSegmentedControl
import run.thespot.weft.core.designsystem.WeftSkeleton
import run.thespot.weft.core.designsystem.WeftSlider
import run.thespot.weft.core.designsystem.WeftStateView
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftSwitch
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBarItem
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoDesignSystem
import run.thespot.weft.demo.core.DemoIcons
import run.thespot.weft.demo.core.DemoInset
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPageInset
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSection
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow

/**
 * The design-system tour.
 *
 * The switcher does not restyle this screen alone: the choice goes into [DemoSession], the app
 * rebuilds its Weft runtime with the selected leaf, and `WeftApp` re-applies that system's theme.
 * Every screen in the demo is written against `Weft*` components, so the whole app changes with it.
 *
 * The screen is the one place the demo shows the design system's own components rather than the
 * demo's cards: a list row, a chip, a skeleton, a state view, a persistent sheet and a bar are drawn
 * edge to edge, so their inset, separator, and chevron come from the installed leaf instead of from
 * a card. Everything that is a control of the demo's own (a field, a button, an explanation) stays
 * in [DemoInset] at the page's margin.
 */
@Composable
internal fun DesignSystemDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val designSystem = LocalWeft.current.get<WeftDesignSystem>()
    val theme = LocalWeftTheme.current
    var fieldValue by remember { mutableStateOf("Weft is a KMP app framework") }
    var switchChecked by remember { mutableStateOf(true) }
    // The screen's own number, not a 0..1 fraction: the radius is what the control hands over and
    // what the screen decides how to print, which is the whole of the slider's value contract.
    var radiusMetres by remember { mutableStateOf(1_500f) }
    var sheetVisible by remember { mutableStateOf(false) }
    var dialogVisible by remember { mutableStateOf(false) }
    var alertVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var alertName by remember { mutableStateOf("Nearby cafe") }
    var selectedChip by remember { mutableStateOf(ChipLabels.first()) }
    var bottomTab by remember { mutableStateOf(0) }
    var segmentedIndex by remember { mutableStateOf(1) }
    var sheetExpanded by remember { mutableStateOf(false) }
    val navItems = remember {
        listOf(
            WeftNavItem(label = "Home", icon = DemoIcons.Home),
            WeftNavItem(label = "Search", icon = DemoIcons.Search),
            // A badge says how much is waiting on a destination; the screen owns the string, so a
            // count that would not fit is the caller's "99+" and never the bar's rounding.
            WeftNavItem(label = "My", icon = DemoIcons.Profile, badge = "3"),
        )
    }
    // The action sheet points at the control that opened it: the trigger reports its window
    // rectangle, which is the anchor a system popover needs, and a null anchor means "centred".
    var actionsOpen by remember { mutableStateOf(false) }
    var actionsAnchor by remember { mutableStateOf<Rect?>(null) }
    // One annotated string for the price and its link: the amount is emphasised and keeps tabular
    // figures by the run's own font setting, the unit stays quiet, and the policy is a link rather
    // than a second button.
    val annotatedPrice = remember(theme.colors.primary, theme.colors.onSurfaceVariant) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = theme.colors.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
            ) {
                append("₩12,000")
            }
            withStyle(SpanStyle(color = theme.colors.onSurfaceVariant)) {
                append(" · 3 items · ")
            }
            withLink(LinkAnnotation.Url("https://github.com/run-spot/Weft")) {
                withStyle(SpanStyle(color = theme.colors.primary)) {
                    append("refund policy")
                }
            }
        }
    }

    DemoPage(
        title = "Design systems",
        subtitle = "One Weft runtime installs one design system; the demo rebuilds it on every switch.",
        onBack = onBack,
        // The bar's overflow: one control whose menu holds the commands that apply to this screen.
        // On iOS 26 the glass bar opens it as a system `UIMenu`; every other platform opens the row's
        // own popup, from the same `WeftMenuItem` values.
        topBarActions = listOf(
            WeftTopBarItem(
                icon = DemoIcons.More,
                contentDescription = "More",
                menu = listOf(
                    WeftMenuItem("Open the sheet", onClick = { sheetVisible = true }),
                    WeftMenuItem("Open the dialog", onClick = { dialogVisible = true }),
                    WeftMenuItem(
                        label = "Clear the field",
                        onClick = { fieldValue = "" },
                        destructive = true,
                    ),
                ),
            ),
        ),
        contentInset = 0.dp,
    ) {
        DemoInset {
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
                caption = "The app installs the selected leaf, so the tokens, components and controls below are redrawn by that library.",
            ) {
                DemoDesignSystem.entries.forEach { option ->
                    val active = option == session.designSystem
                    WeftCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            session.selectDesignSystem(option)
                            // The runtime rebuild is all this switch does. The host is not wrapped in
                            // key(weft), so a rebuild that keeps the composition leaves the saved back
                            // stack untouched; if the new theme recreates the host it starts at the
                            // catalog, which keeps the top bar's Back meaningful either way. Resetting
                            // the stack here would be the bug: replaceAll(this page) leaves no route
                            // for Back to return to.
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
        }

        DemoSection(
            title = "Rows · WeftListItem",
            caption = "A row meets the screen edge and keeps its own inset, separator and chevron, " +
                "so a list has one density in every app.",
        ) {
            WeftListItem(
                headline = "Delivery address",
                supporting = "110 Sejong-daero, Jung-gu, Seoul",
                showsChevron = true,
                divider = true,
                onClick = { session.snackbar.show("Address row tapped") },
            )
            WeftListItem(
                headline = "Order 2026-1208-0142",
                supporting = "Two items · arriving today",
                trailing = { DemoPill("In transit", DemoTone.Notice) },
                divider = true,
                onClick = { session.snackbar.show("Order row tapped") },
            )
            WeftListItem(
                headline = "Weekly digest",
                supporting = "Sent on Monday morning",
                trailing = {
                    WeftSwitch(checked = switchChecked, onCheckedChange = { switchChecked = it })
                },
                divider = true,
            )
            WeftListItem(
                headline = "Balance",
                trailing = { WeftText("₩12,400", role = WeftTextRole.Amount) },
            )
        }

        DemoSection(
            title = "Chips · WeftChip",
            caption = "A chip is a choice that stays. The selected state is drawn and announced by the " +
                "component, so the screen passes no colour and no role.",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = DemoPageInset),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChipLabels.forEach { label ->
                    WeftChip(
                        label = label,
                        selected = selectedChip == label,
                        onClick = { selectedChip = label },
                    )
                }
            }
        }

        DemoSection(
            title = "States · WeftSkeleton and WeftStateView",
            caption = "A skeleton holds the shape of content that is loading; a state view says what " +
                "is missing and the way out of it.",
        ) {
            Column(
                modifier = Modifier.padding(horizontal = DemoPageInset),
            ) {
                WeftSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                )
                Spacer(Modifier.height(8.dp))
                WeftSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                )
                Spacer(Modifier.height(18.dp))
                WeftStateView(
                    title = "No saved places",
                    body = "Saved places appear here after you save one. The explanation is cut after " +
                        "two lines by the component.",
                    actionLabel = "Find a place",
                    onAction = { session.snackbar.show("Find a place tapped") },
                    secondaryActionLabel = "Clear filters",
                    onSecondaryAction = { session.snackbar.show("Filters cleared") },
                )
            }
        }

        DemoSection(
            title = "Amount · WeftTextRole.Amount",
            caption = "Tabular figures keep a column of numbers on one edge, so a value that ticks " +
                "does not shuffle the text beside it.",
        ) {
            Column(modifier = Modifier.padding(horizontal = DemoPageInset)) {
                DemoValueRow("Starter", "₩1,200", amount = true)
                Spacer(Modifier.height(6.dp))
                DemoValueRow("Standard", "₩12,000", amount = true)
                Spacer(Modifier.height(6.dp))
                DemoValueRow("Supporter", "₩2,500", amount = true)
                Spacer(Modifier.height(14.dp))
                WeftAnnotatedText(text = annotatedPrice, role = WeftTextRole.Body)
                Spacer(Modifier.height(6.dp))
                WeftText(
                    text = "One string, three spans: the amount, the count, and a link the text draws " +
                        "itself.",
                    role = WeftTextRole.Caption,
                )
            }
        }

        DemoSection(
            title = "Sheet and bar",
            caption = "A persistent sheet leaves the surface behind it live and moves between two rest " +
                "positions; the bar switches one of two to five destinations. The one control floating " +
                "over that surface is a Glass button: the material is for one or two controls above " +
                "content, never for a bar, a sheet or a list row. It also steps aside when the sheet " +
                "grows, as Apple's own map removes its floating buttons.",
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                WeftSurface(
                    modifier = Modifier.fillMaxSize(),
                    color = theme.colors.surfaceVariant,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WeftText(
                            text = "The map surface keeps its taps: there is no scrim over it.",
                            role = WeftTextRole.Caption,
                            modifier = Modifier.padding(horizontal = DemoPageInset),
                        )
                    }
                }
                // A floating control over content is the one place the Glass variant belongs. The
                // variant is a request, not a guarantee: Montage asks the platform for its own glass
                // material on iOS 26, and every other platform draws a Secondary button, so this
                // screen is not written against a look. It steps aside while the sheet is expanded,
                // the way Apple's own map removes its floating buttons under a grown sheet.
                if (!sheetExpanded) {
                    WeftButton(
                        text = "Recenter",
                        onClick = { session.snackbar.show("Recenter tapped") },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp),
                        variant = WeftButtonVariant.Glass,
                    )
                }
                WeftPersistentSheet(
                    expanded = sheetExpanded,
                    onExpandedChange = { sheetExpanded = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    WeftText("Nearby places", role = WeftTextRole.Title)
                    Spacer(Modifier.height(4.dp))
                    WeftText(
                        text = "Four places within 500 m. Drag the handle to expand this sheet; the " +
                            "surface behind it still receives taps.",
                        role = WeftTextRole.Caption,
                    )
                    Spacer(Modifier.height(10.dp))
                    WeftButton(
                        text = "Show the list",
                        onClick = { session.snackbar.show("Show the list tapped") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            WeftBottomNavigation(
                items = navItems,
                selectedIndex = bottomTab,
                onSelect = { bottomTab = it },
            )
        }

        DemoSection(
            title = "Alerts · WeftAlertDialog",
            caption = "An alert interrupts for one answer. Montage hands it to the system's " +
                "UIAlertController on iOS, so the material, the Dynamic Type and the VoiceOver order " +
                "are the system's; every other leaf draws the same title, field and actions itself.",
        ) {
            DemoInset {
                DemoCard(
                    title = "Alert with a field",
                    caption = "A title, a message, one field and a preferred Save. An action reads the " +
                        "text the caller already owns, and closes the alert by clearing visible.",
                    details = "WeftAlertDialog takes at most one cancel action and at most one " +
                        "preferred action, and a cancel action cannot be preferred: the system " +
                        "emphasises the preferred one instead, so Return would fire it.",
                ) {
                    WeftButton(
                        text = "Open alert",
                        onClick = { alertVisible = true },
                        modifier = Modifier.fillMaxWidth(),
                        variant = WeftButtonVariant.Secondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    WeftText("field value = $alertName", role = WeftTextRole.Caption)
                }
                DemoCard(
                    title = "Confirm alert · WeftConfirmDialog",
                    caption = "The two-button shape most screens need: its cancel action reports " +
                        "through onDismissRequest, so a screen that only reads the dismissal hears " +
                        "about it on iOS too, where an alert never closes without an action.",
                    details = "destructive = true draws the confirm action in the error colour and " +
                        "leaves it unpreferred, as the guidelines ask of a delete.",
                ) {
                    WeftButton(
                        text = "Open confirm alert",
                        onClick = { confirmVisible = true },
                        modifier = Modifier.fillMaxWidth(),
                        variant = WeftButtonVariant.Secondary,
                    )
                }
            }
        }

        DemoInset {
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
                Spacer(Modifier.height(6.dp))
                WeftText("₩12,000", role = WeftTextRole.Amount)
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

            DemoCard(
                title = "Slider",
                caption = "One continuous value on a range, with the caller owning it: the control takes " +
                    "the numbers themselves rather than labels, so a screen rounds, snaps, or formats " +
                    "whatever it reads back.",
                details = "A value outside the range is drawn at the nearest end instead of being " +
                    "rejected (9,999 m asked of a 100-5,000 m slider draws at the end), and an empty or " +
                    "reversed range fails in the contract before any leaf is reached. v1 is continuous: " +
                    "steps are a second shape, because iOS 26 expresses ticks with a type that exists " +
                    "only in that system.",
            ) {
                // A screen's own number: the demo's map radius, printed in metres. The control never
                // formats, so the caption is the caller's rounding and nothing else.
                WeftSlider(
                    value = radiusMetres,
                    onValueChange = { radiusMetres = it },
                    valueRange = RadiusRange,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = "radius = ${radiusMetres.roundToInt()} m · the caller owns the value",
                    role = WeftTextRole.Caption,
                )
                Spacer(Modifier.height(12.dp))
                WeftSlider(
                    value = 2_000f,
                    onValueChange = {},
                    valueRange = RadiusRange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                )
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = "enabled = false · the disabled colour still draws the value it was given",
                    role = WeftTextRole.Caption,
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

            DemoCard(title = "Segmented control") {
                WeftSegmentedControl(
                    options = SegmentedOptions,
                    selectedIndex = segmentedIndex,
                    onSelect = { segmentedIndex = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = "${SegmentedOptions[segmentedIndex]} · the caller owns the selection",
                    role = WeftTextRole.Caption,
                )
                Spacer(Modifier.height(8.dp))
                WeftSegmentedControl(
                    options = SegmentedOptions,
                    selectedIndex = 0,
                    onSelect = {},
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                )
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
                    text = "Open slot dialog",
                    onClick = { dialogVisible = true },
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
                Spacer(Modifier.height(8.dp))
                // The sheet points at the control that opened it. On iOS the system draws it as a
                // popover anchored here; every other platform draws the design system's own sheet
                // from the bottom edge and ignores the rectangle.
                WeftButton(
                    text = "Open action sheet",
                    onClick = { actionsOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { actionsAnchor = it.boundsInWindow() },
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

    // A short list of choices for what is on screen: a title, a sentence and two rows are the whole
    // vocabulary. Choosing a row does not close the sheet by itself - the component reports the
    // choice and the screen decides - so each handler clears `visible` here.
    WeftActionSheet(
        visible = actionsOpen,
        onDismissRequest = { actionsOpen = false },
        title = "Nearby cafe",
        message = "4 places within 500 m.",
        actions = listOf(
            WeftActionSheetItem("Show on map") {
                actionsOpen = false
                session.snackbar.show("Showing the place on the map")
            },
            WeftActionSheetItem("Remove place", destructive = true) {
                actionsOpen = false
                session.snackbar.show("Removed the place")
            },
        ),
        cancelLabel = "Cancel",
        anchor = actionsAnchor,
    )

    WeftDialog(
        visible = dialogVisible,
        onDismissRequest = { dialogVisible = false },
        title = "Dialog · slot actions",
        text = "A modal decision drawn by ${designSystem.displayName}. Its buttons are the caller's " +
            "own composables, so this is the dialog for a decision whose buttons carry more than a " +
            "label.",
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

    // The same decision as data: the alert carries its title, field and actions as values, so Montage
    // hands them to the system's `UIAlertController` on iOS and every other leaf draws them itself.
    WeftAlertDialog(
        visible = alertVisible,
        onDismissRequest = { alertVisible = false },
        title = "Name this place",
        message = "The name is only shown to you.",
        textFields = listOf(
            WeftAlertTextField(
                value = alertName,
                onValueChange = { alertName = it },
                placeholder = "Name",
            ),
        ),
        actions = listOf(
            WeftAlertAction("Cancel", { alertVisible = false }, WeftAlertActionKind.Cancel),
            WeftAlertAction(
                label = "Save",
                onClick = {
                    alertVisible = false
                    session.snackbar.show("Saved as $alertName")
                },
                preferred = true,
            ),
        ),
    )

    // The two-button shape of the same component, with the vocabulary a delete reads in.
    WeftConfirmDialog(
        visible = confirmVisible,
        onDismissRequest = { confirmVisible = false },
        title = "Remove this place?",
        text = "The place leaves the saved list on this device.",
        confirmLabel = "Remove",
        onConfirm = {
            confirmVisible = false
            session.snackbar.show("Place removed")
        },
        dismissLabel = "Cancel",
        destructive = true,
    )
}

/** The chips the gallery toggles between; one choice stays selected, as the contract expects. */
private val ChipLabels = listOf("All", "Open now", "Nearby")

/** The segments the gallery switches between; one choice is always selected. */
private val SegmentedOptions = listOf("Today", "Week", "Month")

/**
 * The range the slider card demonstrates: a search radius, which is the shape a screen uses for a
 * number it cannot list. A range whose start is not zero and whose end is not one is the case the
 * contract's out-of-range rule exists for.
 */
private val RadiusRange = 100f..5_000f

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
            onBack = {},
        )
    }
}
