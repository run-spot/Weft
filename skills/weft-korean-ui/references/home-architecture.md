# Home and screen-structure decision framework

Scope: the *shape* of an app (what the first screen is, what the frame is, where the secondary
surfaces live). Component-level rules are in [component-decisions.md](component-decisions.md).

Everything here is a choice with a cost. The framework exists so the cost is named before the screen
is built, not after the first usability test.

Sample copy and diagram labels are English because tracked repository text must be English; a Korean
screen uses Korean copy of the same shape.

## 0. The one axis that decides most of it

> **At entry, is the user's decision made from information that is on the screen, or from
> information that must stay visible while they choose?**

- On the screen, one decision → **A. single-CTA / one-input**.
- On the screen, several jobs → **B. hub**.
- Behind the screen, a body of content → **C. feed**.
- Behind the screen, a place or route → **D. map + persistent sheet**.
- Behind the screen, a state to watch over time → **E. dashboard**.
- Behind the screen, a partner (an assistant, an agent) → **F. conversation**.

The archetype is about the *surface*, not the feature set. A commerce app can be a hub at the root
and a feed in one tab; the tab is then a surface choice inside a B frame.

**What the 2026-12-08 store pass put behind each archetype.** Ten Korean apps on the Play Store
(`hl=ko&gl=KR`, 84 unique screenshots) covered A, B, C, D and E, and **F zero times**
(`Type_F=0`): A Toss (balances and accounts, one tap per row); B KB Star Banking's 3×3 tile hub,
Baemin's 4.5-column brand grid, Shinhan's product tabs; C 29CM's editorial feed and Musinsa's
3-column ranking grid; D Kakao Map and Kakao T, six screens on a non-modal sheet; E Banksalad's
asset report (hero number, combo chart with a tooltip, two mini-visualisation tiles). F stays in the
framework because the product shape exists, but the Korean consumer market in this evidence has not
shipped one on its store page — say so when recommending it.

Two limits of that evidence apply to every archetype: store screenshots are marketing crops of
success states, so loading, empty, error and pre-login screens are absent by construction; and the
bottom bar is cut in 8 of the 10 apps, so anything about the bar is `unverified_in_store_screenshots`.

## A. Single-CTA / one-input home

**Choose when:** one dominant job; the user can name it before opening the app; the job takes at most
two inputs; the outcome is visible immediately (a transfer amount, a scan, a timer).

**Reference:** Toss. Its first screen held only the amount field; when Toss added more services to
that screen, usage of the new services did not move, and the shipped design hid even the recipient
behind the amount (toss.im/tossfeed/article/importance-simplicity). Toss codifies it as the product
principle `One Thing` — "each page should deliver a single, clear core message"
(toss.im/tossfeed/article/tossproductprinciples).

**Layout skeleton**

```
┌─────────────────────────────┐
│  status strip (optional)    │  ← 1 line: greeting or balance, small
│                             │
│  [ the single input ]       │  ← huge, focused on entry
│  helper caption             │
│                             │
│  recent / suggestion list   │  ← the only secondary content, scrolls
│                             │
│  ─────────────────────────  │
│  [ Primary CTA full width ] │  ← sticky only if the input can be long
└─────────────────────────────┘
```

**Weft shape**

```kotlin
@Composable
fun TransferHomeScreen(state: TransferState, onAmount: (String) -> Unit, onSend: () -> Unit) {
    val theme = LocalWeftTheme.current
    WeftScaffold(
        topBar = { WeftTopBar(title = "Transfer") },
        bottomBar = {
            // Montage already applies the window insets to the bars; the Material3 and MIUIX
            // leaves do not, so this padding is a no-op on Montage and required on those two.
            Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(theme.spacing.lg)) {
                WeftButton("Send", onClick = onSend, enabled = state.canSend, modifier = Modifier.fillMaxWidth())
            }
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState())) {
            WeftText("How much would you like to send?", role = WeftTextRole.Headline)
            Spacer(Modifier.height(theme.spacing.xl))
            WeftTextField(
                value = state.amountText,
                onValueChange = onAmount,
                placeholder = "0",
                modifier = Modifier.fillMaxWidth(),
            )
            WeftText(state.helper, role = WeftTextRole.Caption, color = theme.colors.onSurfaceVariant)
        }
    }
}
```

Notes that make it work in practice:

- Focus the field on entry and open the **number** keyboard; a Korean IME on an amount field is a
  bug (Toss counts it as one of its signup defects — toss.tech/article/toss-signup-process).
- If the input has a fixed length (resident registration number, verification code), drop the CTA and
  submit when full (toss.tech/article/4-ways-for-minimum-input).
- Secondary content sits **below** the input and scrolls; it must never push the input down.

**Anti-pattern:** a single-CTA home with a tab bar. If there are tabs, the user has more than one
job and the archetype is B.

## B. Hub / service grid

**Choose when:** several jobs per session; intent is "do something, show me what I can do"; the
brand's breadth is part of the value (finance, delivery, super-apps).

