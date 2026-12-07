/**
 * A note as a standalone HTML page for printing and PDF export (see [PdfExport]).
 *
 * The page needs nothing outside itself: formulas are drawn by AndroidMath into PNG pictures, and
 * the note's own pictures are read through the vault; both are embedded as data URIs. The
 * markdown is rendered by commonmark with the same extensions as Preview (tables,
 * strikethrough, task lists).
 */
package org.kurodev.dotnote.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import android.view.View
import androidx.core.graphics.applyCanvas
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.Heading
import org.commonmark.node.Image
import org.commonmark.node.Text
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.AttributeProvider
import org.commonmark.renderer.html.HtmlRenderer
import org.kurodev.dotnote.core.MathText
import org.kurodev.dotnote.ui.editor.ImageReader
import org.kurodev.dotnote.ui.editor.PreviewMath
import java.io.ByteArrayOutputStream

internal object NoteHtml {
    private val extensions = listOf(TablesExtension.create(), StrikethroughExtension.create(), TaskListItemsExtension.create())
    private val parser = Parser.builder().extensions(extensions).build()

    /** Body text size in CSS px; formulas are drawn to match it. */
    private const val BODY_PX = 15f

    /** Formulas are drawn this many times larger than shown, so they stay sharp in the PDF. */
    private const val MATH_SCALE = 3

    /** Widest picture embedded, in pixels; bigger photos are scaled down (a page is ~800 px wide). */
    private const val MAX_PICTURE_WIDTH = 1600

    /**
     * The page for [markdown], titled [title] (shown as a heading unless the note starts with
     * the same `# Title`). Reads pictures with [readImage]. Call it off the main thread.
     */
    suspend fun build(
        context: Context,
        markdown: String,
        title: String,
        readImage: ImageReader,
    ): String {
        val math = MathText.extract(markdown.replace("\r\n", "\n"))
        val document = parser.parse(math.text)

        // The pictures, read before rendering (the renderer can't suspend).
        val pictures = mutableMapOf<String, String?>()
        document.accept(
            object : AbstractVisitor() {
                override fun visit(image: Image) {
                    image.destination?.let { pictures.getOrPut(it) { null } }
                    visitChildren(image)
                }
            },
        )
        for (link in pictures.keys.toList()) pictures[link] = readImage(link)?.let(::dataUri)

        val renderer =
            HtmlRenderer
                .builder()
                .extensions(extensions)
                .attributeProviderFactory {
                    AttributeProvider { node, _, attributes ->
                        if (node is Image) pictures[node.destination]?.let { attributes["src"] = it }
                    }
                }.build()
        val body = renderer.render(document)

        val startsWithTitle =
            (document.firstChild as? Heading)?.let { heading ->
                heading.level == 1 && (heading.firstChild as? Text)?.literal?.trim() == title && heading.firstChild?.next == null
            } == true
        val titleHtml = if (startsWithTitle) "" else "<h1>${escape(title)}</h1>\n"
        // Built by concatenation, not a trimmed template: the note's own lines (code that starts
        // with "|") must reach the page untouched.
        return "<!doctype html>\n<html><head><meta charset=\"utf-8\"><title>${escape(title)}</title>\n" +
            "<style>$CSS</style></head>\n<body>\n" +
            titleHtml + withMath(context, body, math.formulas) +
            "\n</body></html>\n"
    }

    /** [html] with each formula marker replaced by a picture of the formula. */
    private fun withMath(
        context: Context,
        html: String,
        formulas: List<MathText.Formula>,
    ): String {
        if (formulas.isEmpty()) return html
        // A block formula is a paragraph of just its marker.
        val blocks =
            Regex("""<p>\s*${MathText.MARKER.pattern}\s*</p>""").replace(html) { match ->
                val formula = formulas.getOrNull(match.groupValues[1].toInt())
                if (formula == null) match.value else """<div class="math-block">${mathImage(context, formula, display = true)}</div>"""
            }
        return MathText.MARKER.replace(blocks) { match ->
            val formula = formulas.getOrNull(match.groupValues[1].toInt()) ?: return@replace match.value
            mathImage(context, formula, display = false)
        }
    }

