# Sources and what each one establishes

Collected 2026-12-08 (KST). "Type" matters: an official design-system page is a rule; a product
article is a first-party account of a decision; a community file is someone's reading of a UI and is
used only as a hypothesis.

Service names are transliterated and Korean-language URLs are percent-encoded, because tracked
repository text must be English; both still point at the same page.

## Korean UI archives

| Source | Type | Establishes | Limits |
| --- | --- | --- | --- |
| https://uibowl.io/explore | archive index | 62 app patterns with live counts (home 998, detail 1368, history 957, settings 994, search 767, statistics/report 266, AI 268, map/nearby 113, curation 161, discovery 881), 36 components, 30 category types | Counts change daily; free tier shows the latest 3 screens per filter |
| https://uibowl.io/name/%EB%AC%B4%EC%8B%A0%EC%82%AC?date=2026-12 | archive, Pro analysis | Musinsa main: black top tab + white monochrome, large product photography, AI ranking/keyword chips over the list, floating gender filter + chip filter, options and checkout continuing in bottom sheets, attendance/quiz missions; 8.387 million MAU | One curator's reading, not the product's own spec |
| https://uibowl.io/name/%EB%8B%B9%EA%B7%BC?date=2026-12 | archive, user comments | Karrot: 19.5 million MAU; GPS/current location as identity ("no location, no trade") | Comments are user opinion |
| https://uibowl.io/ (realtime popular list, 2026-12-08) | archive | KB Star Banking's quick home, Shinhan SOL pre-login, LaundryGo pickup request, and Jipjikyeo curation are the current most-viewed Korean screens | Popularity is not best practice |
| https://uibowl.io/self-contents/cmegc0bn50001l104cvl3unge | uibowl article (2025-08-18) | The archive's model: search across service screens, 36 components, 48 patterns; only App-Store-released services are curated | Product marketing |

Method note: uibowl exposes per-service pages with a Pro curator summary, per-screen component tags
(e.g. an "AI ranking analysis" tag), pattern counts per service, MAU, and a date selector for UI
history. That history is the archive's differentiator: it keeps older UI versions, so a pattern
change can be compared rather than guessed.

## Play Store screenshots (2026-12-08)

| Source | Type | Establishes |
| --- | --- | --- |
| `play.google.com/store/apps/details?id=…&hl=ko&gl=KR` for 10 apps — 29CM `com.the29cm.app29cm`, Musinsa `com.musinsa.store`, Banksalad `com.rainist.banksalad2`, Kakao T `com.kakao.taxi`, Kakao Map `net.daum.android.map`, Toss `viva.republica.toss`, Baemin `com.sampleapp` (the package really is `com.sampleapp`; the store title is "Baemin"), Karrot `com.towneers.www`, KB Star Banking `com.kbstar.kbbank`, Shinhan SuperSOL `com.shinhan.sbanking`; each page's `last updated` date 2026-11-22 to 2026-12-07 | screenshots published by the app itself, read at 1080×1920 | 84 unique store screenshots opened by eye: home archetypes A–E present and **F absent**; five search entries; five chip selection states; four sort entries and **zero modal filter sheets**; six screens in 4 apps on a **non-modal persistent sheet**; five CTA placements and **zero bottom fixed full-width CTA bars**; per-app won spacing (`1,315,750` no space vs `172,576,000` plus space) and colour-only income/spending signs (Banksalad); bottom tabs of 5 in 29CM and Karrot only; list densities 2-column, 3-column ranking, 4.5-column brand grid, 3×3 tile hub |
| The same set as a limit | — | Marketing crops of success states: the bottom bar is cut in 8 of the 10 apps, there is no pre-login or onboarding screen, and no empty, loading or error state. A missing element is `unverified_in_store_screenshots`, never a negative finding |

How it was collected: page HTML with a Korean `Accept-Language`, the `alt="screenshot i/n"` image
URLs, the `=w1080` originals downloaded and opened as images; no app was installed and no screen
beyond the store page was seen. Screenshots repeat themselves (Kakao Map publishes 29 frames of 8
real screens, Baemin 21 of 7), which is why the count says unique.

