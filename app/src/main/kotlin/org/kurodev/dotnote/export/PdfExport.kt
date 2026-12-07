/**
 * Export PDF: the note as a page ([NoteHtml]) handed to Android's print dialog, where
 * "Save as PDF" writes the file (or a printer prints it). The print framework lays out the pages,
 * keeps the text selectable, and lets the user pick the paper size.
 */
package org.kurodev.dotnote.export

import android.annotation.SuppressLint
import android.content.Context
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient

internal object PdfExport {
    /**
     * The page being printed. The print job reads from the WebView after [print] returns, so it
     * has to stay alive; the next export replaces it.
     */
    @SuppressLint("StaticFieldLeak")
    private var printing: WebView? = null

    /** Opens the print dialog for [html], named [title] (the PDF's suggested name). [context]: an Activity. */
    fun print(
        context: Context,
        title: String,
        html: String,
    ) {
        printing?.destroy()
        val webView = WebView(context)
        webView.settings.apply {
            // The page is all inline: no scripts, no network, no files.
            javaScriptEnabled = false
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
        }
        webView.webViewClient =
            object : WebViewClient() {
                private var started = false

                override fun onPageFinished(
                    view: WebView,
                    url: String?,
                ) {
                    if (started) return
                    started = true
                    val printManager = context.getSystemService(PrintManager::class.java) ?: return
                    printManager.print(title, view.createPrintDocumentAdapter(title), null)
                }
            }
        printing = webView
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