**References:** Baemin's main home keeps food categories as the anchor and turns services into
cards, after the team found that mixing categories and service badges made both unreadable
(brunch.co.kr/@slowmslife/33). Korean banking apps ship a "quick home" variant of the same idea
(KB Star Banking's quick home, Shinhan SOL — uibowl's real-time popularity list, 2026-12-08).

**Layout skeleton**

```
┌─────────────────────────────┐
│  status strip: who/balance  │
│  [ primary job card ]       │  ← 1 card, full width, the one action used most
│  [ quick actions ×3~4 ]     │  ← icon+label, equal weight
│  section title       More › │
│  [ service cards ×2 grid ]  │
│  ... scrolls ...            │
├─────────────────────────────┤
│  tab  tab  tab  tab  tab    │  ← ≤5
└─────────────────────────────┘
```

**Rules**

- One **primary job card** at the top; a hub without hierarchy reads as an app directory. Toss's
  failure mode is the cautionary case: more entries did not produce more usage.
- Groups are named and separated (`WeftDivider`, section header `WeftText(Label)`), 3–6 items per
  group. A group of 8+ belongs on its own screen.
- A grid item is icon + at most 6-character label; if the label needs a sentence, it is a card.
- The tab bar carries 3–5 destinations, one of which is Home. Badges: at most 2 tabs.

**Weft shape:** `LazyColumn` whose items are `WeftCard(onClick = …)`, a `Row` of 3–4 quick actions,
and section headers; the tab bar is composed (see
[weft-mapping.md](weft-mapping.md)) or proposed as `WeftBottomNavigation`.

**Anti-pattern:** a hub where every card is the same size and colour, so the primary action is
indistinguishable from an ad banner.

## C. Feed / editorial

**Choose when:** the product's value is a body of content the user browses (commerce discovery,
community, media, curation); the entry decision is "show me something worth my attention".

**References:** Musinsa's main screen: black top tab + white monochrome, large product photography,
AI ranking/keyword chips layered above the list, a floating gender filter and chip filter, and
option/purchase steps continuing in bottom sheets so the flow never leaves the list (uibowl Pro
analysis, uibowl.io/name/%EB%AC%B4%EC%8B%A0%EC%82%AC). 29CM and similar curation apps sit in the
same family; uibowl counts 161 curation and 881 discovery screens in its archive
(uibowl.io/explore).

**Layout skeleton**

```
┌─────────────────────────────┐
│  thin top bar: title  🔍  🛒 │
│  [ chips: filter row ]      │  ← horizontal, sticky
│  [ feature card / banner ]  │
│  [ card ] [ card ]          │  ← 2-col or 1-col with big image
│  ... infinite ...           │
│         (floating filter)   │  ← only when filters are the main tool
├─────────────────────────────┤
│  tab  tab  tab  tab  tab    │
└─────────────────────────────┘
```

**Rules**

- The filter layer is the screen's control surface, and **inline first**: chips for quick filters and
  a dropdown per multi-option control in the list header, sort next to the result count. The
  2026-12-08 store pass saw no modal filter sheet in 10 apps — 29CM (`583 items … newest ⌄` plus
  chevron chips), Musinsa (chip row + four inline dropdowns), Kakao Map (chip row + a rank/distance
  toggle) and Baemin (a `default order` text button) all keep it inline. A bottom sheet is for a
  control set that cannot fit one row, and for option pickers inside a product (Baemin opens coupons
  and time pickers as sheets and dialogs — techblog.woowahan.com/24165).
- A sticky CTA fights the feed. If a "view cart" bar is needed, make it a **state bar** that
  appears only when the cart is non-empty (Baemin's minimum-order bar pattern:
  techblog.woowahan.com/26379).
- Images carry the layout; text overlays must survive a light photo (gradient scrim, not a shadow).

**Anti-pattern:** a feed whose first viewport is entirely chrome (search + 3 banners + tabs) — the
user cannot tell what the content is.

## D. Map + persistent sheet

**Choose when:** the decision depends on place, distance, route, or arrival time; the map is the
product's context and must stay visible while the user chooses.

**References:** Naver Map's Smart Around is a **non-modal** bottom sheet over the map: the map stays
interactive, the sheet collapses when the map is tapped, and it expands to the search bar on scroll;
the tab bar is Nearby / Saved / Transit / Navigation / My (brunch.co.kr/@bydot/4). Kakao Map puts its
functions in the sheet menu; Kakao T models each trip step as a **sheet height** rather than a new
page (community DESIGN.md for Kakao T: "state over navigation", one yellow CTA per screen —
uiskillbook.com/design-md/kakaot; community-derived, treat as a design reading, not brand spec).
A UI study of Naver Map, TMAP, SOCAR and Airbnb reaches the same conclusion: the sheet shows the
primary information first and reveals the rest on drag (studiodebbbie.tistory.com, bottom-sheet
research).

**Layout skeleton**

```
┌─────────────────────────────┐
│  [ search / status pill ]   │  ← floating over the map
│                             │
│         MAP (full bleed)    │
│                             │
├─────────────────────────────┤
│  ─ handle ─                 │
│  title line + key metric    │  ← collapsed: only what decides
│  [ primary CTA ]            │
│  (expanded: list, filters)  │
└─────────────────────────────┘
```

