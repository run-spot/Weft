package run.thespot.weft.core.designsystem

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * Draws [text] with the spans, inline content, and line-break policy it carries.
 *
 * Use this instead of [WeftText] when the string is more than plain text. A screen builds an
 * [AnnotatedString] when it needs a Korean particle chosen by the rendered final syllable, an
 * emphasized price range, a policy link, or an inline badge such as a grade mark or a carrier logo:
 *
 * ```kotlin
 * val amount = buildAnnotatedString {
 *     withStyle(SpanStyle(color = theme.colors.primary, fontWeight = FontWeight.Bold)) {
 *         append("12,000")
 *     }
 *     append(" KRW")
 * }
 * WeftAnnotatedText(amount, role = WeftTextRole.Amount)
 * ```
 *
 * Every design-system leaf draws the same spans with its own text primitive, so switching the
 * installed implementation never changes what the string says.
 *
 * @param role the semantic text style; [WeftTextRole.Amount] adds tabular figures.
 * @param color an explicit colour, or [Color.Unspecified] for the design system's body colour.
 * @param inlineContent placeholders referenced by `appendInlineContent` in [text].
 * @param lineBreak paragraph line-breaking policy, for example [LineBreak.Paragraph] for Korean
 *   prose; [LineBreak.Unspecified] applies the role's own value.
 */
@Composable
public fun WeftAnnotatedText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    role: WeftTextRole = WeftTextRole.Body,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    lineBreak: LineBreak = LineBreak.Unspecified,
) {
    designSystem().annotatedText(
        text = text,
        modifier = modifier,
        role = role,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        inlineContent = inlineContent,
        lineBreak = lineBreak,
    )
}
