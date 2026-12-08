<!-- WEFT_ALLOW_KOREAN: Korean particle, final-consonant, and digit-reading examples are the subject of this file, so the rules below cannot be shown without them. Everything else in this file is English. -->
# Korean text in Compose: `AnnotatedString` deep patterns

The goal is a sentence that looks right, reads right to TalkBack, and does not reflow when a number
changes. Korean makes three of those harder than English: numbers carry units, particles change with
the final consonant, and Hangul line breaking follows its own rules.

This is the one file in the repository that keeps Korean strings: they are the data the rules are
about. Each one is an example, never UI copy for a screen; screen copy is the product's and is
written in the app.

API facts below are checked against the Compose reference (TextStyle, AnnotatedString, LineBreak,
LinkAnnotation) and Android's style-text/style-paragraph guides; see [sources.md](sources.md).

## 1. The model, in one paragraph

`AnnotatedString` = a `String` + `List<Range<SpanStyle>>` (character-level style) +
`List<Range<ParagraphStyle>>` (paragraph-level: alignment, line height, indent) +
`List<Range<Annotation>>` (arbitrary typed data, including `LinkAnnotation`).
`SpanStyle` and `ParagraphStyle` are for `AnnotatedString`; `TextStyle` is what `Text` takes and can
carry `lineBreak`, `platformStyle`, `lineHeightStyle`, `fontFeatureSettings` (Android docs:
"Style text", "Style paragraph"). Build it with `buildAnnotatedString { }`.

## 2. Why not a `Row` of `Text`s

A `Row` of three `Text`s for an amount, a caption and a separator looks identical until:

- the line wraps (each child wraps independently, so the unit can land on the next line alone);
- the baseline differs (different roles have different metrics; `alignByBaseline()` fixes the row,
  not the paragraph);
- TalkBack reads three separate nodes, with pauses and no sentence;
- text selection, copy, and the accessibility "links" menu treat each node separately.

Use one `AnnotatedString` per sentence. Use `Row`/`FlowRow` only for independent elements (chips,
badges, buttons) that are not part of a sentence.

## 3. Recipe: amount + unit + caption, no reflow

```kotlin
@Composable
fun PriceLine(amount: Long, label: String) {
    val theme = LocalWeftTheme.current
    val number = remember(amount) { formatWon(amount) }   // "12,340"
    val text = remember(number, label) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = theme.colors.onSurface, fontWeight = FontWeight.Bold)) {
                append(number)
            }
            withStyle(SpanStyle(color = theme.colors.onSurfaceVariant)) { append("원") }  // the unit token
            append("  ")
            withStyle(SpanStyle(color = theme.colors.onSurfaceVariant)) { append(label) }
        }
    }
    // WeftText cannot take this yet; see §11 for the proposed WeftAnnotatedText.
    BasicText(text = text, style = theme.typography.body.copy(fontFeatureSettings = "tnum"))
}
```

Rules encoded here:

1. **Number and unit are one token.** No space between them, so no break opportunity exists between
   the digits and the unit syllable.
2. **The unit is styled separately** (smaller or muted), but stays in the same `AnnotatedString`.
3. **Style, do not concatenate strings.** Building `"$number$unit"` loses the two-tone treatment;
   `Row` loses the paragraph.
4. **`remember` the built string.** Building an `AnnotatedString` per recomposition in a list is the
   usual cause of janky scrolling.
5. **`tnum`** goes on the `TextStyle` (not on `Text`), and only where numbers stack or change.

If a designer wants a wider gap between number and unit, use a thin space (U+2009) rather than a
normal space — a normal space is a legal line-break point.

**The space before the unit is an app decision, and the market splits.** The 2026-12-08 Play Store
pass (10 apps, 84 screenshots) saw `1,315,750원` and `12,000원` with no space (Toss, Baemin, 29CM),
and `172,576,000 원` with one normal space (KB Star Banking). Both ship; what breaks is one app using
both. Record the choice as `amountSpace: none | thin | normal` in `DESIGN.md`, apply it in the single
formatting function, and keep the number and the unit in the same `AnnotatedString` whichever value
is chosen. Whichever value an app picks, the number and the unit still leave the formatter as one
string: if a column is too narrow for the spaced form, widen the column or use U+2009 — never let the
unit wrap onto the next line alone.

## 4. Korean particles (조사) — the part that breaks apps

Korean particles are selected by the **final consonant (받침) of the preceding syllable**, not by
gender or number:

| Particle pair | After a consonant | After a vowel |
| --- | --- | --- |
| 은/는 | 값**은** · 사람**은** | 나**는** · 커피**는** |
| 이/가 | 기록**이** · 사진**이** | 메모**가** · 나**가** |
| 을/를 | 영수증**을** · 사진**을** | 커피**를** · 나**를** |
| 과/와 | 책**과** | 커피**와** |
| (으)로 | 집**으로** | 서울**로** (ㄹ counts as none) |
| 이에요/예요 | 책**이에요** | 커피**예요** |