## Toss (TDS, Toss Tech, Toss Feed)

| Source | Type | Establishes |
| --- | --- | --- |
| https://toss.im/tossfeed/article/importance-simplicity (2018-06-19) | first-party | Simplicity as the product principle: one button per step; warning only after a mistake; first screen = amount field only; adding services to home did not change usage, and the final design hid even the recipient |
| https://toss.im/tossfeed/article/tossproductprinciples | first-party | The 10 principles: Casual Concept, Simple Policy, Value First, Clear Action, Context Based, Easy to Answer (3-second questions), Explain Why, One Thing, No More Loading, Minimum Features |
| https://toss.tech/article/toss-signup-process (2022-09-20) | first-party | `1 thing for 1 page`; the signup defect list (CTA pushed down by the keyboard, a hidden carrier field, wrong keyboard type); reverse-stacked auto-appending fields; UT showed users did not notice the reverse order |
| https://toss.tech/article/4-ways-for-minimum-input | first-party | Remove the CTA for a single choice or a fixed-length input; set the right keyboard; enter with focus so the field is already active |
| https://toss.tech/article/mydoc (2023-09-03) | first-party | The cost model behind Simplicity — cognitive, psychological and labour cost — and the principle checklist used to judge a screen |
| https://tossmini-docs.toss.im/tds-mobile/llms.txt (+ per-component `llm.txt`) | official design system | TDS Mobile's 67 documents: components (Top, BottomCTA, BottomSheet, Dialog, ListRow, Skeleton, Toast, SegmentedControl, TableRow, BarChart, …), Foundations (Colors, Typography), Hooks (`useBottomSheet`, `useDialog`, `useToast`) |
| https://tossmini-docs.toss.im/tds-mobile/components/top/llm.txt | official design system | Top anatomy: title (28sp), subtitleTop/subtitleBottom (paragraph, text button, selector, badges), right slot, lower slot (button, 2-button CTA), a11y roles |
| …/components/BottomCTA/check-first/llm.txt | official design system | BottomCTA is fixed to the bottom "so it stays reachable through long scrolls and keyboard input"; FixedBottomCTA = `fixed = true`; Single vs Double |
| …/components/BottomCTA/Double/llm.txt | official design system | `leftButton` / `rightButton`; safe-area padding; `hideOnScroll` opt-in; do not animate `opacity`/`bottom` with the keyboard |
| …/components/ListRow/list-row-overview/llm.txt | official design system | Row anatomy left/contents/right; vertical padding 8/12/16/24dp; horizontal 20/24dp; `indented` divider; `withArrow`; row-shaped loader |
| …/components/Dialog/dialog/llm.txt | official design system | AlertDialog (one button, acknowledge) vs ConfirmDialog (two buttons, choose) |
| …/components/button/llm.txt | official design system | Sizes small→xlarge, `fill`/`weak` variants, `inline`/`block`/`full` width, loading keeps width, a11y (`aria-busy`) |

## Karrot SEED (Karrot's design system)

