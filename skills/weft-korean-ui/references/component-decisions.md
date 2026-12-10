# Component decision matrices

Each matrix answers one question with the condition that decides it. Numbers come from the design
systems cited in [sources.md](sources.md); when a value is a default rather than a rule, it says so.

Label examples are English because tracked repository text must be English; a Korean screen uses the
Korean equivalent of the same shape, and the particle examples live in
[korean-text-annotated-string.md](korean-text-annotated-string.md).

## 1. Top bar

### 1.1 Which bar

| Condition | Bar | Height / type |
| --- | --- | --- |
| Root screen, brand-forward, content scrolls under it | Transparent or surface bar, title 1 line, at most 2 actions | 56dp on Montage; the leaf default on Material3 and MIUIX (see 1.6) |
| Root screen, the title *is* the content's first line (feed, dashboard) | Bar holds brand + actions only; title lives in the content column | content `Headline` |
| Deep page, hierarchy | `←` + title + at most 2 actions | as above |
| Modal/full-screen flow | `✕` + title (optional) + one action | as above, no back arrow |
| Sheet | Title inside the sheet header, `✕` at the right, no bar | sheet padding |
| Wizard step | `←` + step title + step counter as caption | as above |

Evidence: SEED splits Root vs Standard top navigation and keeps the title single-line with ellipsis
when actions grow (seed-design.io/llms/components/top-navigation.txt). TDS's `Top` is the
large-title variant: title 28sp, `subtitleTop/subtitleBottom` (paragraph, selector, text button,
badges), `right` slot, and a `lower` slot that can hold two full-width buttons
(tossmini-docs.toss.im/tds-mobile/components/top/llm.txt). Weft's `WeftTopBar` is the 56dp
single-line bar on Montage only, so a large title is composition, not a bar, on every leaf.

### 1.2 Title alignment and weight

| Choice | Use |
| --- | --- |
| Left-aligned | Korean product default, especially with a back arrow; matches TDS `Top` and SEED Standard |
| Centred | Only when there is no back arrow and no left action (iOS-style modal titles, some settings) |

Why: a centred title with a left arrow forces the eye to travel twice and truncates earlier in
Korean (wider glyphs). No Korean reference system in this set centres deep-page titles.

### 1.3 Actions

| Condition | Decision |
| --- | --- |
| One action, word-shaped (Save, Edit, Done, Send) | Text button, right side |
| 1–2 actions, iconic (Search, Alerts, Cart) | Icon buttons, right side |
| 3 actions | Two icons + `⋯` → menu sheet |
| The action is the screen's only CTA | No top-bar action; the CTA is at the bottom |
| Destructive action | Never in the top bar as the sole affordance; behind `⋯` + confirm |

Limits from SEED: icons recommended at most 2 (3 max, may truncate the title), text button 1,
overflow into `Menu Sheet`. TDS `Top.RightButton` is the same slot.

Weft today: that overflow is `WeftTopBarItem(icon, contentDescription, onClick, menu)` — a control
with `menu` alone opens it on a tap, and one with both runs its action on a tap and the menu on a
long press. The rows are `WeftMenuItem`s with an icon, a destructive colour and a check mark, so a
third action is an overflow rather than a third icon, and on the iOS 26 glass bar the system draws
them as a `UIMenu`.

### 1.4 Subtitle, badges, selectors

| Need | Placement |
| --- | --- |
| Account/context line (which account, which card) | Subtitle under the title, `Caption` |
| Status badge (pending approval, expired) | Subtitle line, badge before text |
| Tappable context (region picker, period picker) | Title or subtitle becomes a selector with a chevron-down, never a separate button |
| Progress (2 of 5) | Caption at the bar's right or under the title |

### 1.5 Scroll behaviour

| Content | Bar behaviour |
| --- | --- |
| Page scrolls | Bar stays fixed; no shadow unless the content passes beneath (then a divider or filled background) |
| Transparent bar over an image | Fill the background after ~8dp of scroll; fade the transition, never a hard cut |
| Very long title | Shrink the large title into the bar on scroll, or leave it behind; do not animate word by word |

Weft today: `WeftTopBar` is a fixed surface (`backgroundElevatedNormal`); a transparent bar is a
composition (place the bar in a `Box` over the content) or a policy change.

### 1.6 Height is leaf-specific

