---
name: weft-korean-ui
description: "Decide a Korean-market app's screen structure and component stack, then write it in Weft: home archetypes (single-CTA, hub, feed, map + persistent sheet, dashboard, assistant), top-bar and CTA placement, bottom sheet vs dialog vs full-screen vs snackbar, form and list/state conventions, first-run gates (legal consent, required_conds/skip_conds, JIT permission coachmarks), and Korean AnnotatedString typography (particles, tabular figures, inline badges, links, line breaking). Use when the user describes an app idea, asks how a screen should be structured, which components to use, how the first run or a permission request should work, or how Korean text and numbers should render in Compose."
---

# Weft Korean UI

A prescription skill. The input is an app idea or a screen question; the output is (1) the screen
structure, (2) the component stack, (3) the Weft code shape, with the evidence behind each choice.
It complements [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md) (how to write a Weft composable) and
[`../weft-design-spec/SKILL.md`](../weft-design-spec/SKILL.md) (how to record tokens in
`DESIGN.md`); it never replaces them.

Read this file, then the reference the current step names. Do not invent component names: every
`Weft*` symbol below exists in `:weft-core` on `run-spot/Weft@main` (verified 2026-12-09 against
`main@eeaf451`, after PR #96; the designsystem package of `:weft-core` last changed at `63986bc`,
PR #80, apart from a comment in PR #83). The list row, chip, skeleton, state view, annotated text,
amount role, bottom navigation and persistent sheet arrived in PR #74, #76, #79 and #80: they are on
`main` and have shipped since `0.5.0`, and `0.4.4` and earlier have none of them. The Montage
scaffold's bottom-bar handling changed at `142718c` (PR #92) and is recorded in the CTA section.

**Copy in this file is English.** Tracked text in this repository must be English, so the code
samples and label examples here are English. A Korean screen uses Korean copy of the same shape,
and the rules that can only be shown in Korean — particle selection, final consonants, digit
readings — are in
[references/korean-text-annotated-string.md](references/korean-text-annotated-string.md), the one
file allowed to carry Korean examples behind its `WEFT_ALLOW_KOREAN` marker.

## What this skill owns, and what it links

The general house rules are already owned elsewhere; repeating them here makes a second copy that
goes stale silently. Follow these instead:

- **Project shape, dependency policy, DI, and the design-system choice** —
  [`../weft-architect/SKILL.md`](../weft-architect/SKILL.md) and
  `harness/dependency-policy.json`: every screen uses exactly one design system (`montage` by
  default, `material3`, or `miuix`), and app code never imports a provider library
  (`run.thespot.montage.*`, `androidx.compose.material.*`, `androidx.compose.material3.*`,
  `top.yukonga.miuix.*`).
- **How to write a screen** — [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md): `Weft*` components,
  `LocalWeftTheme` tokens, CompositionLayout only from foundation, every screen scrollable, a
  `@Preview` for every concrete `@Composable`, and the edge-to-edge inset recipe.
- **Tokens in `DESIGN.md`** — [`../weft-design-spec/SKILL.md`](../weft-design-spec/SKILL.md).

What this skill does own, and what no other skill decides:

1. One home archetype, A–F, chosen from the entry decision (Step 2).
2. The overlay/CTA decision per Korean product convention (Step 4).
3. Amounts, particles, links, and line breaking as one `AnnotatedString` per sentence, and the
   numeric role that carries `tnum` (Step 6; `WeftAnnotatedText` and `WeftTextRole.Amount` in
   `:weft-core`).
4. The red-up / blue-down market convention as explicit `up`/`down` roles instead of
   `success`/`error`.
5. The first-run gates — which steps must run, which may be skipped, and when a permission
   coachmark appears — as declared conditions rather than ad-hoc `if (firstLaunch)` checks
   (Step 5).
6. Naming a `:weft-core` gap as a gap, with the proposed signature, instead of pasting a provider
   composable into a screen (Step 7).

## Step 1 — Diagnose the app in seven questions

Ask these silently from the brief; ask the main agent only what changes the structure. Record the
answers in the prescription.

| # | Question | What it decides |
| --- | --- | --- |
| 1 | What is the one decision the user makes when they open the app *right now*? | The home archetype (Step 2) |
| 2 | Is that decision made from information outside the screen (a map, a list, a document, a conversation)? | Home-surface type: sheet over content, or plain page |
| 3 | How many distinct jobs does the app do per session? | 1 job → single surface; 2–5 → tabs; 6+ → hub with groups |
| 4 | Does the user come back to watch a state (money, delivery, health, drives)? | Dashboard/record archetype + detail screens |
| 5 | Does the outcome leave an artifact (order, record, post, document)? | Detail + history + share/export paths |
| 6 | Which Korean market mechanics are load-bearing (identity verification, bank account or card, delivery address, Kakao AlimTalk, tax invoice, resident registration number)? | Extra steps, consent patterns, form split |
| 7 | What is explicitly *not* being built this round? | The "not now" list that keeps the first build shippable |

An answer that skips #1 usually produces a hub with no hierarchy — the most common Korean-app
failure. Toss's own account of its home is the counter-example: when it added more services to the
first screen, usage did not move, and the final design hid even the recipient field behind the
amount (toss.im/tossfeed/article/importance-simplicity).

## Step 2 — Pick one home archetype

Six archetypes cover the Korean consumer apps in the reference set. Choose by question 1 and 2;
do not blend two homes into one screen.

| Archetype | Choose when | Korean reference | First screen |
| --- | --- | --- | --- |
| **A. Single-CTA / one-input** | One dominant job, few parameters, value visible at entry | Toss transfer home (amount field only); Toss product principle "One Thing" | One input or one button, nothing else competing |
| **B. Hub / service grid** | Several jobs, the user's intent is "do something", brand exploration matters | Baemin main home (food categories + service cards); the KB Star Banking and Shinhan SOL "quick home" variants on uibowl | Greeting/status strip → job groups → content |
| **C. Feed / editorial** | Value is content, intent is unknown, browsing is the job | Musinsa main (AI ranking, keyword chips, floating filter, bottom-sheet options); 29CM curation | Full-bleed content list with a thin filter layer |
| **D. Map + persistent sheet** | The decision depends on place/time/route | Naver Map "Smart Around" (non-modal sheet, expands on scroll), Kakao Map, Kakao T | Full-bleed map + non-modal sheet at the bottom |
| **E. Dashboard / record** | The user checks state or history | Asset and statistics screens (uibowl's statistics/report group, 266 screens), a drive-log screen | Summary card → charts → list of records |
| **F. Assistant / conversation** | The product *is* a dialogue | AI patterns (uibowl's AI group, 268 screens), chat composers | Thread + composer, suggestions above the keyboard |

Archetype A and B differ in one test: *can the user name the job before opening the app?* If yes and
there is only one, A. If they open it to see what is available, B. A hub is not an upgrade of A; it
costs the user a choice at entry, and Toss's experiment is the evidence that adding entries does not
by itself add usage.

**Store-screenshot check (2026-12-08, Play Store `hl=ko&gl=KR`, 10 apps, 84 unique screenshots).**
A, B, C, D and E each appeared in that set (A Toss, B KB's 3×3 tiles and Baemin's brand grid, C 29CM
and Musinsa, D Kakao Map and Kakao T, E Banksalad) and **F appeared zero times** (`Type_F=0`). Treat
F as the one archetype the Korean market has not validated in this evidence: choose it when the
product really is a dialogue, not because a chat UI looks modern. The same pass also corrects two
things this skill used to overstate: filter and sort are mostly **inline chips and inline dropdowns**,
not a modal sheet (Step 4), and a **bottom fixed full-width CTA bar did not appear in any of the 84
screenshots** (Step 4 lists the five placements that did). Store screenshots are the app's own
marketing crops: only success states, no loading/empty/error/pre-login, and the bottom bar is cut in
8 of the 10 apps — so a missing element is `unverified_in_store_screenshots`, never proof of absence.

Full detail, layout skeletons, and Weft code shapes:
[references/home-architecture.md](references/home-architecture.md).

## Step 3 — Fix the navigation frame

- **Bottom navigation: at most 5 destinations**, short labels (at most five Korean syllables), no
  badges on 3+ tabs, fill-style icons (SEED `bottom-navigation` guidelines). More than 5 → top
  `Tabs`, not a sixth tab.
- **Bottom navigation is `WeftBottomNavigation(items = 2..5, selectedIndex, onSelect)`** from
  `:weft-core` (PR #79; on `main` and in 0.5.0). Each destination is a
  `WeftNavItem(label, icon, enabled, badge)`, where `badge` is a short display string ("3", "99+")
  the screen owns — the bar draws it on the icon and announces it with the label; the bar checks the
  2..5 range and the index itself, and it draws its own navigation-bar inset.
  The icon is an `ImageVector`: `WeftIcons` in `:weft-core` ships the basic set (home, search,
  person, bell, and so on), and the contract still takes any vector the app builds (see
  [references/weft-mapping.md](references/weft-mapping.md)). Do not ship a Material `NavigationBar`.
- **Back vs close is a semantic, not an icon choice.** `←` returns to the previous screen and keeps
  entered state; `✕` ends the flow or layer and may discard input (SEED `top-navigation`). A modal
  sheet or full-screen flow gets `✕`; a deeper page in the hierarchy gets `←`.
  - History back (what the user actually visited: search → detail → detail) differs from hierarchy
    back (settings → parent settings). Decide per section and keep it consistent; a deep link that
    opens a detail screen has no history to pop — define where `←` goes.
- **Root screens carry no back arrow.** The root top bar holds the brand/title and at most two
  actions.

## Step 4 — Apply the component decision matrices

The full matrices, with the "if / then / because" for each row, are in
[references/component-decisions.md](references/component-decisions.md). The rules that decide most
screens:

### Top bar

| Situation | Decision |
| --- | --- |
| Root screen, brand-forward, scrollable content | Large left-aligned title in the content column (not in the bar), actions in the bar |
| Deep page | Bar with `←` + single-line title + at most 2 icon actions (or one text action) |
| Title needs a subtitle or status badge | Pass `subtitle` to the data `WeftTopBar` (one line, caption size, the bar grows by a line); a badge or status chip stays in the content column |
| 3+ actions | Last action becomes `⋯` opening a menu sheet |
| Title too long | One line + ellipsis; never wrap the bar |

**Height is leaf-specific, not a `:weft-core` guarantee.** On Montage, `WeftTopBar` without a
subtitle is fixed at 56dp with a left-aligned `title1Bold`, `maxLines = 1`
(`MontageDesignSystem.kt`, `topBar`: `.height(56.dp)`), and a bar with a `subtitle` is 64dp — the
same 64 points the iOS 26 glass bar reserves. On Material3 the same call delegates to `TopAppBar`
and on MIUIX to `MiuixTopAppBar`, so the bar takes that design system's own height, typography and
subtitle slot — a promise of "fixed at 56dp" is wrong on those two leaves. A screen that must look
identical across leaves puts the title in the content column and keeps the bar for actions only.

A bar with a subtitle never goes through the slot `WeftTopBar`: a composable slot cannot cross into
the platform's own material, so the second line is plain text on the data overload and one line
with an ellipsis. A body line that pretends to be the bar's second line (the demo's old
`subtitle` paragraph plus a shortened 4dp top padding) is the shape this replaces.

A large title is therefore **content**, not a bar: put
`WeftText(title, role = WeftTextRole.Headline)` in the scrolling column, the way the demo's
`DemoPage` does. A control that needs a glyph takes `WeftIcons` from `:weft-core`
(`WeftIcons.Back` for the leading control, `WeftIcons.More` for the overflow), or an `ImageVector`
the app builds in common code; do not import `androidx.compose.material.icons.*`.

### Search entry

Search is part of the top-bar decision, not a separate screen, and the 2026-12-08 store pass saw five
forms. Choose by how much of the first screen search deserves:

| Form | Seen in | Cost |
| --- | --- | --- |
| Full-width field | Musinsa, Baemin, Shinhan's product list | One row of the first screen |
| Field with a voice icon and the user's avatar | Kakao Map | Same row, plus an affordance to explain |
| Field that also holds saved-place shortcuts inside it | Kakao T (`home`, `work` chips inside the pill) | The field becomes a shortcut surface |
| Icon only | 29CM, Karrot, KB | One tap; the home stays content-first |
| No search at all | Toss | Only correct when the app's job is a single input |

Weft has no search-field component: the field form is `WeftSurface(shape = pill)` + `WeftTextField`
(the `WeftTextField` handles the keyboard and the clear affordance), the icon form is a `WeftTopBar`
action. Do not put a search field and three banner rows in the first viewport; that is the feed
anti-pattern below.

### Primary action and CTA

- **Sticky bottom CTA** when the action needs parameters the user sets while scrolling (form, cart,
  checkout, filter result count). Place it in `WeftScaffold(bottomBar = …)`,
  `Modifier.fillMaxWidth()`.
- **The inset recipe around that bar is leaf-specific, and it is the most common inset bug here.**
  Montage's scaffold applies the top and side insets on its own `Column` and keeps a `bottomBar` on
  the window's bottom edge, outside the safe area (PR #92), so a bar the screen composes needs
  `navigationBarsPadding()`; the content slot receives the bar's measured height as
  `PaddingValues(bottom = …)`, so apply `innerPadding` or the last row ends up behind the bar. A scaffold with no bottom bar keeps
  the whole inset. The Material3 and MIUIX scaffolds hand `contentWindowInsets` to the content only,
  so there the app pads the bar as well. `WeftBottomNavigation` draws its own gesture-bar inset, so
  only a bar the screen composes itself adds the padding. Do not write one recipe for all three
  leaves; [`../weft-ui/SKILL.md`](../weft-ui/SKILL.md) owns the screen-level inset rules.
- **In-flow CTA** when the action belongs to one block of content and the block is the whole screen.
- **No CTA at all** for a single-choice screen or a fixed-length input (Toss removed the confirm
  button for the resident registration number and the mobile number and measured no loss). One tap
  saved per screen compounds in a Korean signup funnel.
- **Two buttons:** left = dismiss/secondary, right = primary (TDS `BottomCTA.Double` order). Weight
  5:5 only when the two are genuinely equal (e.g. delivery/pickup); 3:7 when one is cancel and the
  other is the real action (SEED `action-button` recommends 3:7 for dismiss). Never 3+ side by side.
- **Destructive action:** never the primary colour; put it behind a confirm dialog and offer undo
  in the snackbar afterwards where the operation allows it.
- **CTA label = the outcome** ("Send money", "Place order", "Save" — in Korean, the verb phrase that
  names the result), not "OK". A generic confirm label on a Korean screen reads as a system dialog
  and loses the brand's tone.

**Five placements are what Korean apps actually ship** (2026-12-08 store pass, 84 screenshots:
Banksalad, KB, Kakao Map, Karrot, Kakao T, Toss):

| Placement | Seen in | Use when |
| --- | --- | --- |
| Full width inside a card | Banksalad's benefit tiles, KB's transfer card | The action belongs to one block, and that block is the decision |
| Right-aligned pill at the sheet's bottom | Kakao Map's route sheet (`start guidance`, `depart`/`arrive`) | The decision is made inside a sheet, persistent or modal |
| Floating pill at the screen's bottom right | Karrot's `write a post` | One create action over a list that keeps its tab bar |
| Pills inside a context card | Kakao T's trip card (call a taxi, view the pass) | The action is a consequence of the current state |
| Small pill in a row's right slot | Toss (`send`, `details`), Shinhan (`transfer`) | A per-item action repeated down a list |

A bottom fixed full-width CTA bar was **not observed in any of the 84 store screenshots** — that is
`unverified_in_store_screenshots`, not a negative result: the screenshots are cropped above the
system bar, so the store cannot show it either way. The sticky bottom CTA above therefore rests on
the TDS and SEED documents, and these five placements are the ones a screen can choose with
screen-level evidence.

### Overlays — choose by what the user must keep in view

| Need | Component | Why |
| --- | --- | --- |
| Choose from 3+ options while keeping the list/map visible; parameters of the current screen | `WeftBottomSheet` (modal) or a persistent sheet (map/content surface) | Context stays behind the sheet; dismissal is cheap |
| Filter or sort a list | Inline chips and inline dropdowns in the list header first; `WeftBottomSheet` only when the control set does not fit one row | The 2026-12-08 store pass saw **0 of 10 apps** open a modal filter sheet: 29CM, Musinsa, Kakao Map and Baemin keep filter and sort inline |
| Confirm, warn, irreversible action, 1–2 buttons | `WeftDialog` | It interrupts on purpose; SEED puts Dialog above Bottom Sheet in elevation and expects immediate response |
| Multi-step creation that needs the full screen (write, capture, onboarding, payment) | Full-screen route (nav push), `✕` to exit | Keyboard/camera dominate; a sheet cannot host them |
| Result of an action with no dedicated screen; undo | `rememberWeftSnackbarState()` + `WeftSnackbarHost` | 4s, one at a time, one optional action |
| A **state** that persists until it changes (minimum order not reached, offline, pending review) | Sticky bar/banner inside `bottomBar` or the list header | A snackbar disappears; a state must stay. Baemin's minimum-order bar is this, not a toast |
| A field-level problem | Inline `WeftText(Caption, color = colors.error)` under the field | Never a snackbar for a validation error |

**Dismissal is leaf-specific too.** `WeftBottomSheet` is modal everywhere, but the default leaf
(Montage) implements it as a `Box` with a scrim that dismisses on an outside tap only — there is no
`BackHandler`, so system back does **not** close it (`MontageDesignSystem.kt`, `bottomSheet`). The
Material3 leaf uses `ModalBottomSheet` (back and drag dismiss) and the MIUIX leaf uses
`OverlayBottomSheet`. So do not write "modal sheets dismiss on outside tap or back" as a Weft fact:
on the default leaf only the outside tap works, and a sheet that must close on back needs the
Montage `BackHandler` as a policy change or the screen's own back handling. A scrim-less,
tap-through sheet is a different component — a persistent sheet.

### Forms

- **One question per screen** when each answer is independent, legally or financially meaningful, or
  needs its own validation (Toss: `1 thing for 1 page`).
- **One screen, several fields** when the fields are one perceptual unit (address: postcode + street
  + detail) or the user copies them from a document; the Toss signup screen stacks fields in reverse
  and appends the next field on submit — a solution to keep the CTA visible
  (toss.tech/article/toss-signup-process).
- **Focus the first field on entry**, right keyboard type (number pad for amounts and codes), and
  submit-on-complete when the length is fixed.
- **Validate after blur or after the first submit attempt**, never while the user is still typing
  the first characters. Explain *why* when the field is not obvious (Toss `Explain Why`).
- **Keep the CTA disabled only while the input is invalid for a reason the user can fix**; if it is
  disabled, say what is missing in a caption next to it.

### Lists, money, and states

- **Row density:** 1-line ≈56dp, 2-line ≈72dp, 3-line ≈96dp; vertical padding from
  `theme.spacing.sm/md/lg` (TDS ListRow: 8/12/16/24). Horizontal gutter 16–24dp.
- **Right slot** holds one thing: an amount, a status, a chevron, or a button — not two. Amounts and
  statuses are right-aligned and set with tabular figures (Step 6).
- **Chevron only when the row navigates deeper.** A row that opens a sheet gets no chevron.
- **Empty state** = one-line title + one-line reason + one action ("Create the first record").
  Large when it fills the screen, medium inside a section (SEED `result-section`), and `WeftStateView`
  draws exactly that shape: title, a body truncated after two lines, and up to two actions. It has
  no leading icon slot, so an asset- or icon-led state is a composition over `WeftSurface` (a gap,
  not a component).
- **Loading:** skeleton when the structure is known and the wait is 1–10s (rows, cards) —
  `WeftSkeleton(Modifier)` is one primitive whose size and count the caller sets, and it announces
  nothing to a screen reader, so a loading message beside it is text of the screen's own; a spinner
  for a 1–4s action the user triggered (save, refresh); never a full-screen spinner over a list that
  already has a shape.
- **Error:** say what failed, offer the one action that fixes it (retry / back / go home), and keep
  the user's input.

## Step 5 — Gate the first run: consent, skip conditions, and permission timing

Onboarding is not a screen; it is a list of gates. Every step before the home declares three
conditions in the prescription, and the app evaluates them in one place instead of scattering
`if (firstLaunch)` checks through the composables:

| Field | What it decides | Grammar |
| --- | --- | --- |
| `required_conds` | Every condition true → the step must run on this launch. | Conjunction (AND). An empty list means the step runs whenever it is reached, which is only correct for the legal-consent step. |
| `skip_conds` | Any one condition true → the step is skipped even on a first run. | Disjunction (OR), evaluated **before** `required_conds`: a satisfied skip wins. |
| `JIT_perm_coachmark_timing` | When the app's own rationale card precedes the OS permission dialog. Not the request itself — the OS dialog is the request; the coachmark is the sentence the app is allowed to write. | One of `before_first_use`, `on_first_action`, `after_denial_once`, `never`. |

Use these tokens, not free prose, so two app ideas can be compared and a gate can be tested:

| Token | True when |
| --- | --- |
| `first_run` | No completed-run record for this install. |
| `returning_user` | A completed run exists (any launch after the first). |
| `consent_version_stale(version)` | The recorded consent is missing or older than `version`. |
| `optional_consent_undecided` | An optional consent (marketing, analytics) has no recorded decision. |
| `profile_missing(fields)` | One of the named profile fields has no value. |
| `permission_unrequested(perm)` / `permission_granted(perm)` / `permission_permanently_denied(perm)` | The platform's own answer for that permission. |
| `entry_deep_link(target)` / `entry_restored` | The launch came from a link to `target`, or from a backup restore. |
| `blocking_update_below(version)` | The installed build is below a forced-update floor. |

```yaml
# The first-run flow as data: one entry per step, in order.
steps:
  - id: legal_consent
    required_conds: [consent_version_stale("2026-12")]
    skip_conds: []                    # a consent step is never skippable
  - id: optional_profile
    required_conds: [first_run, profile_missing([display_name])]
    skip_conds: [returning_user, entry_deep_link(any)]
  - id: notification_prompt
    required_conds: [first_run, permission_unrequested(POST_NOTIFICATIONS)]
    skip_conds: [permission_granted(POST_NOTIFICATIONS), entry_deep_link(any)]
    JIT_perm_coachmark_timing: on_first_action
```

Rules that decide most first runs in the Korean market:

- **A permission is asked where it is used, never on the splash or right after sign-in.**
  `JIT_perm_coachmark_timing: never` when the OS itself already explains, `on_first_action` when the
  app must say why before the dialog, `after_denial_once` when the app re-explains once after a
  refusal. A permanently denied permission is not asked again — the action opens the app's settings
  screen instead.
- **The coachmark is not a fake system dialog.** It is a sheet or an inline card in the app's own
  voice, it names the feature and the benefit in one sentence, and it offers a real decline. Copying
  the OS dialog's layout and buttons is both a deceptive-UI risk and the reason users stop reading.
- **Legal consent is a separate step and is never bundled.** Required terms and optional consents
  (marketing, analytics, third-party sharing) are shown separately, the optional ones start
  unchecked, and declining an optional one does not block the service (Personal Information
  Protection Act, Article 22(1) and 22(5); the enforcement decree Article 17 and the standard
guideline Article 13 add the required/optional split and the unchecked default). A version bump
  re-asks only for what changed.
- **Budget: at most three steps before the home, and only the legal consent may be mandatory.**
  Welcome carousels, feature tours, and "what's new" screens are content, not gates: a returning
  user skips them through `skip_conds`, and a deep link lands on its target after the legal consent,
  not after the tour.
- **Record the decision, not a boolean.** Store `{step_id, required_conds_hash, decided_at,
  version}` so an updated gate re-runs and an unchanged one does not. Accessibility: the flow keeps
  the system back behaviour of a normal route stack — a first-run step is a route, so back goes to
  the previous step and never out of the app.

How it maps to Weft today: there is no onboarding component and no pager, and that is fine — each
step is a normal `WeftScaffold` route, the gate evaluation is app logic in the graph (one
`FirstRunGate`), the progress line is `WeftText(Caption)`, and the coachmark is a `WeftBottomSheet`
with one primary and one dismiss action. `WeftPersistentSheet` (a coachmark over a map or a list),
`WeftStateView` (a step's empty/error), and `WeftChip` (a choice step) are on `main` now — `0.5.0`
and later ship them and `0.4.4` does not have them; on 0.4.4 or earlier compose them from
`WeftSurface` + `WeftText`, and keep [references/weft-mapping.md](references/weft-mapping.md) as the
record of what the installed release actually declares. Name `WeftOnboardingPager` as a gap instead
of pasting a third-party pager into a screen.

Full vocabulary, platform permission matrix, persistence schema, and edge cases (update with new
terms, restore from backup, deep-link entry, permanently denied):
[references/onboarding.md](references/onboarding.md).

## Step 6 — Korean text in Compose (`AnnotatedString`)

Korean screens break on numbers and particles far more often than on layout. Rules, Korean
examples, and the reasoning are in
[references/korean-text-annotated-string.md](references/korean-text-annotated-string.md).

The short form:

1. **One `AnnotatedString` per sentence, not a `Row` of `Text`s.** A row breaks the line, the
   baseline, and the screen reader. `buildAnnotatedString { withStyle(...) { append(...) } }` keeps
   the sentence one paragraph.
2. **Keep a number and its unit as one semantic token** (the won amount, the percent, the distance),
   and style the number and the unit separately inside it. Never let a wrap happen between the
   digits and the unit. Whether a space precedes the won unit is a per-app decision recorded in
   `DESIGN.md` — the store pass saw both conventions in one market — and it is applied in the one
   formatting function, never per screen.
3. **The particle belongs to the rendered word, not to the number.** Korean particles change with
   the final consonant of the last rendered syllable. Compute the particle from that token — a unit
   word ending in a consonant takes one form, a counter with none takes the other — and append it
   outside the emphasised span so its style follows the sentence. The reference carries the pairs,
   the digit readings, and a KMP-safe helper.
4. **Tabular figures for anything that changes or stacks:** `fontFeatureSettings = "tnum"` on the
   numeric `TextStyle`, which `WeftTextRole.Amount` carries — body size with tabular figures in
   every leaf — and which `WeftText(role = WeftTextRole.Amount)` or
   `WeftAnnotatedText(…, role = WeftTextRole.Amount)` reaches. A role is one style: a figure that
   must also be bold has no role of its own, so pick `Headline` or `Amount`. A numeric style of the
   app's own stays a `DESIGN.md` decision implemented in the design-system leaf. Verify the font
   actually has tabular digits: render `1111` above `0000`; if the right edges do not meet, the font
   ignores the request.
5. **Links are `LinkAnnotation.Url` / `LinkAnnotation.Clickable`** (Compose 1.7+; `ClickableText` is
   deprecated). Give meaningful link text (a phrase naming the destination, not "here"), add
   `Modifier.semantics(mergeDescendants = true)` so TalkBack reaches the app bar first, and check the
   link menu in dark mode.
6. **Inline icons/badges use `InlineTextContent`** with an `altText`, sized from the font size, so a
   badge sits on the baseline instead of jumping to the next line.
7. **Line breaking:** body → `LineBreak.Paragraph`; titles → `LineBreak.Heading`; text fields →
   `LineBreak.Simple` (avoids reflow while typing). Korean needs `Strictness`/`WordBreak` only when
   the default breaks a word badly.
8. **`includeFontPadding = false` and `LineHeightStyle`** are the defaults since Compose 1.6; express
   vertical rhythm with spacing tokens, not by re-enabling font padding.
9. **Amounts need a semantic reading:** a row that shows the percentage change should expose "up
   14.2 percent from the previous day" (or the product's phrasing) through `contentDescription`, and
   colour alone must not carry the sign.

Korean market convention worth encoding once in `DESIGN.md`: **red = up, blue = down** for price
movement (the inverse of the US convention), and `success`/`error` tokens are *not* the right
carrier for it — add explicit `up`/`down` roles or fix the mapping in the design-system leaf.

## Step 7 — Map to Weft and name the gaps

[references/weft-mapping.md](references/weft-mapping.md) holds the full table (pattern → today's
Weft component → what remains). The load-bearing facts:

| Need | Today | What remains |
| --- | --- | --- |
| Top bar with large title + subtitle + badges | `WeftTopBar` (56dp single-line on Montage, 64dp with a `subtitle`, leaf default elsewhere) | Large title is content; a subtitle is the bar's one extra line; badges/selectors need composition or a further overload |
| Bottom navigation | `WeftBottomNavigation(items = 2..5, selectedIndex, onSelect)` + `WeftNavItem(label, icon: ImageVector, badge)` | the app supplies the vector; `WeftIcons` ships the basic set |
| Sticky CTA | `WeftScaffold(bottomBar = …)` | fine today; the inset padding around the bar is leaf-specific |
| Range (radius, volume, price ceiling) | `WeftSlider(value, onValueChange, valueRange)` — the caller owns the value and the range | continuous only, no steps; a value outside the range is drawn at the nearest end |
| List row | `WeftListItem(headline, supporting, leading, trailing, showsChevron, divider, onClick)` | the row carries its own 20dp content inset, chevron and separator, and the headline is one line |
| Chip / segmented control | `WeftChip(label, selected, onClick)` and `WeftSegmentedControl(options = 2..5, selectedIndex, onSelect, enabled)`; the installed leaf draws the press state | a chip can be left unset, a segment always has one selected; both take titles only |
| Persistent sheet over a map | `WeftPersistentSheet(expanded, onExpandedChange, peekHeight, content)` | v1 has no scrim, outside tap or back interception, and its drag competes with a scrolling child |
| Skeleton | `WeftSkeleton(Modifier)` — the caller sets the size and count | one primitive only: a shape, with no text and no announcement, so the loading message is the screen's own |
| Empty/error | `WeftStateView(title, body, actionLabel, onAction, secondaryActionLabel, onSecondaryAction)` | the body truncates at two lines, and there is no leading icon slot |
| Rich Korean text | `WeftAnnotatedText(AnnotatedString, role, …, inlineContent, lineBreak)` | a span cannot carry its own line break; the particle policy stays app-side |
| Numeric role with `tnum` | `WeftTextRole.Amount` — body size with tabular figures | one role per text: a figure cannot be bold and tabular at once, so pick `Headline` or `Amount` |
| Icon | none (`material.icons` forbidden) | the one remaining gap: common-code `ImageVector`, or propose `WeftIcon` |

When an answer needs a component the contract does not have, it names that gap and shows the
proposed signature — the user decides whether to take the policy change or ship the composition this
round. A component that is on `main` is simply named and used; it is not proposed again.

## Step 8 — Write the prescription

Always the same ten sections, in the user's language (Korean when the user is Korean), so two ideas
can be compared:

```
1. One-line definition   — who finishes what, when
2. Entry decision        — the single decision made at launch
3. Home archetype        — one of A–F plus the reason (one sentence)
4. Navigation            — tab count/names, back and close policy, deep-link landing
5. Screen inventory      — first run / home / core flow / result / history / settings (one line each)
6. Component stack       — Weft components and tokens per screen (table)
7. Text and number rules — amount, rate, unit, particle, link handling, tnum
8. First-run gates       — per step: required_conds, skip_conds, JIT_perm_coachmark_timing
9. States                — empty / loading / error / offline, one line each
10. Not building         — what this round leaves out
```

A template with worked examples for six domains is in
[references/playbook.md](references/playbook.md).

## Step 9 — Validate before answering

- [ ] The home archetype is one of A–F and the reason names the entry decision, not the feature list.
- [ ] Every screen listed has: top-bar decision, primary action, scroll owner, and its three states.
- [ ] Every overlay in the answer passed the Step 4 table (would a sheet do? would a dialog?).
- [ ] Every first-run step declares `required_conds`, `skip_conds`, and (where it requests a
      permission) `JIT_perm_coachmark_timing`; no permission is requested on the splash or at sign-in.
- [ ] The legal-consent step is separate, mandatory, and does not bundle optional consent.
- [ ] Every Korean string with a number has a unit, a particle decision, and an a11y reading.
- [ ] Every `Weft*` symbol named exists in `:weft-core` at `main`; every gap is named as a gap.
- [ ] No forbidden import (`material*`, `montage`, `miuix`) appears, and each screen has a `@Preview`.
- [ ] The "not building" list is non-empty.

## Sources

Per-claim URLs, what each source establishes, and what is community-derived rather than official:
[references/sources.md](references/sources.md). Cite these when the answer's reasoning is
challenged; do not cite this skill file to the user as evidence.