The two traps in a mobile UI:

1. **Numbers are read in Korean, not in English.** `1` = 일 (ㄹ final), `2` = 이 (none), `3` = 삼
   (ㅁ), `4` = 사 (none), `5` = 오 (none), `6` = 육 (ㄱ), `7` = 칠 (ㄹ), `8` = 팔 (ㄹ), `9` = 구
   (none), `0` = 영 (ㅇ). So a number ending in 2, 4, 5 or 9 takes the no-consonant form, and one
   ending in 0, 1, 3, 6, 7 or 8 takes the consonant form. Any helper must map digits to their Korean
   reading before checking the final consonant. (Several open libraries do this: JS
   `coxcore/postposition`, Python `pyjosa`, `tossi`, `hangeul`, and the KMP `dev.damu.ktjosa`; see
   sources.)
2. **The particle belongs to the rendered token, not to the variable.** For an amount the particle is
   driven by the unit syllable, not by the last digit: an amount in won ends in a consonant (을),
   while the same number counted in points ends in a vowel (를). If the UI can render either unit,
   decide the particle from the *unit that is on screen*.

Minimal KMP-safe helper (no dependency; about 40 lines, put it in the app's `core` module or as a
policy-approved utility in `:weft-core`):

```kotlin
enum class Josa(val withBatchim: String, val withoutBatchim: String) {
    EUL("을", "를"), EUN("은", "는"), I("이", "가"), GWA("과", "와"), EURO("으로", "로")
}

/** Last Hangul syllable's final consonant index (0 = none), or null for non-Hangul. */
private fun finalConsonant(word: String): Int? {
    val ch = word.trimEnd().lastOrNull() ?: return null
    if (ch.code in 0xAC00..0xD7A3) return (ch.code - 0xAC00) % 28

    // Numerals are read in Korean.
    if (ch.isDigit()) return when (ch.digitToInt()) {
        0 -> 21 /* 영 (ㅇ) */; 1 -> 8 /* 일 (ㄹ) */; 2 -> 0 /* 이 */; 3 -> 16 /* 삼 (ㅁ) */
        4 -> 0 /* 사 */; 5 -> 0 /* 오 */; 6 -> 1 /* 육 (ㄱ) */; 7 -> 8 /* 칠 (ㄹ) */
        8 -> 8 /* 팔 (ㄹ) */; else -> 0 /* 구 */
    }
    return null // Latin or unknown: caller decides (default to the no-consonant form)
}

/**
 * Attaches [josa] to [word], choosing the form from the last syllable.
 * For (으)로, a ㄹ final consonant counts as none.
 */
fun withJosa(word: String, josa: Josa): String {
    val jong = finalConsonant(word) ?: return word + josa.withoutBatchim
    val hasBatchim = if (josa == Josa.EURO) jong != 0 && jong != 8 else jong != 0
    return word + if (hasBatchim) josa.withBatchim else josa.withoutBatchim
}
```

Where to put it in an `AnnotatedString`: **append the particle outside the emphasised span.**

```kotlin
val token = "12,340원"                                        // the rendered amount
val particle = withJosa(token, Josa.EUL).removePrefix(token)   // "을" — from the unit, not the digits
val text = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(token) }
    append(particle)                         // body style, outside the emphasised span
    append(" 결제했어요")                     // the rest of the sentence, product copy
}
```

The emphasised span ends at the number/unit boundary — a bold particle looks like a typo.

**When not to force a particle:** if the value may end in Latin or an emoji, or if the string is
translated, prefer a phrasing that needs no particle (a label plus the amount, as in a receipt line)
over a wrong one. A wrong particle is more visible to Korean readers than a rephrased sentence.

## 5. Links and tappable terms

`ClickableText` is deprecated (Compose 1.7); use `LinkAnnotation` inside an `AnnotatedString`
(developer.android.com/develop/ui/compose/text/user-interactions).

```kotlin
val theme = LocalWeftTheme.current
val terms = buildAnnotatedString {
    append("To continue, agree to the ")
    withLink(
        LinkAnnotation.Clickable(
            tag = "terms",
            styles = TextLinkStyles(
                style = SpanStyle(color = theme.colors.primary, textDecoration = TextDecoration.Underline),
                pressedStyle = SpanStyle(color = theme.colors.primary, fontWeight = FontWeight.Bold),
            ),
            linkInteractionListener = { openTerms() },
        )
    ) { append("terms of service") }
    append(".")
}
BasicText(
    text = terms,
    style = theme.typography.body,
    modifier = Modifier.semantics(mergeDescendants = true) {}, // keeps link annotations from stealing focus order
)
```