Only the Montage leaf fixes the bar at 56dp (`MontageDesignSystem.kt`, `topBar`: `.height(56.dp)`,
`title1Bold`, `maxLines = 1`). The Material3 leaf delegates to `TopAppBar` and the MIUIX leaf to
`MiuixTopAppBar`, so both take their own design system's height and type. A spec that quotes "fixed
56dp" for all three leaves is wrong, and a screen that must match across leaves keeps the title in
the content column.

### 1.7 Search entry: five forms

The search entry belongs to this decision set, not to a separate screen (2026-12-08 store pass, 10
apps, 84 screenshots).

| Form | Seen in | Choose when |
| --- | --- | --- |
| Full-width field (magnifier + placeholder) | Musinsa, Baemin, Shinhan's product list | Search is one of the top two jobs; the first screen can afford the row |
| Field with a voice icon and the user's avatar | Kakao Map | The same field must also say "who is searching" or take voice input |
| Field holding saved-place chips inside it | Kakao T (`home`, `work` chips inside the pill) | The product has two or three destinations that cover most searches |
| Icon only | 29CM, Karrot, KB | Search is occasional; the home must stay content-first |
| No search | Toss | The app's job is a single input or a single record |

A field and a row of banners in the same first viewport is the feed anti-pattern: the user cannot see
what the content is. In Weft the field form is `WeftSurface(shape = pill)` + `WeftTextField`; the icon
form is a `WeftTopBar` action. There is no `WeftSearchField` in the contract (see
[weft-mapping.md](weft-mapping.md)).

## 2. Buttons and CTA placement

### 2.1 Where the primary action lives

| Condition | Placement |
| --- | --- |
| The action applies to the whole screen and needs scrolling to reach | Sticky bottom CTA (`WeftScaffold(bottomBar = …)`) |
| The action applies to one block and the block is visible | In-flow, directly under the block |
| The action is a consequence of a single choice | No CTA; the choice advances |
| The action needs a confirmation of terms | Sticky CTA opens a confirm surface (sheet or dialog) that shows terms |
| The action is unavailable until inputs are valid | Sticky CTA disabled + a caption saying what is missing |

TDS's `BottomCTA` is "always fixed at the bottom so it stays reachable through long scrolls and
keyboard input" (tossmini-docs.toss.im/tds-mobile/components/BottomCTA/check-first/llm.txt); the
`hideOnScroll` prop exists but is off by default — hiding the primary action is the exception.

**What Korean apps ship (2026-12-08 store pass, 84 screenshots of 10 apps).** Five placements
appeared; a bottom fixed full-width CTA bar appeared in none.

| Placement | Seen in | Use when |
| --- | --- | --- |
| Full width inside a card | Banksalad benefit tiles, KB transfer card | The action belongs to one block and that block is the decision |
| Right-aligned pill at the sheet's bottom | Kakao Map route sheet (`start guidance`, `depart`/`arrive`) | The decision happens inside a sheet |
| Floating pill at the screen's bottom right | Karrot (`write a post`) | One create action over a list that keeps its tab bar |
| Pills inside a context card | Kakao T trip card (call a taxi, view the pass) | The action follows the current state |
| Small pill in a row's right slot | Toss (`send`, `details`), Shinhan (`transfer`) | A per-item action repeated down a list |

The absence of the bottom bar is **`unverified_in_store_screenshots`**, not a finding: store
screenshots are cropped above the system bar in 8 of the 10 apps. The sticky bottom CTA therefore
keeps TDS/SEED as its evidence, and a screen may choose any of the five placements with
screen-level evidence behind it.

### 2.2 The inset padding around the bar belongs to the leaf

| Leaf | `scaffold` behaviour | What the app does |
| --- | --- | --- |
| Montage | Applies the top and side insets to its own `Column`; a `bottomBar` sits on the window's bottom edge and the content receives `PaddingValues(bottom = bottom bar height)` (`MontageDesignSystem.kt`, PR #92) | Pad the bar with `Modifier.navigationBarsPadding()` (and `imePadding()` when the bar holds input) unless it is `WeftBottomNavigation`, which draws its own gesture-bar inset; apply the content's bottom padding or the last row hides behind the bar |
| Material3 | `Scaffold` hands `contentWindowInsets` to the content only (`Material3DesignSystem.kt`) | Pad the bar itself: `Modifier.navigationBarsPadding()` and `imePadding()` on the bar container |
| MIUIX | The leaf passes `contentWindowInsets` to `MiuixScaffold` exactly as Material3 passes it to `Scaffold` (`MiuixDesignSystem.kt`); the MIUIX library itself is not vendored here, so whether it pads the bar slots is unverified | Pad the bar as for Material3 — double padding is visible, missing padding is broken — and confirm on a MIUIX build |

