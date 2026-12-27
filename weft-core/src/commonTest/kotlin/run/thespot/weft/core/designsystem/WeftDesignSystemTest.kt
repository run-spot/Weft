package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import run.thespot.weft.core.DuplicateWeftPluginException
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.WeftPlugin
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Behavior of the design-system capability: one implementation per runtime, and every `Weft*`
 * component delegates to the installed implementation.
 *
 * The tests drive a headless composition instead of a UI toolkit, so they run on every target
 * without Montage, Material, or a display.
 */
class WeftDesignSystemTest {
    @Test
    fun installingTwoDesignSystemsFails() {
        val thrown = assertFailsWith<DuplicateWeftPluginException> {
            Weft {
                install(FirstDesignSystem) { darkTheme = false }
                install(SecondDesignSystem) { darkTheme = true }
            }
        }

        assertEquals(WeftDesignSystem::class, thrown.type)
        assertEquals("FirstDesignSystem", thrown.existingPluginName)
        assertEquals("SecondDesignSystem", thrown.newPluginName)
        assertTrue(thrown.message.orEmpty().contains("only one plugin per plugin type", ignoreCase = true))
    }

    @Test
    fun weftAppProvidesTheInstalledDesignSystemTheme() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = true } }

        var observedId: String? = null
        var observedDark: Boolean? = null
        var observedPrimary: Color? = null
        compose {
            WeftApp(weft) {
                val theme = LocalWeftTheme.current
                observedId = theme.designSystemId
                observedDark = theme.isDark
                observedPrimary = theme.colors.primary
            }
        }

        assertEquals("first", observedId)
        assertEquals(true, observedDark)
        assertEquals(Color.Red, observedPrimary)
    }

    @Test
    fun weftComponentsDelegateToTheInstalledDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.calls = 0

        var textCalls = 0
        compose {
            WeftApp(weft) {
                WeftText(text = "hello", role = WeftTextRole.Headline)
                textCalls = textSink.calls
            }
        }

        assertEquals(1, textCalls)
        assertEquals("hello", textSink.lastText)
        assertEquals(WeftTextRole.Headline, textSink.lastRole)
    }

    @Test
    fun iconButtonForwardsTheVectorLabelStateAndGlassRequest() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        var taps = 0
        compose {
            WeftApp(weft) {
                WeftIconButton(testNavIcon, "History", { taps++ }, enabled = false, variant = WeftButtonVariant.Glass)
            }
        }
        assertEquals(testNavIcon, textSink.lastIcon)
        assertEquals("History", textSink.lastButtonText)
        assertEquals(false, textSink.lastButtonEnabled)
        assertEquals(WeftButtonVariant.Glass, textSink.lastButtonVariant)
        assertEquals(0, taps)
    }

    @Test
    fun weftButtonPassesItsVariantThroughToTheDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.buttonCalls = 0
        textSink.lastButtonVariant = null

        var clicks = 0
        compose {
            WeftApp(weft) {
                WeftButton(
                    text = "Recenter",
                    variant = WeftButtonVariant.Glass,
                    onClick = { clicks += 1 },
                )
            }
        }

        assertEquals(1, textSink.buttonCalls)
        assertEquals("Recenter", textSink.lastButtonText)
        assertEquals(true, textSink.lastButtonEnabled)
        // A glass button is a request the leaf may decline; the variant itself still reaches it.
        assertEquals(WeftButtonVariant.Glass, textSink.lastButtonVariant)
        textSink.lastButtonOnClick?.invoke()
        assertEquals(1, clicks)
    }

    @Test
    fun themeProviderHonoursTheConfiguredPreference() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        var observedDark: Boolean? = null
        compose {
            WeftApp(weft) {
                observedDark = LocalWeftTheme.current.isDark
            }
        }

        assertEquals(false, observedDark)

        var explicitDark: Boolean? = null
        compose {
            WeftApp(weft) {
                WeftThemeProvider(isDarkTheme = true) {
                    explicitDark = LocalWeftTheme.current.isDark
                }
            }
        }

        assertEquals(true, explicitDark)
    }

    @Test
    fun weftScaffoldDelegatesAndPassesInnerPadding() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        var topPadding: Dp? = null
        var topBarCalls = 0
        var snackbarHostCalls = 0

        compose {
            WeftApp(weft) {
                // A headless composition has no platform configuration, so the caller supplies
                // explicit insets; the default WindowInsets.safeDrawing is a platform value.
                WeftScaffold(
                    topBar = { topBarCalls += 1 },
                    snackbarHost = { snackbarHostCalls += 1 },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { padding ->
                    topPadding = padding.calculateTopPadding()
                }
            }
        }

        assertEquals(8.dp, topPadding)
        assertEquals(1, topBarCalls)
        assertEquals(1, snackbarHostCalls)
    }

    @Test
    fun snackbarStateShowsAndDismisses() {
        val state = WeftSnackbarState()
        assertTrue(state.current == null)

        var actionCalls = 0
        state.show(
            message = "Saved",
            actionLabel = "Undo",
            duration = WeftSnackbarDuration.Long,
            action = { actionCalls += 1 },
        )

        val data = state.current
        assertEquals("Saved", data?.message)
        assertEquals("Undo", data?.actionLabel)
        assertEquals(WeftSnackbarDuration.Long, data?.duration)
        data?.action?.invoke()
        assertEquals(1, actionCalls)

        state.dismiss()
        assertTrue(state.current == null)
    }

    @Test
    fun snackbarActionLabelRequiresAnAction() {
        val state = WeftSnackbarState()
        assertFailsWith<IllegalArgumentException> {
            state.show(message = "Saved", actionLabel = "Undo")
        }
        assertFailsWith<IllegalArgumentException> { state.show(message = " ") }
    }

    @Test
    fun weftSnackbarHostRendersTheCurrentMessage() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val state = WeftSnackbarState()
        state.show(message = "Offline", duration = WeftSnackbarDuration.Indefinite)
        textSink.lastSnackbarMessage = null

        compose {
            WeftApp(weft) {
                WeftSnackbarHost(state)
            }
        }

        assertEquals("Offline", textSink.lastSnackbarMessage)
    }

    @Test
    fun weftDialogAndBottomSheetDelegate() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.dialogCalls = 0
        textSink.bottomSheetCalls = 0

        compose {
            WeftApp(weft) {
                WeftBottomSheet(visible = true, onDismissRequest = {}) {}
                WeftDialog(visible = true, onDismissRequest = {}, title = "Delete?") {}
            }
        }

        assertEquals(1, textSink.bottomSheetCalls)
        assertEquals(1, textSink.dialogCalls)
        assertEquals("Delete?", textSink.lastDialogTitle)
    }

    @Test
    fun weftActionSheetDelegatesItsRowsAndAnchor() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.actionSheetCalls = 0
        val anchor = Rect(left = 12f, top = 24f, right = 60f, bottom = 68f)
        var removed = false

        compose {
            WeftApp(weft) {
                WeftActionSheet(
                    visible = true,
                    onDismissRequest = {},
                    actions = listOf(
                        WeftActionSheetItem("Change provider") {},
                        WeftActionSheetItem("Remove provider", destructive = true, enabled = false) {
                            removed = true
                        },
                    ),
                    cancelLabel = "Cancel",
                    title = "Map provider",
                    message = "One provider at a time.",
                    anchor = anchor,
                )
            }
        }

        assertEquals(1, textSink.actionSheetCalls)
        assertEquals("Map provider", textSink.lastActionSheetTitle)
        assertEquals("One provider at a time.", textSink.lastActionSheetMessage)
        assertEquals("Cancel", textSink.lastActionSheetCancelLabel)
        assertEquals(anchor, textSink.lastActionSheetAnchor)
        val actions = textSink.lastActionSheetActions.orEmpty()
        assertEquals(listOf("Change provider", "Remove provider"), actions.map { it.label })
        assertEquals(listOf(false, true), actions.map { it.destructive })
        assertEquals(listOf(true, false), actions.map { it.enabled })
        // The leaf receives the caller's own handlers: choosing a row is the caller's action, and the
        // sheet does not wrap or replace it.
        actions.last().onClick()
        assertTrue(removed)
    }

    @Test
    fun actionSheetRequiresAnActionAndACancelLabel() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftActionSheet(
                        visible = true,
                        onDismissRequest = {},
                        actions = emptyList(),
                        cancelLabel = "Cancel",
                    )
                }
            }
        }
        assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftActionSheet(
                        visible = true,
                        onDismissRequest = {},
                        actions = listOf(WeftActionSheetItem("Remove") {}),
                        cancelLabel = " ",
                    )
                }
            }
        }
        assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftActionSheet(
                        visible = true,
                        onDismissRequest = {},
                        actions = listOf(WeftActionSheetItem(" ") {}),
                        cancelLabel = "Cancel",
                    )
                }
            }
        }
    }

    @Test
    fun weftAlertDialogDelegatesItsData() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.alertDialogCalls = 0
        var saved = false
        var typed = ""

        compose {
            WeftApp(weft) {
                WeftAlertDialog(
                    visible = true,
                    onDismissRequest = {},
                    title = "Rename this drive",
                    message = "The name is only shown to you.",
                    textFields = listOf(
                        WeftAlertTextField(
                            value = "Untitled",
                            onValueChange = { typed = it },
                            placeholder = "Name",
                        ),
                    ),
                    actions = listOf(
                        WeftAlertAction("Cancel", {}, WeftAlertActionKind.Cancel),
                        WeftAlertAction("Save", { saved = true }, preferred = true),
                    ),
                )
            }
        }

        assertEquals(1, textSink.alertDialogCalls)
        assertEquals("Rename this drive", textSink.lastAlertTitle)
        assertEquals("The name is only shown to you.", textSink.lastAlertMessage)
        assertEquals(listOf("Name"), textSink.lastAlertTextFields?.map { it.placeholder })
        assertEquals(listOf("Untitled"), textSink.lastAlertTextFields?.map { it.value })
        val actions = textSink.lastAlertActions.orEmpty()
        assertEquals(listOf("Cancel", "Save"), actions.map { it.label })
        assertEquals(listOf(WeftAlertActionKind.Cancel, WeftAlertActionKind.Default), actions.map { it.kind })
        assertEquals(listOf(false, true), actions.map { it.preferred })
        // The leaf receives the caller's own handlers: choosing an action is the caller's action, and
        // the alert does not wrap or replace it.
        actions.last().onClick()
        assertTrue(saved)
        textSink.lastAlertTextFields?.last()?.onValueChange?.invoke("Trip")
        assertEquals("Trip", typed)
    }

    @Test
    fun weftConfirmDialogBuildsACancelAndAPreferredConfirmAction() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.alertDialogCalls = 0
        var dismissed = false
        var confirmed = false

        compose {
            WeftApp(weft) {
                WeftConfirmDialog(
                    visible = true,
                    onDismissRequest = { dismissed = true },
                    title = "Remove provider?",
                    confirmLabel = "Remove",
                    onConfirm = { confirmed = true },
                    dismissLabel = "Cancel",
                    text = "The map keeps its place.",
                )
            }
        }

        val actions = textSink.lastAlertActions.orEmpty()
        assertEquals(listOf("Cancel", "Remove"), actions.map { it.label })
        assertEquals(WeftAlertActionKind.Cancel, actions.first().kind)
        assertEquals(true, actions.last().preferred)
        // The cancel action is the wrapper's whole point: it reports the dismissal, because the system
        // alert on iOS has no other way to leave.
        actions.first().onClick()
        assertTrue(dismissed)
        actions.last().onClick()
        assertTrue(confirmed)
    }

    @Test
    fun weftConfirmDialogDropsThePreferenceForADestructiveAction() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        compose {
            WeftApp(weft) {
                WeftConfirmDialog(
                    visible = true,
                    onDismissRequest = {},
                    title = "Delete this drive?",
                    confirmLabel = "Delete",
                    onConfirm = {},
                    dismissLabel = "Cancel",
                    destructive = true,
                )
            }
        }

        val actions = textSink.lastAlertActions.orEmpty()
        assertEquals(WeftAlertActionKind.Destructive, actions.last().kind)
        assertEquals(false, actions.last().preferred)
    }

    @Test
    fun weftTopBarCarriesAMenuToTheDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.topBarCalls = 0
        var renamed = false
        var removed = false
        var back = false

        compose {
            WeftApp(weft) {
                WeftTopBar(
                    title = "Design systems",
                    leading = WeftTopBarItem(
                        icon = testNavIcon,
                        contentDescription = "Back",
                        onClick = { back = true },
                    ),
                    actions = listOf(
                        WeftTopBarItem(
                            icon = testNavIcon,
                            contentDescription = "More",
                            menu = listOf(
                                WeftMenuItem("Rename", onClick = { renamed = true }),
                                WeftMenuItem(
                                    label = "Remove",
                                    onClick = { removed = true },
                                    destructive = true,
                                    enabled = false,
                                ),
                            ),
                        ),
                    ),
                )
            }
        }

        assertEquals(1, textSink.topBarCalls)
        assertEquals("Design systems", textSink.lastTopBarTitle)
        val leading = textSink.lastTopBarLeading
        assertTrue(leading != null)
        leading!!.onClick?.invoke()
        assertTrue(back)
        // The overflow has no action of its own: its menu is the whole control.
        val overflow = textSink.lastTopBarActions.orEmpty().single()
        assertNull(overflow.onClick)
        val rows = overflow.menu.orEmpty()
        assertEquals(listOf("Rename", "Remove"), rows.map { it.label })
        assertEquals(listOf(false, true), rows.map { it.destructive })
        assertEquals(listOf(true, false), rows.map { it.enabled })
        // The leaf receives the caller's own handlers, like every other row Weft hands over.
        rows.first().onClick()
        assertTrue(renamed)
        assertTrue(!removed)
    }

    @Test
    fun weftTopBarCarriesASubtitleToTheDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.topBarCalls = 0
        textSink.slotTopBarCalls = 0
        textSink.lastTopBarSubtitle = null

        compose {
            WeftApp(weft) {
                WeftTopBar(
                    title = "Settings",
                    leading = null,
                    subtitle = "Apple 계정, 구독, 결제",
                )
            }
        }

        // The second line travels in the same call as the items, and only the data bar draws it:
        // a bar with a subtitle never reaches the slot version.
        assertEquals(1, textSink.topBarCalls)
        assertEquals(0, textSink.slotTopBarCalls)
        assertEquals("Apple 계정, 구독, 결제", textSink.lastTopBarSubtitle)
    }

    @Test
    fun weftTopBarWithoutASubtitlePassesNoSecondLine() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.topBarCalls = 0
        textSink.lastTopBarSubtitle = "stale"

        compose {
            WeftApp(weft) {
                WeftTopBar(title = "Design systems", leading = null)
            }
        }

        // The default is the bar a 0.8.x caller already has: no second line, not an empty one.
        assertEquals(1, textSink.topBarCalls)
        assertNull(textSink.lastTopBarSubtitle)
    }

    @Test
    fun weftTopBarRejectsABlankSubtitle() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        // A blank line is not "no subtitle": the bar's height rule reads whether one is there, so
        // the two would draw different bars for the same tree.
        fun rejects(subtitle: String) {
            assertFailsWith<IllegalArgumentException> {
                compose {
                    WeftApp(weft) {
                        WeftTopBar(title = "Settings", leading = null, subtitle = subtitle)
                    }
                }
            }
        }

        rejects("")
        rejects(" ")
    }

    @Test
    fun weftTopBarSlotOverloadKeepsItsTitleOnlyShape() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.slotTopBarCalls = 0
        textSink.topBarCalls = 0

        compose {
            WeftApp(weft) {
                WeftTopBar(title = "Cart") {
                    WeftText("An arbitrary composable in the bar")
                }
            }
        }

        // The slot bar has no subtitle by design: a composable slot cannot cross into the platform's
        // own material, so a screen that needs one composes it, and a screen that needs a second
        // line passes data to the other overload.
        assertEquals(1, textSink.slotTopBarCalls)
        assertEquals(0, textSink.topBarCalls)
    }

    @Test
    fun topBarItemRequiresAnActionOrAMenu() {
        // A control that neither runs something nor opens anything would be a tap that does nothing.
        assertFailsWith<IllegalArgumentException> {
            WeftTopBarItem(icon = testNavIcon, contentDescription = "More")
        }
        // An empty menu is the same dead control with a different way of saying it.
        assertFailsWith<IllegalArgumentException> {
            WeftTopBarItem(icon = testNavIcon, contentDescription = "More", menu = emptyList())
        }
        // A blank row reads as an empty line in the system menu.
        assertFailsWith<IllegalArgumentException> {
            WeftTopBarItem(
                icon = testNavIcon,
                contentDescription = "More",
                menu = listOf(WeftMenuItem(" ", onClick = {})),
            )
        }
    }

    @Test
    fun alertRequiresAWellFormedSetOfActionsAndContent() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        fun rejects(
            actions: List<WeftAlertAction>,
            title: String? = "Title",
            message: String? = null,
        ) {
            assertFailsWith<IllegalArgumentException> {
                compose {
                    WeftApp(weft) {
                        WeftAlertDialog(
                            visible = true,
                            onDismissRequest = {},
                            title = title,
                            message = message,
                            actions = actions,
                        )
                    }
                }
            }
        }

        // No action at all: UIKit refuses to present an alert without one.
        rejects(emptyList())
        // A blank label reads as an empty row.
        rejects(listOf(WeftAlertAction(" ", {})))
        // UIKit keeps at most one cancel action and quietly drops the other.
        rejects(
            listOf(
                WeftAlertAction("Cancel", {}, WeftAlertActionKind.Cancel),
                WeftAlertAction("Later", {}, WeftAlertActionKind.Cancel),
            ),
        )
        // Only one action can be the emphasised one.
        rejects(
            listOf(
                WeftAlertAction("Save", {}, preferred = true),
                WeftAlertAction("Discard", {}, preferred = true),
            ),
        )
        // UIKit emphasises the preferred action instead of the cancel one, so the pair is meaningless.
        rejects(
            listOf(WeftAlertAction("Cancel", {}, WeftAlertActionKind.Cancel, preferred = true)),
        )
        // An alert with no heading and no message is an empty card.
        rejects(listOf(WeftAlertAction("OK", {})), title = null, message = null)
    }

    @Test
    fun readingTheThemeWithoutAProviderFails() {
        val thrown = assertFailsWith<IllegalStateException> {
            compose {
                LocalWeftTheme.current
            }
        }

        assertTrue(thrown.message.orEmpty().contains("Weft theme is not provided"))
    }

    @Test
    fun oneDesignSystemResolvesThroughTheRegistry() {
        val weft = Weft { install(FirstDesignSystem) {} }

        assertEquals("first", weft.get<WeftDesignSystem>().id)
    }

    @Test
    fun weftAnnotatedTextCarriesSpansInlineContentAndLineBreakToTheInstalledDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val amount = buildAnnotatedString {
            append("Total ")
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("12,000") }
            appendInlineContent("badge", "badge")
        }
        val inlineContent = mapOf(
            "badge" to InlineTextContent(
                placeholder = Placeholder(
                    width = 1.em,
                    height = 1.em,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
                children = {},
            ),
        )

        compose {
            WeftApp(weft) {
                WeftAnnotatedText(
                    text = amount,
                    role = WeftTextRole.Title,
                    inlineContent = inlineContent,
                    lineBreak = LineBreak.Paragraph,
                    maxLines = 2,
                )
            }
        }

        assertEquals(amount, textSink.lastAnnotatedText)
        assertEquals(WeftTextRole.Title, textSink.lastAnnotatedRole)
        assertEquals(setOf("badge"), textSink.lastAnnotatedInlineContentKeys)
        assertEquals(LineBreak.Paragraph, textSink.lastAnnotatedLineBreak)
        assertEquals(2, textSink.lastAnnotatedMaxLines)
    }

    @Test
    fun theAmountRoleReachesTheInstalledDesignSystemWithoutMovingTheExistingRoles() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.calls = 0

        compose {
            WeftApp(weft) {
                WeftText(text = "12,000", role = WeftTextRole.Amount)
            }
        }

        assertEquals(1, textSink.calls)
        assertEquals(WeftTextRole.Amount, textSink.lastRole)
        // The six roles that existed before keep their ordinals, so a stored or serialized role
        // value never changes meaning.
        assertEquals(5, WeftTextRole.Caption.ordinal)
        assertEquals(7, WeftTextRole.entries.size)
        assertEquals(WeftTextRole.Amount, WeftTextRole.entries.last())
    }

    @Test
    fun weftTextKeepsItsRoleLineLimitAndOverflow() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.calls = 0

        compose {
            WeftApp(weft) {
                WeftText(
                    text = "hello",
                    role = WeftTextRole.Body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        assertEquals(1, textSink.calls)
        assertEquals(WeftTextRole.Body, textSink.lastRole)
        assertEquals(2, textSink.lastMaxLines)
        assertEquals(TextOverflow.Ellipsis, textSink.lastOverflow)
    }

    @Test
    fun weftListItemCarriesItsTextSlotsDecorationsAndClick() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.listItemCalls = 0
        var clicks = 0

        compose {
            WeftApp(weft) {
                WeftListItem(
                    headline = "Delivery address",
                    supporting = "110 Sejong-daero, Jung-gu, Seoul",
                    leading = {},
                    trailing = {},
                    showsChevron = true,
                    onClick = { clicks += 1 },
                )
            }
        }

        assertEquals(1, textSink.listItemCalls)
        assertEquals("Delivery address", textSink.lastListItemHeadline)
        assertEquals("110 Sejong-daero, Jung-gu, Seoul", textSink.lastListItemSupporting)
        assertEquals(true, textSink.lastListItemHasLeading)
        assertEquals(true, textSink.lastListItemHasTrailing)
        assertEquals(true, textSink.lastListItemShowsChevron)
        assertEquals(false, textSink.lastListItemDivider)
        textSink.lastListItemOnClick?.invoke()
        assertEquals(1, clicks)
    }

    @Test
    fun aListRowWithoutAnActionStaysStaticAndKeepsItsDecorations() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.listItemCalls = 0

        compose {
            WeftApp(weft) {
                WeftListItem(headline = "Version", supporting = "0.4.4", showsChevron = true, divider = true)
            }
        }

        assertEquals(1, textSink.listItemCalls)
        assertEquals("Version", textSink.lastListItemHeadline)
        assertEquals(true, textSink.lastListItemShowsChevron)
        assertEquals(true, textSink.lastListItemDivider)
        assertEquals(false, textSink.lastListItemHasLeading)
        assertEquals(false, textSink.lastListItemHasTrailing)
        assertNull(textSink.lastListItemOnClick)
    }

    @Test
    fun aChipCarriesItsSelectionEnabledStateAndClick() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.chipCalls = 0
        var clicks = 0

        compose {
            WeftApp(weft) {
                WeftChip(label = "Nearby", selected = true, onClick = { clicks += 1 })
            }
        }

        assertEquals(1, textSink.chipCalls)
        assertEquals("Nearby", textSink.lastChipLabel)
        assertEquals(true, textSink.lastChipSelected)
        assertEquals(true, textSink.lastChipEnabled)
        textSink.lastChipOnClick?.invoke()
        assertEquals(1, clicks)

        compose {
            WeftApp(weft) {
                WeftChip(label = "Nearby", selected = false, onClick = {}, enabled = false)
            }
        }

        assertEquals(2, textSink.chipCalls)
        assertEquals(false, textSink.lastChipSelected)
        assertEquals(false, textSink.lastChipEnabled)
    }

    @Test
    fun weftSkeletonDelegatesOnceToTheInstalledDesignSystem() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.skeletonCalls = 0

        compose {
            WeftApp(weft) {
                WeftSkeleton()
            }
        }

        assertEquals(1, textSink.skeletonCalls)
    }

    @Test
    fun weftSliderCarriesItsValueRangeAndReportsEveryMove() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.sliderCalls = 0
        var reported: Float? = null

        compose {
            WeftApp(weft) {
                WeftSlider(
                    value = 250f,
                    onValueChange = { reported = it },
                    valueRange = 100f..500f,
                )
            }
        }

        assertEquals(1, textSink.sliderCalls)
        assertEquals(250f, textSink.lastSliderValue)
        assertEquals(100f..500f, textSink.lastSliderValueRange)
        assertEquals(true, textSink.lastSliderEnabled)
        textSink.lastSliderOnValueChange?.invoke(400f)
        assertEquals(400f, reported)
    }

    @Test
    fun aSliderPinsAValueOutsideItsRangeToTheNearestEnd() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        compose {
            WeftApp(weft) {
                WeftSlider(value = 20f, onValueChange = {}, valueRange = 100f..500f)
            }
        }
        assertEquals(100f, textSink.lastSliderValue)

        compose {
            WeftApp(weft) {
                WeftSlider(value = 900f, onValueChange = {}, valueRange = 100f..500f)
            }
        }
        assertEquals(500f, textSink.lastSliderValue)

        compose {
            WeftApp(weft) {
                WeftSlider(value = Float.NaN, onValueChange = {}, valueRange = 100f..500f)
            }
        }
        assertEquals(100f, textSink.lastSliderValue)
    }

    @Test
    fun aSliderWithAnEmptyOrReversedRangeFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        val empty = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSlider(value = 5f, onValueChange = {}, valueRange = 5f..5f)
                }
            }
        }
        val reversed = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSlider(value = 5f, onValueChange = {}, valueRange = 9f..1f)
                }
            }
        }

        assertTrue(empty.message.orEmpty().contains("valueRange"))
        assertTrue(reversed.message.orEmpty().contains("valueRange"))
    }

    @Test
    fun aStateViewCarriesBothTextsAndBothActions() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.stateViewCalls = 0
        var primaryCalls = 0
        var secondaryCalls = 0

        compose {
            WeftApp(weft) {
                WeftStateView(
                    title = "Nothing here yet",
                    body = "Saved places appear here after you save one.",
                    actionLabel = "Find a place",
                    onAction = { primaryCalls += 1 },
                    secondaryActionLabel = "Import",
                    onSecondaryAction = { secondaryCalls += 1 },
                )
            }
        }

        assertEquals(1, textSink.stateViewCalls)
        assertEquals("Nothing here yet", textSink.lastStateViewTitle)
        assertEquals("Saved places appear here after you save one.", textSink.lastStateViewBody)
        assertEquals("Find a place", textSink.lastStateViewActionLabel)
        assertEquals("Import", textSink.lastStateViewSecondaryActionLabel)
        textSink.lastStateViewOnAction?.invoke()
        textSink.lastStateViewOnSecondaryAction?.invoke()
        assertEquals(1, primaryCalls)
        assertEquals(1, secondaryCalls)
    }

    @Test
    fun weftStateViewWithAnIconDelegatesToTheIconOverload() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.stateViewIconCalls = 0
        textSink.stateViewCalls = 0
        textSink.lastStateViewIcon = null

        compose {
            WeftApp(weft) {
                WeftStateView(
                    title = "No trips yet",
                    body = "Recorded drives appear here.",
                    icon = testNavIcon,
                    actionLabel = "Record one",
                )
            }
        }

        assertEquals(1, textSink.stateViewIconCalls)
        assertEquals(1, textSink.stateViewCalls)
        assertEquals(testNavIcon, textSink.lastStateViewIcon)
        assertEquals("No trips yet", textSink.lastStateViewTitle)
    }

    @Test
    fun reduceMotionComesFromTheDesignSystemConfig() {
        val weft = Weft { install(FirstDesignSystem) { reduceMotion = true } }

        val designSystem = weft.get<WeftDesignSystem>()

        assertTrue(designSystem.reduceMotion)
        assertEquals("first", designSystem.id)
    }

    @Test
    fun aBottomNavigationCarriesItsItemsTheSelectionAndTheTapIndex() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.bottomNavigationCalls = 0
        var tapped: Int? = null
        val items = listOf(
            WeftNavItem(label = "Home", icon = testNavIcon),
            WeftNavItem(label = "Orders", icon = testNavIcon),
            WeftNavItem(label = "My", icon = testNavIcon, enabled = false),
        )

        compose {
            WeftApp(weft) {
                WeftBottomNavigation(items = items, selectedIndex = 1, onSelect = { tapped = it })
            }
        }

        assertEquals(1, textSink.bottomNavigationCalls)
        assertEquals(items, textSink.lastBottomNavigationItems)
        assertEquals(listOf("Home", "Orders", "My"), textSink.lastBottomNavigationItems?.map { it.label })
        assertEquals(false, textSink.lastBottomNavigationItems?.last()?.enabled)
        assertEquals(1, textSink.lastBottomNavigationSelectedIndex)
        textSink.lastBottomNavigationOnSelect?.invoke(2)
        assertEquals(2, tapped)
    }

    @Test
    fun aBottomNavigationCarriesEachItemsBadgeToTheBar() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val items = listOf(
            WeftNavItem(label = "Home", icon = testNavIcon),
            WeftNavItem(label = "Orders", icon = testNavIcon, badge = "99+"),
        )

        compose {
            WeftApp(weft) {
                WeftBottomNavigation(items = items, selectedIndex = 1, onSelect = {})
            }
        }

        val passed = textSink.lastBottomNavigationItems
        assertEquals(null, passed?.first()?.badge)
        assertEquals("99+", passed?.last()?.badge)
    }

    @Test
    fun aBottomNavigationReportsTheFirstAndLastIndexUnchanged() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val items = listOf(
            WeftNavItem(label = "Home", icon = testNavIcon),
            WeftNavItem(label = "Search", icon = testNavIcon),
            WeftNavItem(label = "Orders", icon = testNavIcon),
            WeftNavItem(label = "Saved", icon = testNavIcon),
            WeftNavItem(label = "My", icon = testNavIcon),
        )
        val tapped = mutableListOf<Int>()

        compose {
            WeftApp(weft) {
                WeftBottomNavigation(items = items, selectedIndex = 0, onSelect = { tapped += it })
            }
        }

        assertEquals(0, textSink.lastBottomNavigationSelectedIndex)
        textSink.lastBottomNavigationOnSelect?.invoke(0)
        textSink.lastBottomNavigationOnSelect?.invoke(4)
        assertEquals(listOf(0, 4), tapped)
    }

    @Test
    fun aBottomNavigationWithOneItemFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        val thrown = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftBottomNavigation(
                        items = listOf(WeftNavItem(label = "Home", icon = testNavIcon)),
                        selectedIndex = 0,
                        onSelect = {},
                    )
                }
            }
        }

        assertTrue(thrown.message.orEmpty().contains("two to five"))
    }

    @Test
    fun aBottomNavigationWithSixItemsFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val items = List(6) { WeftNavItem(label = "Tab $it", icon = testNavIcon) }

        val thrown = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftBottomNavigation(items = items, selectedIndex = 0, onSelect = {})
                }
            }
        }

        assertTrue(thrown.message.orEmpty().contains("two to five"))
    }

    @Test
    fun aBottomNavigationSelectionOutsideTheItemsFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val items = listOf(
            WeftNavItem(label = "Home", icon = testNavIcon),
            WeftNavItem(label = "My", icon = testNavIcon),
        )

        val belowZero = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftBottomNavigation(items = items, selectedIndex = -1, onSelect = {})
                }
            }
        }
        val atSize = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftBottomNavigation(items = items, selectedIndex = 2, onSelect = {})
                }
            }
        }

        assertTrue(belowZero.message.orEmpty().contains("selectedIndex -1"))
        assertTrue(atSize.message.orEmpty().contains("selectedIndex 2"))
    }

    @Test
    fun aSegmentedControlCarriesItsOptionsTheSelectionAndTheTapIndex() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        textSink.segmentedControlCalls = 0
        var tapped: Int? = null
        val options = listOf("Today", "Week", "Month")

        compose {
            WeftApp(weft) {
                WeftSegmentedControl(
                    options = options,
                    selectedIndex = 1,
                    onSelect = { tapped = it },
                )
            }
        }

        assertEquals(1, textSink.segmentedControlCalls)
        assertEquals(options, textSink.lastSegmentedControlOptions)
        assertEquals(1, textSink.lastSegmentedControlSelectedIndex)
        assertEquals(true, textSink.lastSegmentedControlEnabled)
        textSink.lastSegmentedControlOnSelect?.invoke(2)
        assertEquals(2, tapped)
    }

    @Test
    fun aSegmentedControlCarriesItsDisabledState() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        compose {
            WeftApp(weft) {
                WeftSegmentedControl(
                    options = listOf("Today", "Week"),
                    selectedIndex = 0,
                    onSelect = {},
                    enabled = false,
                )
            }
        }

        assertEquals(false, textSink.lastSegmentedControlEnabled)
    }

    @Test
    fun aSegmentedControlWithOneOptionFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        val thrown = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSegmentedControl(options = listOf("Today"), selectedIndex = 0, onSelect = {})
                }
            }
        }

        assertTrue(thrown.message.orEmpty().contains("two to five"))
    }

    @Test
    fun aSegmentedControlWithSixOptionsFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val options = List(6) { index -> "Option $index" }

        val thrown = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSegmentedControl(options = options, selectedIndex = 0, onSelect = {})
                }
            }
        }

        assertTrue(thrown.message.orEmpty().contains("two to five"))
    }

    @Test
    fun aSegmentedControlWithABlankTitleFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }

        val thrown = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSegmentedControl(
                        options = listOf("Today", " "),
                        selectedIndex = 0,
                        onSelect = {},
                    )
                }
            }
        }

        assertTrue(thrown.message.orEmpty().contains("blank"))
    }

    @Test
    fun aSegmentedControlSelectionOutsideTheOptionsFails() {
        val weft = Weft { install(FirstDesignSystem) { darkTheme = false } }
        val options = listOf("Today", "Week")

        val belowZero = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSegmentedControl(options = options, selectedIndex = -1, onSelect = {})
                }
            }
        }
        val atSize = assertFailsWith<IllegalArgumentException> {
            compose {
                WeftApp(weft) {
                    WeftSegmentedControl(options = options, selectedIndex = 2, onSelect = {})
                }
            }
        }

        assertTrue(belowZero.message.orEmpty().contains("selectedIndex -1"))
        assertTrue(atSize.message.orEmpty().contains("selectedIndex 2"))
    }
}