| Source | Type | Establishes |
| --- | --- | --- |
| https://seed-design.io/components/llms.txt | official design system | Component inventory incl. Bottom Navigation, Bottom Sheet, Action Button, Chip, Dialog, Alert Dialog, Snackbar, Skeleton, Result Section, Top Navigation, List, Field, Segmented Control, Content Placeholder, Scroll Fog |
| https://seed-design.io/llms/components/top-navigation.txt | official design system | Root vs Standard types; back vs close table (history/hierarchy, discard semantics); right slot at most 2 icons recommended (3 max), 1 text button; overflow → more + Menu Sheet; title single line; scroll keeps the bar fixed |
| https://seed-design.io/llms/components/bottom-navigation.txt | official design system | At most 5 tabs; label at most 5 Korean characters; no font scaling in the bar; badge on at most 2 tabs, 99+ cap; fill-style icons only |
| https://seed-design.io/llms/components/dialog.txt | official design system | Dialog Level 3 above Drawer/Sheet Level 2; pauses the flow; max height 80%; fixed header/footer, body scroll, scroll fog; do not offer header `✕` and footer cancel together; responsive: dialog at 768px and above, sheet below |
| https://seed-design.io/llms/components/snackbar.txt | official design system | 4s default, pause on touch, one at a time; action 1–2 words, specific ("Undo"); not for decisions or persistent warnings |
| https://seed-design.io/llms/components/action-button.txt | official design system | One high-emphasis button per screen; variants table; dismiss pair at 3:7; never 4+ side by side; chip vs action button distinction |
| https://seed-design.io/llms/components/skeleton.txt | official design system | Skeleton shows shape, Progress Circle shows activity; radius 8 text / 16 card / 9999 avatar; `magic` tone for AI content |
| https://seed-design.io/llms/components/result-section.txt | official design system | Empty/success/error anatomy (asset, title, description, buttons); large vs medium; failure actions (back / close / return / retry) |
| https://seed-design.io/react/components/bottom-sheet | official docs | Bottom sheet anatomy (`BottomSheetContent/Body/Footer`), `headerAlign`, `showHandle`, max height, close threshold 0.25 |
| https://seed-design.io/patterns/llms.txt | official design system | Loading and Safe Area pattern guides |

## Baemin / Woowa Brothers

| Source | Type | Establishes |
| --- | --- | --- |
| https://techblog.woowahan.com/26379/ (2026-06-26) | first-party | The minimum-order bar = a **snackbar-shaped status bar** inside the store screen, introduced to remove the browse↔cart backtracking; four A/B phases and their lessons; status bar as "result window", sub-board as "guide window" |
| https://techblog.woowahan.com/24165/ (2025-11-18) | first-party | Native tab bar over web content; dialogs and bottom sheets must render above native chrome (floating webview); sort selection sheet; popup layering |
| https://brunch.co.kr/@slowmslife/33 (2021-11-26) | talk summary | Baemin home redesign: keep food categories as the anchor, turn services into cards, three candidate layouts, why the category-badge-first version shipped |
| https://techblog.woowahan.com/15268/ (2023-11-30) | first-party | Service-home consistency inside one app; unit-price and shipping-method labels as the differentiating UI |

## Maps and mobility

| Source | Type | Establishes |
| --- | --- | --- |
| https://brunch.co.kr/@bydot/4 (2024-10-02) | UI analysis | Naver Map Smart Around: **non-modal** bottom sheet over the map, collapses on map tap, expands to the search bar on scroll; tab bar Nearby/Saved/Transit/Navigation/My; search filters with a "see N results" CTA; place detail in a sheet |
| https://studiodebbbie.tistory.com (2023-01-23) | UI research | Sheet patterns across Naver Map, TMAP, SOCAR and Airbnb: primary info on top, drag for detail; SOCAR keeps the list fixed above the map; sort controls move outside the sheet |
| https://todayis1jun.tistory.com (2025-05-19) | UI comparison | Naver Map = information exploration (search, Smart Around, weather); Kakao Map = current-location real-time action, functions in the bottom sheet menu |
| https://www.uiskillbook.com/design-md/kakaot | **community** file (MIT repo) | Kakao T reading: map-first, one yellow CTA, trip state as sheet heights, 20px sheet padding, sheet radius 20, handle 36×4 — used as a hypothesis, not as brand spec |

## Korean text, Compose, and library facts

