/**
 * LaTeX math in Preview, drawn by AndroidMath (`MTMathView`, a native renderer: no WebView).
 * The formulas were taken out of the note before Markdown parsing (core MathText) and left
 * markers in the text; here a block marker becomes a [MathBlock] and inline markers become
 * pieces of a [MathAwareText].
 */
package org.kurodev.dotnote.ui.editor

import android.content.Context
import android.view.View
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.viewinterop.AndroidView
import com.agog.mathdisplay.MTMathView
import org.kurodev.dotnote.core.MathText
import org.kurodev.dotnote.ui.theme.Dotline

/** The note's formulas, by index (a marker's number), for the blocks deep in the tree. */
internal val LocalFormulas = compositionLocalOf { emptyList<MathText.Formula>() }

internal object PreviewMath {
    /** An `MTMathView` for [latex] in [color], [sizePx] tall type; display (block) or text (inline) style. */
    fun view(
        context: Context,
        latex: String,
        sizePx: Float,
        color: Int,
        display: Boolean,
    ): MTMathView = MTMathView(context).apply { set(latex, sizePx, color, display) }

    fun MTMathView.set(
        latex: String,
        sizePx: Float,
        color: Int,
        display: Boolean,
    ) {
        if (this.latex != latex) this.latex = latex
        fontSize = sizePx
        textColor = color
        labelMode = if (display) MTMathView.MTMathViewMode.KMTMathViewModeDisplay else MTMathView.MTMathViewMode.KMTMathViewModeText
        textAlignment = MTMathView.MTTextAlignment.KMTTextAlignmentLeft
    }

    /** The size [latex] takes, in px, when drawn like [view] would. */
    fun measure(
        context: Context,
        latex: String,
        sizePx: Float,
        display: Boolean,
    ): Pair<Int, Int> {
        val view = view(context, latex, sizePx, 0, display)
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(unspecified, unspecified)
        return view.measuredWidth to view.measuredHeight
    }

    /** The index of the block formula [text] stands for (a paragraph of just its marker), or null. */
    fun blockIndex(
        text: String,
        formulas: List<MathText.Formula>,
    ): Int? {
        val match = MathText.MARKER.matchEntire(text.trim()) ?: return null
        val index = match.groupValues[1].toInt()
        return index.takeIf { formulas.getOrNull(it)?.display == true }
    }
}

/** A block formula: centred, a step larger than the text, scrolling sideways when it's wide. */
@Composable
internal fun MathBlock(
    latex: String,
    color: Color,
    fontSize: TextUnit,
) {
    val sizePx = with(LocalDensity.current) { (fontSize * 1.15f).toPx() }
    val argb = color.toArgb()
    // Centred when it fits; a wider one starts at the left edge and scrolls.
    Box(Modifier.fillMaxWidth().padding(vertical = Dotline.space.s1), contentAlignment = Alignment.Center) {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            AndroidView(
                factory = { context -> PreviewMath.view(context, latex, sizePx, argb, display = true) },
                update = { view -> with(PreviewMath) { view.set(latex, sizePx, argb, display = true) } },
            )
        }
    }
}

/**
 * [text] (a paragraph, heading or cell) in [style], with its inline formula markers drawn as math
 * in the text's colour and size. Plain [Text] when it has none.
 */
@Composable
internal fun MathAwareText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    softWrap: Boolean = true,
) {
    val formulas = LocalFormulas.current
    if (formulas.isEmpty() || MathText.MARKER_START !in text.text) {
        Text(text, style = style, modifier = modifier, softWrap = softWrap)
        return
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    val color = style.color.takeIf { it != Color.Unspecified } ?: Dotline.colors.ink
    val sizePx = with(density) { style.fontSize.toPx() }
    val (withMath, content) =
        remember(text, formulas, sizePx, color) {
            val content = mutableMapOf<String, InlineTextContent>()
            val built =
                buildAnnotatedString {
                    var last = 0
                    for (match in MathText.MARKER.findAll(text.text)) {
                        append(text.subSequence(last, match.range.first))
                        val index = match.groupValues[1].toInt()
                        val formula = formulas.getOrNull(index)
                        if (formula == null) {
                            append(match.value)
                        } else {
                            val id = "math:$index"
                            appendInlineContent(id, formula.latex)
                            val (width, height) = PreviewMath.measure(context, formula.latex, sizePx, display = false)
                            content[id] =
                                InlineTextContent(
                                    Placeholder(
                                        with(density) { width.toSp() },
                                        with(density) { height.toSp() },
                                        PlaceholderVerticalAlign.TextCenter,
                                    ),
                                ) {
                                    AndroidView(
                                        factory = { PreviewMath.view(it, formula.latex, sizePx, color.toArgb(), display = false) },
                                        update = { view ->
                                            with(PreviewMath) { view.set(formula.latex, sizePx, color.toArgb(), display = false) }
                                        },
                                    )
                                }
                        }
                        last = match.range.last + 1
                    }
                    append(text.subSequence(last, text.length))
                }
            built to content
        }
    Text(withMath, style = style, modifier = modifier, softWrap = softWrap, inlineContent = content)
}
