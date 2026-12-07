/**
 * Text styles of rendered markdown, shared by Live and Preview so both look the
 * same: body 16/26, H1 30/36 bold, H2 22/28 semibold, inline code in Geist Mono 14 on
 * `surfaceRaised`, quotes muted, code blocks in Geist Mono 13/20 (sizes from the mockups).
 *
 * Also the Source-mode (3.2) styles: Geist Mono 13/24, markers `inkFaint`, headings bold.
 */
package org.kurodev.dotnote.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.kurodev.dotnote.core.CodeTokenKind
import org.kurodev.dotnote.core.SpanKind
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotlineColors
import org.kurodev.dotnote.ui.theme.Geist
import org.kurodev.dotnote.ui.theme.GeistMono

@Immutable
class MarkdownStyles(
    val colors: DotlineColors,
) {
    /** Paragraph text. */
    val body = TextStyle(fontFamily = Geist, fontSize = 16.sp, lineHeight = 26.sp, color = colors.ink)

    /** Fenced code (Preview: inside a `surface` box). */
    val codeBlock = TextStyle(fontFamily = GeistMono, fontSize = 13.sp, lineHeight = 20.sp, color = colors.ink)

    /** Source mode: the whole text. */
    val source = TextStyle(fontFamily = GeistMono, fontSize = 13.sp, lineHeight = 24.sp, color = colors.ink)

    /** Size and line height of a heading [level]. */
    fun headingSize(level: Int): Pair<TextUnit, TextUnit> =
        when (level) {
            1 -> 30.sp to 36.sp
            2 -> 22.sp to 28.sp
            3 -> 18.sp to 26.sp
            else -> 16.sp to 26.sp
        }

    fun headingWeight(level: Int): FontWeight = if (level == 1) FontWeight.Bold else FontWeight.SemiBold

    /** A heading as a full text style (Preview). */
    fun heading(level: Int): TextStyle {
        val (size, height) = headingSize(level)
        return body.copy(fontSize = size, lineHeight = height, fontWeight = headingWeight(level))
    }

    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val italic = SpanStyle(fontStyle = FontStyle.Italic)
    val strike = SpanStyle(textDecoration = TextDecoration.LineThrough)
    val inlineCode = SpanStyle(fontFamily = GeistMono, fontSize = 14.sp, background = colors.surfaceRaised)
    val link = SpanStyle(color = colors.ink, textDecoration = TextDecoration.Underline)

    /**
     * Syntax colours in code blocks: a One Dark palette on dark, a GitHub-like one on light.
     * Comments stay `inkFaint` italic so they recede.
     */
    fun code(kind: CodeTokenKind): SpanStyle {
        val dark = colors.bg.luminance() < 0.5f

        fun pick(
            onDark: Long,
            onLight: Long,
        ) = SpanStyle(color = Color(if (dark) onDark else onLight))
        return when (kind) {
            CodeTokenKind.Keyword -> pick(0xFFC678DD, 0xFF8250DF)
            CodeTokenKind.Str -> pick(0xFF98C379, 0xFF1A7F37)
            CodeTokenKind.Comment -> SpanStyle(color = colors.inkFaint, fontStyle = FontStyle.Italic)
            CodeTokenKind.Number, CodeTokenKind.Literal -> pick(0xFFD19A66, 0xFFBC4C00)
            CodeTokenKind.Type -> pick(0xFFE5C07B, 0xFF9A6700)
            CodeTokenKind.Function -> pick(0xFF61AFEF, 0xFF0969DA)
            CodeTokenKind.Property -> pick(0xFF56B6C2, 0xFF0A7C8F)
            CodeTokenKind.Tag, CodeTokenKind.Removed -> pick(0xFFE06C75, 0xFFB3261E)
            CodeTokenKind.Added -> pick(0xFF98C379, 0xFF1A7F37)
        }
    }

    /** A find-in-note hit; the current one stands out. */
    fun findMatch(current: Boolean): SpanStyle =
        SpanStyle(background = if (current) colors.accent.copy(alpha = 0.55f) else colors.inkFaint.copy(alpha = 0.35f))

    /** Markers (`#`, `**`) on the line being edited in Live mode (mockup `#6b6b6b`). */
    val liveMarker = SpanStyle(color = colors.lineStrong, fontWeight = FontWeight.Medium)

    /** Live style of a markdown part (heading size comes from the line, see the Live field). */
    fun live(kind: SpanKind): SpanStyle? =
        when (kind) {
            is SpanKind.Heading -> SpanStyle(fontSize = headingSize(kind.level).first, fontWeight = headingWeight(kind.level))
            SpanKind.Bold -> bold
            SpanKind.Italic -> italic
            SpanKind.BoldItalic -> SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
            SpanKind.Strike -> strike
            SpanKind.Code -> inlineCode
            SpanKind.CodeBlock -> SpanStyle(fontFamily = GeistMono, fontSize = 13.sp)
            SpanKind.LinkText -> link
            SpanKind.LinkUrl, SpanKind.Marker, SpanKind.Rule -> liveMarker
            SpanKind.ListMarker -> SpanStyle(color = colors.inkMuted)
            SpanKind.Quote -> SpanStyle(color = colors.inkMuted)
        }

    /** Source style of a markdown part: markers faint, headings bold, code muted. Nothing is hidden. */
    fun source(kind: SpanKind): SpanStyle? =
        when (kind) {
            SpanKind.Marker, SpanKind.ListMarker, SpanKind.Rule, SpanKind.LinkUrl -> SpanStyle(color = colors.inkFaint)
            is SpanKind.Heading, SpanKind.Bold -> bold
            SpanKind.BoldItalic -> bold
            SpanKind.Code, SpanKind.CodeBlock, SpanKind.Quote -> SpanStyle(color = colors.inkMuted)
            else -> null
        }
}

/** The [MarkdownStyles] for the current theme. */
@Composable
fun rememberMarkdownStyles(): MarkdownStyles {
    val colors = Dotline.colors
    return remember(colors) { MarkdownStyles(colors) }
}