| Source | Type | Establishes |
| --- | --- | --- |
| https://developer.android.com/develop/ui/compose/text/style-text | official | `AnnotatedString` = text + `SpanStyleRange` + `ParagraphStyleRange`; `buildAnnotatedString`; `withStyle`; `fromHtml` + `TextLinkStyles` |
| https://developer.android.com/develop/ui/compose/text/style-paragraph | official | `ParagraphStyle`; `includeFontPadding` false since BOM 2024.01.01; `LineHeightStyle` alignment/trim; `LineBreak` Simple/Heading/Paragraph and custom Strategy/Strictness/WordBreak |
| https://developer.android.com/reference/kotlin/androidx/compose/ui/text/style/LineBreak | official API | Presets and their intended use; `Strictness` for CJK line-break rules; `WordBreak.Phrase` for titles |
| https://developer.android.com/develop/ui/compose/text/user-interactions | official | `LinkAnnotation.Url` / `Clickable`, `withLink`, custom `LinkInteractionListener`; `ClickableText` deprecated |
| https://developer.android.com/develop/ui/compose/quick-guides/content/support-multiple-links | official | Multiple links in one string via `withLink(LinkAnnotation.Url(url, TextLinkStyles(...)))` |
| https://github.com/cvs-health/android-compose-accessibility-techniques | engineering guide | `mergeDescendants = true` to keep link annotations from stealing focus order (WCAG 1.3.2/2.4.3, Google issues); `pushLink` does not internationalize; Text exposes only plain text to tests |
| https://medium.com/androiddevelopers/fixing-font-padding-in-compose-text-768cd232425b | official Android Developers blog | `PlatformTextStyle(includeFontPadding = false)` history; `LineHeightStyle` trim behaviour |
| https://stackoverflow.com/questions/68991690 | community, verified by docs | `fontFeatureSettings = "tnum"` belongs to `TextStyle` (not `Text`); tabular figures for changing numbers |
| https://stackoverflow.com/questions/75832996 | community | `includeFontPadding` un-deprecated; default false from Compose 1.6.0-alpha01 |
| https://github.com/coxcore/postposition | library | Korean particle selection from the final consonant; digits read by their Korean reading; the locative pair treats a ㄹ final consonant as none |
| https://github.com/kimsehwan96/pyjosa · https://github.com/what-studio/tossi · https://pypi.org/project/hangeul/ | libraries | Same rule set; tossi adds parenthesis/punctuation handling and a dual-form fallback when the reading is unknown |
| https://github.com/damu-u/ktjosa | KMP library | The same helper exists for Kotlin Multiplatform (`dev.damu.ktjosa:ktjosa`), JVM/iOS/JS/wasmJs — an option only if the dependency policy is changed |

## Weft (code facts, not claims)