In a Korean screen the sentence around the link may need a particle after the link text; put that
particle in the plain span after the link, and keep the link text a noun phrase so its own ending
never has to change.

Rules and known defects:

- **Use `LinkAnnotation.Url` only for real web URLs** (it opens the default handler); in-app
  navigation is `LinkAnnotation.Clickable` with a `tag`, so analytics can name the destination.
- **Meaningful link text** — a short phrase naming the destination, not "here": the TalkBack links
  menu lists link texts out of context.
- **`mergeDescendants = true`** on the `Text` keeps TalkBack's focus order sane; without it, inline
  links can receive focus before the app bar (WCAG 1.3.2 / 2.4.3; documented Google issues).
- **Dark mode:** `TextLinkStyles` is rendered by the system links menu too; a colour that only works
  on white will be unreadable there. Use a theme token that exists in both schemes.
- **Selection vs navigation:** a long press selects; a tap follows the link. Do not attach
  `Modifier.clickable` to the whole `Text` *and* a link — the whole-text click wins and the link
  dies.

## 6. Inline icons and badges

For a small mark inside a sentence (a verified check, a currency glyph, a status dot), use
`InlineTextContent` — it reserves a box on the baseline and keeps the paragraph intact.

```kotlin
val check = InlineTextContent(
    Placeholder(width = 14.sp, height = 14.sp, placeholderVerticalAlign = PlaceholderVerticalAlign.Center)
) {
    Icon(imageVector = CheckVector, contentDescription = null, tint = theme.colors.success)
}

val text = buildAnnotatedString {
    append("Identity verified")                                  // product copy
    appendInlineContent(id = "check", alternateText = "verified")  // altText is what TalkBack reads
}
BasicText(text = text, inlineContent = mapOf("check" to check))
```

- `Placeholder` takes `TextUnit` in `sp`; size it relative to the text (`14.sp` for a 15–16sp body) so
  it scales with font settings.
- `alternateText` is required for accessibility: the state word, not "icon".
- Inline content is **not** tappable like a link. If the badge must be pressable, use a
  `LinkAnnotation.Clickable` with a styled span, or place a real button after the sentence.
- Do not use inline content for a badge that carries the only copy of a status — a screen reader user
  should get the status from text.
- A Korean sentence that continues after the inline badge may need a particle chosen from the badge's
  reading; if so, make the badge the last element of the sentence rather than force a particle onto
  its `alternateText`.

## 7. Line breaking for Korean

`TextStyle(lineBreak = …)` (Compose 1.3+) maps to Android's line-break API:

| Preset | Use |
| --- | --- |
| `LineBreak.Paragraph` | Body copy, descriptions, anything 3 lines or longer — higher-quality, slower breaking |
| `LineBreak.Heading` | Titles and short display text — looser rules, keeps phrases together |
| `LineBreak.Simple` | Text fields — minimal reflow while typing |
| `LineBreak.Unspecified` | Default; do not rely on it for Hangul body |

For finer control (Android only):

```kotlin
val koreanTitle = LineBreak(
    strategy = LineBreak.Strategy.Simple,
    strictness = LineBreak.Strictness.Loose,   // more legal break points for CJK
    wordBreak = LineBreak.WordBreak.Phrase,     // break at phrase boundaries — good for titles
)
```

Practical rules:

- **Never break inside a number+unit.** No space is the simplest guard; if design needs a gap, use
  U+2009 THIN SPACE or U+2060 WORD JOINER instead of U+0020.
- **Headings should not orphan a single syllable.** `LineBreak.Heading` or an explicit `\n` at a
  phrase boundary is better than a one-character last line; check the actual string at the device
  width, not in Figma.
- **Korean has no hyphenation need** but does have characters that may not start a line (closing
  punctuation, percent, some symbols). `Strictness` handles it; do not hand-insert `\n` to avoid it.
- **Two-line captions:** allow 2 lines, then ellipsis; an ellipsis that cuts an amount in half is
  worse than wrapping — give the number its own non-truncating line.

## 8. Vertical rhythm: font padding and line height

- Since Compose 1.6 (`BOM 2024.01.01`), `includeFontPadding` is `false` by default; the
  `PlatformTextStyle(includeFontPadding = …)` switch still exists as a compatibility API but is not
  needed in new code (Android docs; Medium "Fixing Font Padding in Compose Text").
- Use `LineHeightStyle(alignment = Center, trim = Trim.None or Both)` to make the first/last line
  behave like the design tool. `Trim` only works when font padding is off.
- Hangul glyphs are tall; a `lineHeight` below about 1.25× the font size clips ascenders and
  descenders in some fonts. Prefer an `em`-based line height (e.g. `1.4.em`) so the rhythm survives
  font scaling.