/** A 24 dp triangle: the contract takes any [ImageVector], and the test needs a shape of its own. */
private val testNavIcon: ImageVector = ImageVector.Builder(
    name = "weft.test.nav",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(4f, 20f)
        lineTo(12f, 4f)
        lineTo(20f, 20f)
        close()
    }
}.build()

internal object FirstDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class
    override val pluginName: String = "FirstDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem =
        FakeDesignSystem(id = "first", config = WeftDesignSystemConfig().apply(block))

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit
}

private object SecondDesignSystem : WeftPlugin<WeftDesignSystemConfig, WeftDesignSystem> {
    override val type: KClass<WeftDesignSystem> = WeftDesignSystem::class
    override val pluginName: String = "SecondDesignSystem"

    override fun prepare(block: WeftDesignSystemConfig.() -> Unit): WeftDesignSystem =
        FakeDesignSystem(id = "second", config = WeftDesignSystemConfig().apply(block))

    override fun install(plugin: WeftDesignSystem, scope: Weft): Unit = Unit
}

/**
 * The column scope a headless composition can hand sheet content.
 *
 * `Column` itself would emit a layout node, which needs a UI toolkit; the retention tests only need
 * the content to be composed and removed, so they use a scope that never places anything.
 */
internal object HeadlessColumnScope : ColumnScope {
    // Nothing is placed and nothing is weighted: the content only needs the receiver the contract
    // promises, so both alignment helpers hand the modifier back untouched.
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier = this