The screen-level inset rules are owned by [`../../weft-ui/SKILL.md`](../../weft-ui/SKILL.md); this
skill only records that the recipe differs per leaf, because writing one recipe for all three is the
most common inset bug in this repository.

### 2.3 One or two buttons

| Condition | Layout |
| --- | --- |
| One action | Full-width primary |
| Two equal-weight alternatives (delivery/pickup, yes/no on a non-destructive choice) | 5:5, left secondary/outline, right primary |
| Primary + dismiss (cancel/close + run) | 3:7 or 4:6, left weak/secondary, right primary |
| Primary + destructive | Destructive is not the right-hand primary; put it in a dialog, or make it the left with critical colour |
| 3+ actions | One primary + text/`⋯`; never three side-by-side |

SEED: one high-emphasis button per screen, 3:7 when the left button means dismiss, 4+ side by side
forbidden (seed-design.io/llms/components/action-button.txt). TDS `BottomCTA.Double` takes
`leftButton` (weak) and `rightButton` (fill) — the order is part of the API.

### 2.4 Button sizing and labels

| Property | Guidance |
| --- | --- |
| Height | Primary at least 48dp; Korean labels are wide, so 50dp or more reads better on small devices |
| Width | Full width for the screen CTA; inline buttons hug their label with at least 16dp horizontal padding |
| Label | Verb + object ("Collect payout", "Place order"), at most 8 Korean characters where possible |
| Loading | Keep the width fixed while the label becomes a spinner (TDS `Button` loading keeps width) |
| Disabled | Only for a reason the user can fix; keep contrast at 3:1 or better so the label is still legible |

### 2.5 Keyboard (IME)

- The CTA sits above the keyboard, not under it: `WeftScaffold`'s `bottomBar` plus
  `Modifier.imePadding()` on the bar container (required on Material3 and MIUIX; harmless on
  Montage).
- Do not animate the CTA's `bottom` or `opacity` while the keyboard moves — TDS explicitly warns
  against both (`containerStyle` note); translate or resize instead.