- When mixing sizes in one line, `AnnotatedString` shares a baseline automatically; a `Row` needs
  `Modifier.alignByBaseline()`, and even then a Hangul descender can extend below the row's measured
  bottom.

## 9. Tabular figures, and why amounts look unstable without them

`TextStyle(fontFeatureSettings = "tnum")` requests the OpenType tabular-figure set. It matters where
the number changes in place or aligns in a column: a balance, a countdown, a price column, a
percentage. It does **not** belong on prose (tabular digits are wider and open gaps in text).

- The feature is a request: if the font has no tabular digits, it is silently ignored. Test by
  rendering `1111` above `0000`; if the right edges differ, use a font that has them or give each
  digit a fixed-width slot (display numbers only).
- Roboto is tabular by default on Android; many brand faces (SF, Inter, Poppins, DM Sans) are
  proportional or lack the set entirely.
- Equal-width digits do not stop movement when the digit *count* changes (9,999 → 10,000). Reserve
  the widest expected width, or right-align the number.
- In Weft today: `WeftText` takes a role, not a `TextStyle`, so a screen cannot set `tnum`. Declare
  `fontFeature: "tnum"` for the numeric role in `DESIGN.md` and implement it in the design-system
  leaf, or use the proposed `WeftAnnotatedText` (§11). This limitation is already recorded in
  `skills/weft-design-spec/SKILL.md`.

## 10. Signed changes in Korean finance UI

| Convention | Value |
| --- | --- |
| Up | Red, ▲ or + |
| Down | Blue, ▼ or − |
| Flat | Grey, no arrow |

- Add the sign **and** an accessible label; colour alone fails colour-blind users, and the inverse
  of the US convention confuses foreign readers of a Korean screenshot.
- The store evidence shows how easy it is to skip the sign: Banksalad prints income in green and
  spending in black with **no sign at all** and lets colour carry the meaning. Do not copy that part —
  a screen that follows it fails the rule above, and a colour-blind user reads income and spending as
  one column.
- `success`/`error` semantic roles are not the right carrier for price direction: a rise is red and
  "good" for a holder, but red is also an error colour. Add explicit `up`/`down` roles to
  `DESIGN.md`, or map them once in the leaf.
- Percentages take one decimal at most, and the percent sign stays attached.

## 11. Weft gap and the API to propose

The contract exposes `text(text: String, …)` and `WeftText(text: String, role, color, maxLines,
overflow, textAlign)`. `BasicText` in each leaf can already render an `AnnotatedString`; only the
signature is missing. Proposed addition to `:weft-core` (policy change, then every leaf):

```kotlin
@Composable
public fun WeftAnnotatedText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    role: WeftTextRole = WeftTextRole.Body,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    lineBreak: LineBreak = LineBreak.Unspecified,
)
```

and in the interface `WeftDesignSystem`, a sibling `annotatedText(...)`; each leaf implements it as
`BasicText(text = text, style = roleStyle(role).copy(lineBreak = lineBreak, color = resolved),
inlineContent = inlineContent, maxLines = …, overflow = …)`.

Two smaller additions that remove the rest of the friction:

```kotlin
enum class WeftTextRole { Display, Headline, Title, Body, Label, Caption, Amount } // Amount = tnum, numeric
```

and, if the app shows money often:

```kotlin
@Composable
public fun WeftAmount(value: Long, modifier: Modifier = Modifier, signed: Boolean = false, unit: String = "won")
```

Do not work around the gap by importing `Text` from Material in a feature module — the dependency
policy forbids the import and `verifyWeftDependencies` fails. Compose `BasicText` from
`androidx.compose.foundation.text` is an approved foundation, so an app that must ship today can
render rich text with `BasicText` inside a private composable that reads `LocalWeftTheme`; document
that composable as a temporary shim next to the policy change.

## 12. Testing Korean text

| Check | How |
| --- | --- |
| Span ranges | Unit-test the builder: a pure `fun buildPrice(...): AnnotatedString`, then assert the `spanStyles` start/end pairs |
| Particle choice | Table-driven test over the pairs above — a consonant-ending token, a vowel-ending token, a digit ending in 3, a digit ending in 2, a ㄹ-final word with (으)로, and a Latin word |
| Line breaking | Compose UI test or a screenshot at 360dp width with the real string; look for orphan syllables and split units |
| Tabular figures | Screenshot `1111` over `0000`; compare right edges |
| TalkBack | Manual: title first, links in the links menu, amount read with its unit and sign |
| Font scale | 200%: no clipped rows, no truncated CTA label |

`Text` exposes only the plain string to assertions, so a text-based UI test cannot verify styles —
which is why the builder is a separate pure function.