    /** An `<img>` of [formula], or its LaTeX as code when AndroidMath can't draw it. */
    private fun mathImage(
        context: Context,
        formula: MathText.Formula,
        display: Boolean,
    ): String {
        val sizePx = BODY_PX * (if (display) 1.15f else 1f) * MATH_SCALE
        val bitmap =
            try {
                val view = PreviewMath.view(context, formula.latex, sizePx, Color.BLACK, display)
                val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                view.measure(unspecified, unspecified)
                if (view.measuredWidth <= 0 || view.measuredHeight <= 0) {
                    null
                } else {
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                    Bitmap
                        .createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
                        .applyCanvas { view.draw(this) }
                }
            } catch (e: Exception) {
                android.util.Log.w("NoteHtml", "Couldn't draw a formula", e)
                null
            } ?: return "<code>${escape(formula.latex)}</code>"
        val png = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val width = bitmap.width.toFloat() / MATH_SCALE
        val height = bitmap.height.toFloat() / MATH_SCALE
        bitmap.recycle()
        val cssClass = if (display) "math" else "math math-inline"
        return """<img class="$cssClass" alt="${escape(formula.latex)}" style="width:${width}px;height:${height}px" """ +
            """src="data:image/png;base64,${Base64.encodeToString(png, Base64.NO_WRAP)}">"""
    }

    /** A picture's bytes as a data URI; a big photo is scaled down to [MAX_PICTURE_WIDTH] first. */
    private fun dataUri(bytes: ByteArray): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val mime = bounds.outMimeType
        if (mime == null) {
            // Not a bitmap Android reads; an SVG still shows in the page.
            val head = bytes.take(256).toByteArray().decodeToString()
            return if ("<svg" in head) "data:image/svg+xml;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP) else null
        }
        if (bounds.outWidth <= MAX_PICTURE_WIDTH) return "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_PICTURE_WIDTH) sample *= 2
        val bitmap =
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val (format, type) = if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG to "image/png" else Bitmap.CompressFormat.JPEG to "image/jpeg"
        val out = ByteArrayOutputStream().also { bitmap.compress(format, 88, it) }.toByteArray()
        bitmap.recycle()
        return "data:$type;base64," + Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun escape(text: String) =
        text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private val CSS =
        """
        @page { margin: 16mm 15mm; }
        html { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
        body { font-family: sans-serif; font-size: ${BODY_PX}px; line-height: 1.55; color: #1a1a1a; margin: 0; overflow-wrap: break-word; }
        h1, h2, h3, h4, h5, h6 { line-height: 1.25; margin: 1.3em 0 .45em; break-after: avoid; }
        h1 { font-size: 1.85em; margin-top: 0; }
        h2 { font-size: 1.45em; } h3 { font-size: 1.2em; } h4, h5, h6 { font-size: 1em; }
        p, ul, ol, blockquote, pre, table { margin: 0 0 .8em; }
        a { color: #1a1a1a; }
        code { font-family: monospace; font-size: .9em; background: #f1f1f1; padding: .1em .3em; border-radius: 4px; }
        pre { background: #f1f1f1; padding: 10px 12px; border-radius: 8px; white-space: pre-wrap; }
        pre code { background: none; padding: 0; }
        blockquote { border-left: 3px solid #cfcfcf; padding-left: 12px; color: #555; margin-left: 0; }
        hr { border: none; border-top: 1px solid #ddd; margin: 1.2em 0; }
        table { border-collapse: collapse; width: 100%; font-size: .95em; }
        th, td { border: 1px solid #d6d6d6; padding: 5px 8px; text-align: left; vertical-align: top; }
        th { background: #f1f1f1; }
        img { max-width: 100%; }
        li:has(> input[type=checkbox]) { list-style: none; margin-left: -1.3em; }
        li > input[type=checkbox] { margin: 0 .45em 0 0; vertical-align: -.1em; }
        .math-block { text-align: center; margin: .6em 0 .9em; }
        .math-inline { vertical-align: middle; }
        tr, img, pre, blockquote, .math-block { break-inside: avoid; }
        """.trimIndent()
}