- A field that the CTA covers on a small device is a layout bug, not a keyboard bug: test on a
  360×640dp viewport with the keyboard open (Toss's signup defect was exactly this).

## 3. Overlays

### 3.1 The decision table

| Need | Information volume | Options | Reversible? | Component |
| --- | --- | --- | --- | --- |
| Confirm one action, warn, irreversible | 1–2 sentences | 1–2 buttons | No | `WeftDialog` |
| Choose one of 3–8 short options, context stays | A list | 3–8 | Yes (dismiss) | `WeftBottomSheet` |
| Filter/sort with many controls | A form | many | Yes | Inline chips and inline dropdowns in the list header; `WeftBottomSheet` (tall, scrollable) only when the control set does not fit one row |
| Pick a place/route while seeing the map | A list over a map | many | Yes | Persistent (non-modal) sheet |
| Multi-step creation, camera, keyboard-heavy | Full screen | — | Partial (`✕` warns) | nav route, `✕` |
| Result of an action, undo | 1 line | 0–1 action | Yes (undo) | `WeftSnackbar` |
| Persistent state (minimum order, offline, review pending) | 1 line | 0–1 | n/a | State bar in `bottomBar` / list header |
| Field error | 1 line | 0 | Yes | Inline caption under the field |

**The store evidence weakens "filters live in a sheet".** Of the 10 apps in the 2026-12-08 pass, **none
showed a modal filter sheet**. 29CM puts a chevron on each chip (`space ⌄`, `style ⌄`) and keeps sort
next to the result count (`583 items … newest ⌄`); Musinsa stacks a chip row over a text-tab row and
four inline dropdowns (`gender`, `age`, `price`, `realtime`); Kakao Map puts a category chip row under
its tabs and sort as a toggle (`rank by search ⌄`, `by distance`); Baemin uses a small text button in
the list's top-left (`default order ⓘ`) and four text tabs. So the default is inline, and a sheet is
for the case where the controls cannot fit — not the first answer.

Chip selection is drawn five different ways in the same market: filled black (Karrot `all`, Shinhan
`travel`), outline ring (Kakao Map `all`), dropdown chevron (29CM, Musinsa), circular expand (`∨` on
Shinhan's interests), and underlined text tabs (Musinsa's second row, Baemin's four tabs). Pick one
per layer in `DESIGN.md` instead of mixing them inside one screen.

### 3.2 Why a dialog is not a small sheet

SEED puts Dialog at the top of the elevation stack (Level 3) above Drawer/Bottom Sheet (Level 2) and
says it "pauses the user's flow and forces completion or acknowledgement"
(seed-design.io/llms/components/dialog.txt). A dialog that only carries options the user may ignore
is a sheet wearing a dialog's clothes: it steals the screen and returns nothing. Use it when the
answer is mandatory.

TDS splits `AlertDialog` (one button, acknowledge) from `ConfirmDialog` (two buttons, choose)
(tossmini-docs.toss.im/tds-mobile/components/Dialog/dialog/llm.txt). In Weft, `WeftDialog` covers
both: pass one button for alert, two for confirm.

### 3.3 Dialog rules

- **Do not offer both a header `✕` and a footer cancel** (SEED). Informational dialog → `✕`; form
  dialog → footer cancel.
- Title states the question ("Delete this record?"), body states the consequence ("It cannot be
  restored."), primary button states the action ("Delete").
- Destructive confirm: primary button uses the error/critical colour, and the safe action is the
  dismiss.
- Max height 80% of the screen; header and footer stay fixed, body scrolls.

### 3.4 Sheet rules

- Title inside the sheet, one line; a description line if the choice needs a reason.
- A single CTA in the sheet footer for confirm-style sheets; two buttons for confirm/cancel.
  TDS `BottomSheet.CTA` / `DoubleCTA`; SEED `BottomSheetFooter` + `ActionButton`.
- Content taller than ~60% of the screen: the sheet must scroll internally and expose a handle;
  expansion on scroll is a deliberate prop in both systems, not a default.
- A sheet with a text field must rise above the keyboard (`hasTextField` in TDS; in Weft,
  `Modifier.imePadding()` inside the sheet content — the Weft sheet content is a `ColumnScope` above
  the bottom inset, so the padding belongs on the field container).
- **Dismissal differs by leaf.** Montage's `WeftBottomSheet` is a `Box` with a scrim; only an outside
  tap dismisses it, and it registers no `BackHandler`, so system back leaves the sheet open
  (`MontageDesignSystem.kt`, `bottomSheet`). Material3's is `ModalBottomSheet` and MIUIX's is
  `OverlayBottomSheet`, both of which also dismiss on back. On Montage, a sheet that must close on
  back needs the `BackHandler` added to the leaf (a policy change) or the screen's own back
  handling; `UNSAFE_`/forced-stay variants are not available.
- A sheet that must stay through navigation is usually a step screen, not a sheet.

### 3.5 Snackbar / toast rules

| Rule | Value |
| --- | --- |
| Duration | 4s (`WeftSnackbarDuration.Short` = 4,000ms; SEED default 4s) |
| Count | One at a time; a new one replaces the old |
| Action | At most one, 1–2 words, specific ("Undo", "View list") |
| Content | Result first, noun+verb, no period for one sentence (SEED) |
| Never for | A decision, a persistent warning, multi-line instructions, a validation error |
| Placement | Bottom, above the bottom bar/gesture area; above a FAB if one exists |

Weft's `WeftSnackbarState.show()` **replaces** the current message rather than queueing — so do not
fire two feedback messages in a row expecting both to be read.

## 4. Forms and validation

### 4.1 One screen or many

| Condition | Decision |
| --- | --- |
| Each answer is independent and has its own validation (name, resident registration number, carrier, phone number) | One per screen, or one screen that appends the next field on submit (Toss signup) |
| Answers form one perceptual unit (address: 3 fields, card number: 4 blocks) | One screen, segmented inputs |
| Answers come from a document the user is copying | One screen, all fields visible |
| The flow has legal consent | Consent screen last, before the CTA, with required/optional chips |
| The number of steps exceeds ~5 | Group into 2–3 screens with a step indicator; a 9-step wizard loses users |

### 4.2 Validation timing

| Moment | Behaviour |
| --- | --- |
| While typing the first characters | No error; format hints only (e.g. auto-hyphen in a phone number) |
| On blur | Check that field; show a caption under it |
| On submit | Check all; focus the first invalid field and scroll it into view |
| On server rejection | Keep input, show the reason at the field if attributable, snackbar if global |

Error text: what is wrong + what to do ("Enter 8 digits for the date of birth"). Never a code, never
a dialog for a field error.

### 4.3 Selection controls

| Condition | Control | Reason |
| --- | --- | --- |
| 2–4 mutually exclusive views that change content immediately | Segmented control | One tap, visible state |
| 2–7 options that need a short explanation | Radio list | Explanations fit |
| 8+ options, or options fetched remotely | Select / sheet with search | Keeps the form short |
| Multi-select filters | Chips (scroll horizontally if >5) | Fast toggle, visible count |
| A binary setting that applies immediately | Switch | No save step |
| A binary choice that is part of a form (needs submit) | Checkbox/radio | A switch implies instant effect |
| Quantity | Stepper (− n +) | Avoids keyboard for small changes |

TDS `SegmentedControl` is explicitly "the same role as Radio" (single choice); SEED distinguishes
Chip (filter/selection, group of 2+) from Action Button (executes an action) — a chip labelled
"Save" is a bug (seed-design.io/components/action-button).

Weft today: `WeftSegmentedControl(options, selectedIndex, onSelect)` draws two to five titled
segments as one pill with the caller owning the index, and on iOS 26 the system draws its own
`UISegmentedControl` in that place. A set the screen may leave unset stays `WeftChip`; a range is
`WeftSlider` (arrives with `0.9.0`), continuous only.

### 4.4 Korean-specific form facts

| Fact | Consequence |
| --- | --- |
| A mobile number is 11 digits; a resident registration number 13 | Fixed length → no confirm CTA; auto-advance |
| Resident registration number = 6 digits + 7 digits | Two segments, second segment masked (`SegmentedTextInput` in SEED) |
| Business registration number: 10 digits with a checksum | Validate locally before the server round-trip |
| Address entry is a third-party step (Kakao/Naver postcode service) | Do not build an address form; open the search, then edit the detail field |
| Identity verification is a redirect flow (PASS, NICE) | Show the reason ("to confirm your identity") before leaving the app; return state must survive |
| Account number: 10–14 digits, often copied | Allow paste, show grouped digits, no per-digit focus jumps |
| Card expiry MM/YY | Two fields or one with auto-slash; never a numeric keyboard without a slash affordance |

## 5. Lists

### 5.1 Density

| Row | Height (approx.) | Contents |
| --- | --- | --- |
| 1-line | 56dp | Primary text, optional right value/chevron |
| 2-line | 72dp | Primary + caption (date/status), optional leading icon |
| 3-line | 96dp | Title + 2 caption lines, or title + subtitle + meta, optional trailing button |
| `xlarge` | 112dp+ | Card-like row with a thumbnail and two actions |

TDS ListRow vertical padding small/medium/large/xlarge = 8/12/16/24dp, horizontal 20/24dp, default
`indented` divider (tossmini-docs.toss.im/tds-mobile/components/ListRow/list-row-overview/llm.txt).
Use `WeftDivider` only between groups, not between every row when the row height already separates
them.

### 5.2 Alignment and slots

| Slot | Rule |
| --- | --- |
| Left | Icon 24dp or thumbnail 40–56dp; optional |
| Contents | Primary text first; caption below; never centre-align inside a row |
| Right | One of: value (`WeftText(Label)`), status chip, chevron, or small button — never value + chevron + button |
| Chevron | Only when the row pushes a route |
| Amount | Right-aligned, tabular, with the unit in the row or in the column header |
| Long text | 2 lines max in a row, ellipsis; the detail lives in the detail screen |

### 5.3 Grouping and headers

- Section header: `WeftText(Label)` + optional count/action on the right.
- Group spacing > row spacing (e.g. 24dp between groups, 0 between rows); the divider is optional
  when spacing is enough.
- Sticky section headers only when the list is long enough to lose the context (more than ~2
  screens).

### 5.4 Amounts: the space and the sign

- **The space before the won unit is an app decision, and the market splits.** The 2026-12-08 store
  pass saw the digits and the unit written with no space (Toss `1,315,750` + unit, Baemin and 29CM
  `12,000` + unit) and with one normal space (KB Star Banking `172,576,000` + unit). Record
  `amountSpace` in `DESIGN.md` and apply it in the single formatting function; two conventions inside
  one app is the only wrong answer. The Korean side of the rule, with the examples, is in
  [korean-text-annotated-string.md](korean-text-annotated-string.md) §3.
- **Do not copy colour-only signs.** Banksalad prints income in green and spending in black with no
  sign at all and relies on colour. Add the sign (or an arrow) plus an accessible label, per
  [korean-text-annotated-string.md](korean-text-annotated-string.md) §10.
- **One unit per column.** When every row shares the unit, put it in the column header and keep the
  rows to the number; a unit repeated on every row eats the alignment the tabular figures bought.

## 6. States

### 6.1 Empty

| Kind | Content | Example |
| --- | --- | --- |
| First-use empty | What this screen is for + the first action | "No records yet" + [Create the first record] |
| Cleared empty | Positive confirmation | "All caught up" |
| Filtered empty | What to relax | "No results for these filters" + [Reset filters] |
| Error empty | What failed + retry | "Could not load" + [Try again] |

Anatomy from SEED `result-section`: asset (Lottie for success/failure, icon for empty), title,
description, optional buttons; Large for a whole screen, Medium inside a section. The button that
appears inside the section is *lower* emphasis than a bottom CTA.

### 6.2 Loading

| Condition | Component |
| --- | --- |
| Content structure known, 1–10s (list, cards, detail) | Skeleton matching the layout |
| User-triggered action, 1–4s (save, refresh, submit) | Spinner in the button or in the affected area |
| Unknown structure, long (report generation) | Step/progress with text, not a bare spinner |
| Background sync | No blocking loader; a small state line or badge |

SEED's rule: skeleton shows *shape*, progress circle shows *that something is happening*
(seed-design.io/llms/components/skeleton.txt). TDS `ListRow.Loader` repeats the row layout so the
transition does not jump. A skeleton whose shape differs from the loaded content is worse than a
spinner.

### 6.3 Error and offline

| Failure | Surface |
| --- | --- |
| Field validation | Inline caption |
| Action failed, retryable | Snackbar with retry, keep state |
| Screen load failed | Result Section in place of content, with retry |
| Auth expired | Dialog or full-screen with one action (sign in again) |
| Offline | Persistent state bar at the top; queue actions with an explicit "waiting to send" state |
| Partial data | Render what loaded, mark the missing block with its own retry |

Never replace a whole screen with an error when only one block failed.

## 7. Motion and feedback

| Event | Motion | Duration |
| --- | --- | --- |
| Push a route | Weft default (`WeftNavTransitions`: 5% slide + fade) | system default |
| Open a sheet | Slide up with the scrim fade | ~250ms |
| Open a dialog | Fade + scale from 0.95 | ~150ms |
| Toggle a chip/segmented | Colour cross-fade, no slide | ~100ms |
| Button press | Pressed state (tint/opacity) immediately, before the network | 0ms |
| Success | Snackbar or an inline check; no confetti on a repeat action | 4s bar |

Feedback must appear **before** the network, not after: a press that shows nothing reads as a
missed tap and produces a second tap. For a slow action, show the loading state at press time.

## 8. Accessibility minimums for Korean screens

- Touch targets at least 48dp; Korean labels at 12sp minimum (Toss's own rule of thumb from a public
  UI review: no text under 12sp, no button under 50dp).
- Contrast: body text at least 4.5:1; captions at least 3:1; disabled controls exempt but still
  legible.
- Do not encode state by colour only: add a label, an icon, or a shape.
- Amounts, dates, and counts get `contentDescription` readings, not raw symbols (the percentage
  change becomes "up 14.2 percent from the previous day").
- Font scale: test at 200%. Top bar title truncates, tab labels do not scale (SEED keeps bottom
  navigation labels unscaled), list rows grow vertically.
- TalkBack: a screen's title is announced once; inline links are reachable from the links menu and
  do not steal focus order (see the AnnotatedString reference).