    override fun Modifier.align(alignment: Alignment.Horizontal): Modifier = this

    override fun Modifier.alignBy(alignmentLine: VerticalAlignmentLine): Modifier = this

    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier = this
}

/** Shared recorder so the composition can assert which implementation received the call. */
private class RecordingTextSink {
    var calls: Int = 0
    var lastText: String? = null
    var lastRole: WeftTextRole? = null
    var lastMaxLines: Int? = null
    var lastOverflow: TextOverflow? = null
    var lastAnnotatedText: AnnotatedString? = null
    var lastAnnotatedRole: WeftTextRole? = null
    var lastAnnotatedInlineContentKeys: Set<String> = emptySet()
    var lastAnnotatedLineBreak: LineBreak? = null
    var lastAnnotatedMaxLines: Int? = null
    var lastSnackbarMessage: String? = null
    var dialogCalls: Int = 0
    var lastDialogTitle: String? = null
    var bottomSheetCalls: Int = 0
    var alertDialogCalls: Int = 0
    var lastAlertTitle: String? = null
    var lastAlertMessage: String? = null
    var lastAlertTextFields: List<WeftAlertTextField>? = null
    var lastAlertActions: List<WeftAlertAction>? = null
    var actionSheetCalls: Int = 0
    var lastActionSheetTitle: String? = null
    var lastActionSheetMessage: String? = null
    var lastActionSheetActions: List<WeftActionSheetItem>? = null
    var lastActionSheetCancelLabel: String? = null
    var lastActionSheetAnchor: Rect? = null
    var topBarCalls: Int = 0
    var slotTopBarCalls: Int = 0
    var lastTopBarTitle: String? = null
    var lastTopBarLeading: WeftTopBarItem? = null
    var lastTopBarActions: List<WeftTopBarItem>? = null
    var lastTopBarSubtitle: String? = null
    var listItemCalls: Int = 0
    var lastListItemHeadline: String? = null
    var lastListItemSupporting: String? = null
    var lastListItemHasLeading: Boolean = false
    var lastListItemHasTrailing: Boolean = false
    var lastListItemShowsChevron: Boolean = false
    var lastListItemDivider: Boolean = false
    var lastListItemOnClick: (() -> Unit)? = null
    var chipCalls: Int = 0
    var lastChipLabel: String? = null
    var lastChipSelected: Boolean = false
    var lastChipEnabled: Boolean = false
    var lastChipOnClick: (() -> Unit)? = null
    var skeletonCalls: Int = 0
    var loadingOverlayCalls: Int = 0
    var lastLoadingOverlayProgress: Float? = null
    var lastLoadingOverlayMessage: String? = null
    var stateViewCalls: Int = 0
    var stateViewIconCalls: Int = 0
    var lastStateViewIcon: ImageVector? = null
    var lastStateViewTitle: String? = null
    var lastStateViewBody: String? = null
    var lastStateViewActionLabel: String? = null
    var lastStateViewSecondaryActionLabel: String? = null
    var lastStateViewOnAction: (() -> Unit)? = null
    var lastStateViewOnSecondaryAction: (() -> Unit)? = null
    var bottomNavigationCalls: Int = 0
    var lastBottomNavigationItems: List<WeftNavItem>? = null
    var lastBottomNavigationSelectedIndex: Int? = null
    var lastBottomNavigationOnSelect: ((Int) -> Unit)? = null
    var segmentedControlCalls: Int = 0
    var lastSegmentedControlOptions: List<String>? = null
    var lastSegmentedControlSelectedIndex: Int? = null
    var lastSegmentedControlOnSelect: ((Int) -> Unit)? = null
    var lastSegmentedControlEnabled: Boolean? = null
    var buttonCalls: Int = 0
    var lastButtonText: String? = null
    var lastButtonEnabled: Boolean? = null
    var lastIcon: ImageVector? = null
    var lastButtonVariant: WeftButtonVariant? = null
    var lastButtonOnClick: (() -> Unit)? = null
    var sliderCalls: Int = 0
    var lastSliderValue: Float? = null
    var lastSliderValueRange: ClosedFloatingPointRange<Float>? = null
    var lastSliderEnabled: Boolean? = null
    var lastSliderOnValueChange: ((Float) -> Unit)? = null
}