| Path (repo `run-spot/Weft`, `main@58951d4`) | Establishes |
| --- | --- |
| `weft-core/src/commonMain/kotlin/run/thespot/weft/core/designsystem/WeftDesignSystem.kt` | The append-only contract: `provideTheme`, `theme`, `scaffold`, `bottomSheet`, `dialog`, `snackbar`, `text`, `button`, `textField`, `switch`, `card`, `topBar`, `divider`, `surface`, and since PR #74/#76/#79/#80 `annotatedText`, `listItem`, `chip`, `skeleton`, `stateView`, `bottomNavigation` |
| `…/WeftComponents.kt` | Public `WeftText/WeftButton/WeftTextField/WeftSwitch/WeftCard/WeftScaffold/WeftTopBar/WeftDivider/WeftSurface` signatures; `WeftTextRole`, `WeftButtonVariant` |
| `…/WeftOverlays.kt` | `WeftBottomSheet` (delegates to the leaf), `WeftDialog`, `WeftSnackbar`, `WeftSnackbarHost`, `WeftSnackbarState.show(message, actionLabel, duration, action)`, durations 4s/10s/indefinite |
| `…/WeftItems.kt`, `…/WeftNavigation.kt`, `…/WeftStates.kt`, `…/WeftPersistentSheet.kt`, `…/WeftAnnotatedText.kt` | `WeftListItem(headline, supporting, leading, trailing, showsChevron, divider, onClick)`, `WeftChip(label, selected, onClick, enabled)`, `WeftBottomNavigation(items = 2..5)` + `WeftNavItem(label, icon: ImageVector)`, `WeftSkeleton(modifier)`, `WeftStateView(title, body, two actions)`, `WeftPersistentSheet(expanded, onExpandedChange, peekHeight = 96.dp)`, `WeftAnnotatedText(AnnotatedString, role, inlineContent, lineBreak)` |
| `…/WeftTokens.kt` | `WeftColors` roles, `WeftTypography` roles, `WeftSpacing` 2/4/8/12/16/24/32, `WeftShapes` small/medium/large/pill, and `WeftTextRole.Amount` — the seventh role, body size with `fontFeatureSettings = "tnum"` |
| `weft-designsystem/montage/…/MontageDesignSystem.kt` | Top bar = 56dp fixed, single-line `title1Bold`; card 16dp/16dp padding; sheet = scrim + outside-tap dismiss + 20dp radius + 20dp padding, **no `BackHandler`**; dialog width ≤560dp with dismiss-then-confirm; scaffold applies the top and side insets to its own `Column` and keeps a `bottomBar` on the window's bottom edge, passing the content `PaddingValues(bottom = bottom bar height)` (PR #92), so the bar needs its own `navigationBarsPadding()` and the content must apply the bottom padding; the list row is `WantedListCell` (20dp content inset), the chip is `WantedChip` (solid when selected), the skeleton is `WantedSkeletonRectangle`, the state view is `WantedFallbackView`, and the bottom bar is drawn by the leaf (56dp above the bottom-app-bar inset) because Montage publishes the inset but no bar |
| `weft-designsystem/material3/…/Material3DesignSystem.kt` | `Scaffold` with `contentWindowInsets` given to the content only (the app pads the bars); `bottomSheet` = `ModalBottomSheet` (back and drag dismiss); `topBar` = `TopAppBar` (its own height) |
| `weft-designsystem/miuix/…/MiuixDesignSystem.kt` | `MiuixScaffold`, same inset shape as Material3; `bottomSheet` = `OverlayBottomSheet`; `topBar` = `MiuixTopAppBar` |
| `demo/demo-core/…/DemoComponents.kt`, `…/DemoIcons.kt` | `DemoPage` = the working large-title page pattern: `WeftScaffold(topBar = WeftTopBar(...))`, back as a `WeftButton(Text)`, scrolling panel, plus `DemoSection`/`DemoInset` (PR #84) for a page that gives up its inset to the design system's own edge-to-edge rows; `DemoIcons` is the app-side `ImageVector` set a `WeftBottomNavigation` needs |
| `harness/dependency-policy.json` | Forbidden direct dependencies and import prefixes: `run.thespot.montage.`, `androidx.compose.material(3).`, `org.jetbrains.compose.material(3).`, `top.yukonga.miuix.` — which also rules out `androidx.compose.material.icons.*` |
| `skills/weft-ui/SKILL.md`, `skills/weft-design-spec/SKILL.md` | The house rules this skill extends; the design-spec skill already records the missing tabular-figure switch on `WeftText` |

## What is still unverified

- Whether Montage's `WantedTypography` faces ship `tnum` digits — needs a device render of `1111`
  over `0000`; if not, the numeric role must use a different face or fixed digit slots.
- Whether `Modifier.clickable` in a Montage-only build shows any press indication (foundation's
  default indication) — still open for a hand-composed surface (a search-field pill, an inline
  filter strip); rows, chips and the bottom bar now take their press state from the leaf.
- The exact CTA height and corner radii of Montage's `WantedSolidButton` (not read from the artifact;
  only that `WeftButton` delegates to it).
- 29CM, Banksalad and the Kakao apps were first referenced by category (uibowl counts) and general
  knowledge; the 2026-12-08 store pass then opened 6, 6, 8 and 29 of their store screenshots and the
  claims above cite those screens. What is still unverified for them is anything the store does not
  publish: onboarding, the bottom bar (cut), the contents of a filter sheet, and the exact behaviour
  of a dropdown. Do not extend a screen-level claim past the screen it came from.
- Kakao T colour values come from a community file; treat `#FEE500` and the "one yellow CTA" rule as
  a plausible design reading, not brand-owned specification.
