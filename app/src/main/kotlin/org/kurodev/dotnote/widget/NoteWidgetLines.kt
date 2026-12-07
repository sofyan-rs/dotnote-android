/**
 * The note widget's lines as RemoteViews. Glance's own Text takes plain strings only, so each
 * line is a small XML layout (res/layout/note_widget_line_*.xml, note_widget_table_*.xml for
 * tables) whose TextView gets text with
 * Android spans: bold, italic, strikethrough, monospace code and underlined links all survive
 * the trip to the launcher. Colours come from night-aware resources, like the rest of the widget.
 */
package org.kurodev.dotnote.widget

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.applyCanvas
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.editor.PreviewMath

internal object NoteWidgetLines {
    /**
     * The views for [line], with body text at [bodySp] (headings a step or two larger).
     * [lastTableRow]: a table row with no row below it, drawn without its bottom hairline.
     * [tableColumns]: the most table columns to show (see [columnsThatFit]).
     */
    fun views(
        context: Context,
        line: PreviewLine,
        bodySp: Float,
        lastTableRow: Boolean = false,
        tableColumns: Int = Int.MAX_VALUE,
    ): RemoteViews {
        if (line.kind == PreviewLineKind.TableHeader || line.kind == PreviewLineKind.TableRow) {
            return tableRow(context, line, bodySp, lastTableRow, tableColumns)
        }
        if (line.kind == PreviewLineKind.Math) return math(context, line.text, bodySp)
        val (layout, size) =
            when (line.kind) {
                PreviewLineKind.Heading1 -> R.layout.note_widget_line_heading to bodySp + 4
                PreviewLineKind.Heading2 -> R.layout.note_widget_line_heading to bodySp + 2
                PreviewLineKind.Heading3 -> R.layout.note_widget_line_heading to bodySp + 1
                // The widget draws a task's box itself (it's a button, see NoteWidget's TaskLine).
                PreviewLineKind.Task -> R.layout.note_widget_line_text to bodySp
                PreviewLineKind.DoneTask -> R.layout.note_widget_line_faint to bodySp
                PreviewLineKind.Quote -> R.layout.note_widget_line_quote to bodySp
                PreviewLineKind.Code -> R.layout.note_widget_line_code to bodySp - 1
                PreviewLineKind.Bullet, PreviewLineKind.Text, PreviewLineKind.TableHeader, PreviewLineKind.TableRow, PreviewLineKind.Math ->
                    R.layout.note_widget_line_text to bodySp
            }
        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.note_widget_line, spanned(line))
            setTextViewTextSize(R.id.note_widget_line, TypedValue.COMPLEX_UNIT_SP, size)
        }
    }

    /**
     * A block formula as a picture (RemoteViews can't host a custom view): drawn by AndroidMath in
     * the widget's ink, a step larger than the text. Too wide for the widget, it's scaled down
     * (see note_widget_line_math.xml). An unreadable formula falls back to its LaTeX as code.
     */
    private fun math(
        context: Context,
        latex: String,
        bodySp: Float,
    ): RemoteViews {
        val sizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, bodySp + 2, context.resources.displayMetrics)
        val bitmap =
            try {
                val view = PreviewMath.view(context, latex, sizePx, context.getColor(R.color.note_widget_ink), display = true)
                val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                view.measure(unspecified, unspecified)
                if (view.measuredWidth <= 0 || view.measuredHeight <= 0) null else drawn(view)
            } catch (e: Exception) {
                android.util.Log.w("NoteWidget", "Couldn't draw a formula", e)
                null
            }
        if (bitmap == null) {
            return views(context, PreviewLine(latex, PreviewLineKind.Code), bodySp)
        }
        return RemoteViews(context.packageName, R.layout.note_widget_line_math).apply {
            setImageViewBitmap(R.id.note_widget_math, bitmap)
            setContentDescription(R.id.note_widget_math, latex)
        }
    }

    /** Narrowest readable table column; below it, text breaks every letter or two. */
    private val MIN_COLUMN_WIDTH = 56.dp

    /** Width of the "+N" column that stands for the columns left out. */
    private val MORE_COLUMN_WIDTH = 28.dp

    /**
     * How many table columns fit in [width] at [MIN_COLUMN_WIDTH], keeping room for the "+N"
     * column; at least 2. (Glance reports the size of the layout it picked, which can be smaller
     * than the widget, so this errs on the side of fewer, readable columns.)
     */
    fun columnsThatFit(width: Dp): Int = maxOf(2, ((width - MORE_COLUMN_WIDTH) / MIN_COLUMN_WIDTH).toInt())

    /**
     * A table row: one equal-width TextView per cell, added to the row's horizontal layout. A
     * table wider than [maxColumns] shows its first columns and a "+N" header for the rest (an
     * empty column of the same width in the other rows, so the columns stay aligned).
     */
    private fun tableRow(
        context: Context,
        row: PreviewLine,
        bodySp: Float,
        last: Boolean,
        maxColumns: Int,
    ): RemoteViews {
        val header = row.kind == PreviewLineKind.TableHeader
        val views = RemoteViews(context.packageName, if (header) R.layout.note_widget_table_header else R.layout.note_widget_table_row)
        val cellLayout = if (header) R.layout.note_widget_table_header_cell else R.layout.note_widget_table_cell
        // Launchers may re-apply these actions to the row they already show: start from no cells,
        // or every update would add the cells again.
        views.removeAllViews(R.id.note_widget_table_cells)
        for (cell in row.cells.take(maxColumns)) {
            val cellViews = RemoteViews(context.packageName, cellLayout)
            cellViews.setTextViewText(R.id.note_widget_line, spanned(cell))
            cellViews.setTextViewTextSize(R.id.note_widget_line, TypedValue.COMPLEX_UNIT_SP, bodySp)
            views.addView(R.id.note_widget_table_cells, cellViews)
        }
        val hidden = row.cells.size - maxColumns
        if (hidden > 0) {
            val more = RemoteViews(context.packageName, R.layout.note_widget_table_more)
            more.setTextViewText(R.id.note_widget_line, if (header) "+$hidden" else "")
            more.setTextViewTextSize(R.id.note_widget_line, TypedValue.COMPLEX_UNIT_SP, bodySp - 1)
            views.addView(R.id.note_widget_table_cells, more)
        }
        if (last) views.setViewVisibility(R.id.note_widget_table_divider, View.GONE)
        return views
    }

    /** [line]'s text with its inline styles as spans; a done task is struck through as a whole. */
    fun spanned(line: PreviewLine): CharSequence {
        if (line.spans.isEmpty() && line.kind != PreviewLineKind.DoneTask) return line.text
        val text = SpannableString(line.text)
        for (span in line.spans) {
            val what: Any =
                when (span.style) {
                    InlineStyle.Bold -> StyleSpan(Typeface.BOLD)
                    InlineStyle.Italic -> StyleSpan(Typeface.ITALIC)
                    InlineStyle.Strikethrough -> StrikethroughSpan()
                    InlineStyle.Code -> TypefaceSpan("monospace")
                    InlineStyle.Link -> UnderlineSpan()
                }
            text.setSpan(what, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (line.kind == PreviewLineKind.DoneTask) text.setSpan(StrikethroughSpan(), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return text
    }

    /** [view] (measured) laid out and drawn into a bitmap of its size. */
    private fun drawn(view: View): android.graphics.Bitmap {
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        return android.graphics.Bitmap
            .createBitmap(view.measuredWidth, view.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888)
            .applyCanvas { view.draw(this) }
    }
}