private val textSink: RecordingTextSink = RecordingTextSink()

internal class FakeDesignSystem(
    override val id: String,
    config: WeftDesignSystemConfig,
) : WeftDesignSystem {
    override val displayName: String = id
    override val preferredDarkTheme: Boolean? = config.darkTheme
    override val reduceMotion: Boolean = config.reduceMotion

    @Composable
    override fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        content()
    }

    @Composable
    override fun theme(isDarkTheme: Boolean): WeftTheme = FakeTheme(id, isDarkTheme)

    @Composable
    override fun scaffold(
        modifier: Modifier,
        topBar: (@Composable () -> Unit)?,
        bottomBar: (@Composable () -> Unit)?,
        snackbarHost: (@Composable () -> Unit)?,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        topBar?.invoke()
        snackbarHost?.invoke()
        content(PaddingValues(8.dp))
    }

    @Composable
    override fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        textSink.bottomSheetCalls += 1
        // A real leaf returns nothing while the sheet is closed and draws the content while it is
        // open; the state-retention tests depend on that, because a closed sheet leaving the
        // composition is exactly what used to clear it. The content is composed under the column
        // scope the contract hands it, without a layout node: a headless test has no display to place
        // one, and placing one is not what these tests are about.
        if (!visible) return
        with(HeadlessColumnScope) { content() }
    }

    @Composable
    override fun actionSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        actions: List<WeftActionSheetItem>,
        cancelLabel: String,
        anchor: Rect?,
        modifier: Modifier,
    ) {
        textSink.actionSheetCalls += 1
        textSink.lastActionSheetTitle = title
        textSink.lastActionSheetMessage = message
        textSink.lastActionSheetActions = actions
        textSink.lastActionSheetCancelLabel = cancelLabel
        textSink.lastActionSheetAnchor = anchor
    }

    @Composable
    override fun alertDialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        textFields: List<WeftAlertTextField>,
        actions: List<WeftAlertAction>,
        modifier: Modifier,
    ) {
        textSink.alertDialogCalls += 1
        textSink.lastAlertTitle = title
        textSink.lastAlertMessage = message
        textSink.lastAlertTextFields = textFields
        textSink.lastAlertActions = actions
    }

    @Composable
    override fun dialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String,
        text: String?,
        confirmButton: (@Composable () -> Unit)?,
        dismissButton: (@Composable () -> Unit)?,
        content: (@Composable ColumnScope.() -> Unit)?,
        modifier: Modifier,
    ) {
        textSink.dialogCalls += 1
        textSink.lastDialogTitle = title
    }

    @Composable
    override fun snackbar(
        data: WeftSnackbarData,
        onDismiss: () -> Unit,
        modifier: Modifier,
    ) {
        textSink.lastSnackbarMessage = data.message
    }

    @Composable
    override fun text(
        text: String,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
    ) {
        textSink.calls += 1
        textSink.lastText = text
        textSink.lastRole = role
        textSink.lastMaxLines = maxLines
        textSink.lastOverflow = overflow
    }

    @Composable
    override fun annotatedText(
        text: AnnotatedString,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        inlineContent: Map<String, InlineTextContent>,
        lineBreak: LineBreak,
    ) {
        textSink.lastAnnotatedText = text
        textSink.lastAnnotatedRole = role
        textSink.lastAnnotatedInlineContentKeys = inlineContent.keys
        textSink.lastAnnotatedLineBreak = lineBreak
        textSink.lastAnnotatedMaxLines = maxLines
    }

    @Composable
    override fun listItem(
        headline: String,
        modifier: Modifier,
        supporting: String?,
        leading: (@Composable () -> Unit)?,
        trailing: (@Composable () -> Unit)?,
        showsChevron: Boolean,
        divider: Boolean,
        onClick: (() -> Unit)?,
    ) {
        textSink.listItemCalls += 1
        textSink.lastListItemHeadline = headline
        textSink.lastListItemSupporting = supporting
        textSink.lastListItemHasLeading = leading != null
        textSink.lastListItemHasTrailing = trailing != null
        textSink.lastListItemShowsChevron = showsChevron
        textSink.lastListItemDivider = divider
        textSink.lastListItemOnClick = onClick
    }

    @Composable
    override fun chip(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        textSink.chipCalls += 1
        textSink.lastChipLabel = label
        textSink.lastChipSelected = selected
        textSink.lastChipEnabled = enabled
        textSink.lastChipOnClick = onClick
    }

    @Composable
    override fun skeleton(modifier: Modifier) {
        textSink.skeletonCalls += 1
    }

    @Composable
    override fun stateView(
        title: String,
        body: String?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    ) {
        textSink.stateViewCalls += 1
        textSink.lastStateViewTitle = title
        textSink.lastStateViewBody = body
        textSink.lastStateViewActionLabel = actionLabel
        textSink.lastStateViewSecondaryActionLabel = secondaryActionLabel
        textSink.lastStateViewOnAction = onAction
        textSink.lastStateViewOnSecondaryAction = onSecondaryAction
    }

    @Composable
    override fun stateView(
        title: String,
        body: String?,
        icon: ImageVector?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    ) {
        textSink.stateViewIconCalls += 1
        textSink.lastStateViewIcon = icon
        // The mark is the only difference between the two state views, so the plain overload
        // records the rest and the tests assert on one place.
        stateView(title, body, actionLabel, onAction, secondaryActionLabel, onSecondaryAction, modifier)
    }

    @Composable
    override fun loadingOverlay(progress: Float?, message: String?, modifier: Modifier) {
        textSink.loadingOverlayCalls += 1
        textSink.lastLoadingOverlayProgress = progress
        textSink.lastLoadingOverlayMessage = message
    }

    @Composable
    override fun bottomNavigation(
        items: List<WeftNavItem>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
    ) {
        textSink.bottomNavigationCalls += 1
        textSink.lastBottomNavigationItems = items
        textSink.lastBottomNavigationSelectedIndex = selectedIndex
        textSink.lastBottomNavigationOnSelect = onSelect
    }

    @Composable
    override fun segmentedControl(
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        textSink.segmentedControlCalls += 1
        textSink.lastSegmentedControlOptions = options
        textSink.lastSegmentedControlSelectedIndex = selectedIndex
        textSink.lastSegmentedControlOnSelect = onSelect
        textSink.lastSegmentedControlEnabled = enabled
    }

    @Composable
    override fun iconButton(
        icon: ImageVector,
        contentDescription: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ) {
        textSink.lastIcon = icon
        button(contentDescription, onClick, modifier, enabled, variant)
    }

    @Composable
    override fun button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    ) {
        textSink.buttonCalls += 1
        textSink.lastButtonText = text
        textSink.lastButtonEnabled = enabled
        textSink.lastButtonVariant = variant
        textSink.lastButtonOnClick = onClick
    }

    @Composable
    override fun textField(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier,
        placeholder: String,
        enabled: Boolean,
        singleLine: Boolean,
    ): Unit = Unit

    @Composable
    override fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    ): Unit = Unit

    @Composable
    override fun slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        valueRange: ClosedFloatingPointRange<Float>,
        modifier: Modifier,
        enabled: Boolean,
    ) {
        textSink.sliderCalls += 1
        textSink.lastSliderValue = value
        textSink.lastSliderValueRange = valueRange
        textSink.lastSliderEnabled = enabled
        textSink.lastSliderOnValueChange = onValueChange
    }

    @Composable
    override fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    ): Unit = Unit

    @Composable
    override fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    ) {
        textSink.slotTopBarCalls += 1
    }

    @Composable
    override fun topBar(
        title: String,
        leading: WeftTopBarItem?,
        actions: List<WeftTopBarItem>,
        subtitle: String?,
        modifier: Modifier,
    ) {
        textSink.topBarCalls += 1
        textSink.lastTopBarTitle = title
        textSink.lastTopBarLeading = leading
        textSink.lastTopBarActions = actions
        textSink.lastTopBarSubtitle = subtitle
    }

    @Composable
    override fun divider(modifier: Modifier): Unit = Unit

    @Composable
    override fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    ): Unit = Unit
}