**Rules**

- **Non-modal** by default: the map must remain draggable/tappable. A modal sheet over a map hides
  the very information the user opened the app for.
- Three states: collapsed (decision line + CTA), half (list of 2–3 candidates), expanded (full list
  + filters). The handle is the affordance; a chevron-only button is not.
- The sheet is where state lives: trip stage, selected place, route summary. Do not push a new
  route for each stage of the same task.
- Controls that must not move with the sheet (locate-me, layers, sort) float on the map's top-right.
- Weft has no persistent-sheet component; `WeftBottomSheet` is modal. Ship the composition or take
  the proposed `WeftPersistentSheet` (see the mapping reference).

**Anti-pattern:** a map home where the first thing the user must do is dismiss a modal sheet to see
the map.

## E. Dashboard / record

**Choose when:** the user returns to check a state or a history (assets, spending, health, drives,
deliveries); the primary action is often *reading*, not doing.

**References:** uibowl's archive holds 266 statistics/report and 957 history screens, one of its
largest pattern groups (uibowl.io/explore); TDS ships `TableRow`, `BarChart`, `ProgressBar`,
`ProgressStepper` for the same job (tossmini-docs.toss.im/tds-mobile/llms.txt).

**Layout skeleton**

```
┌─────────────────────────────┐
│  period selector (segmented)│
│  [ hero metric + delta ]    │
│  [ chart card ]             │
│  section title              │
│  row  amount →              │  ← right-aligned, tabular
│  row  amount →              │
└─────────────────────────────┘
```

**Rules**

- **One hero number** per screen; the rest is context. Two competing hero numbers means two screens.
- Period/segment control sits above the metric and changes it in place — do not navigate to a
  filter screen for three options.
- Deltas carry a sign and a direction colour (Korean market: red up, blue down), plus a text label;
  never colour alone.
- Rows are read as a table: right-aligned amounts, tabular figures, one unit in the header.

**Anti-pattern:** a dashboard of equal-weight cards (a "widget wall") with no hero metric — the user
cannot answer "am I okay?" in one glance.

## F. Assistant / conversation

**Choose when:** the product's job is a dialogue or an open-ended request; the answer is generated,
not browsed.

**References:** uibowl indexes 268 AI-pattern screens and 128 chatbot screens; SEED gives AI loading
its own skeleton tone (`magic`) so generated content is visually distinct from fetched content
(seed-design.io/llms/components/skeleton.txt); TDS separates user and partner messages with `Bubble`
(tossmini-docs.toss.im/tds-mobile/llms.txt).

**Layout skeleton**

```
┌─────────────────────────────┐
│  title            ⋯        │
│  [ assistant message ]      │
│  [ user message ]           │
│  [ suggestion chips ]       │  ← only before/after an answer, not always
├─────────────────────────────┤
│  [ composer        ][send]  │  ← imePadding
└─────────────────────────────┘
```

**Rules**

- The composer is the home. Nothing above it competes for the first tap except suggestions.
- Streaming answers show structure early (headline, first lines) and their skeletons are the AI
  tone, not the neutral one.
- Every assistant claim that changes state (an order, a booking, a send) gets a **confirmation
  surface** — a card with the actual terms — before it executes.
- Long answers scroll; the composer stays pinned and above the keyboard.

## Domain → recommended skeleton

| Domain | Home | Navigation | Secondary surfaces |
| --- | --- | --- | --- |
| Utility (timer, scanner, converter) | A | none or 1 screen | settings as a sheet |
| Fintech / payment | A for the transfer job inside B (accounts hub) | tabs: Home / History / Benefits / All | sheet for amount/account choice, dialog for confirmation |
| Mobility / map | D | tabs: Home / Saved / History / My | persistent sheet states, inline chips and dropdowns for filters |
| Commerce | C at the root, B for the service area | tabs: Home / Categories / Cart / My | inline sort dropdown + chips, sheet for options, state bar for cart |
| Community / record | C (feed) or E (record) | tabs: Feed / Discover / Alerts / My | full-screen composer, sheet for report/block |
| AI assistant | F | 1 surface + history drawer | sheet for model/settings, card for confirmations |
| Delivery / local service | B + D hybrid (list + map toggle) | tabs: Home / Search / Orders / My | sheet for store detail, state bar for minimum order |

A hybrid is allowed only when the toggle between list and map is **one visible control** and both
surfaces share the same selection state. Two separate homes for the same job is a bug.

## What each archetype costs

| Archetype | Cost paid by the user | When the cost is worth it |
| --- | --- | --- |
| A | Cannot see other capabilities | One job dominates the product's value |
| B | Must choose at entry; hierarchy is hard to maintain | Several jobs, frequent switching |
| C | Needs content volume; poor empty state | Content is the product |
| D | Map is data-heavy; battery/permissions; sheet states are complex | Place/time is the decision |
| E | Passive; needs a reason to return | Ongoing state matters |
| F | Trust and error cost; latency is visible | The job is open-ended |

If the honest answer is "we do not know which job dominates", ship A or C for the first release and
measure; a hub built on a guess hides which job mattered.