private class FakeTheme(
    override val designSystemId: String,
    override val isDark: Boolean,
) : WeftTheme {
    override val colors: WeftColors = WeftColors(
        primary = Color.Red,
        onPrimary = Color.White,
        secondary = Color.Blue,
        onSecondary = Color.White,
        background = Color.White,
        onBackground = Color.Black,
        surface = Color.White,
        onSurface = Color.Black,
        surfaceVariant = Color.LightGray,
        onSurfaceVariant = Color.DarkGray,
        outline = Color.Gray,
        error = Color.Red,
        onError = Color.White,
        success = Color.Green,
        onSuccess = Color.White,
        disabledContainer = Color.LightGray,
        onDisabled = Color.Gray,
    )

    override val typography: WeftTypography = WeftTypography(
        display = TextStyle.Default,
        headline = TextStyle.Default,
        title = TextStyle.Default,
        body = TextStyle.Default,
        label = TextStyle.Default,
        caption = TextStyle.Default,
    )

    override val spacing: WeftSpacing = WeftSpacing()

    override val shapes: WeftShapes = WeftShapes(
        small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        pill = androidx.compose.foundation.shape.CircleShape,
    )
}

/** Runs [content] in a headless composition and disposes it immediately. */
private fun compose(content: @Composable () -> Unit) {
    val recomposer = Recomposer(EmptyCoroutineContext)
    try {
        val composition = Composition(NoOpApplier, recomposer)
        composition.setContent(content)
        composition.dispose()
    } finally {
        recomposer.cancel()
    }
}

/** Discards every change: the tests assert on captured values, not on a rendered tree. */
private object NoOpApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit

    override fun insertBottomUp(index: Int, instance: Unit) = Unit

    override fun remove(index: Int, count: Int) = Unit

    override fun move(from: Int, to: Int, count: Int) = Unit

    override fun onClear() = Unit
}
