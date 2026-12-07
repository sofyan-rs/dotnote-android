/**
 * The intents that make a new note: "New note" from the launcher shortcut, the Quick Settings
 * tile and the widget, and text or images shared from other apps (ACTION_SEND).
 */
package org.kurodev.dotnote.capture

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import org.kurodev.dotnote.MainActivity
import org.kurodev.dotnote.core.Capture

/** What an intent asks for: a new note, maybe with shared text and images (still unread). */
data class CaptureRequest(
    val subject: String? = null,
    val text: String? = null,
    val images: List<Uri> = emptyList(),
)

object CaptureIntent {
    /** Also written in res/xml/shortcuts.xml. */
    const val ACTION_NEW_NOTE = "org.kurodev.dotnote.action.NEW_NOTE"

    /** Opens today's daily note (the "Today" launcher shortcut, res/xml/shortcuts.xml). */
    const val ACTION_DAILY_NOTE = "org.kurodev.dotnote.action.DAILY_NOTE"

    /** Shared files above this size are skipped: the whole file is read into memory. */
    private const val MAX_IMAGE_BYTES = 25L * 1024 * 1024

    /** Opens the app on a new, empty note (from the tile and the widget). */
    fun newNote(context: Context): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_NEW_NOTE)
            // Reuse the running app instead of starting a second copy on top of it.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** The request in [intent], or `null` if it isn't one of ours. */
    fun parse(intent: Intent?): CaptureRequest? =
        when (intent?.action) {
            ACTION_NEW_NOTE -> CaptureRequest()
            Intent.ACTION_SEND -> shared(intent, listOfNotNull(intent.stream()).filter { intent.isImage() })
            Intent.ACTION_SEND_MULTIPLE -> shared(intent, intent.streams())
            else -> null
        }

    private fun shared(
        intent: Intent,
        images: List<Uri>,
    ): CaptureRequest? =
        CaptureRequest(
            subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            images = images,
        ).takeIf { !it.text.isNullOrBlank() || it.images.isNotEmpty() }

    /** Forgets the request, so recreating the activity (rotation) doesn't make a second note. */
    fun consume(intent: Intent) {
        intent.action = Intent.ACTION_MAIN
        intent.replaceExtras(Bundle())
    }

    /**
     * Reads the shared images. Call it off the main thread, while the activity that received
     * the share is alive (its permission to read them ends with it). Unreadable ones are skipped.
     */
    fun read(
        resolver: ContentResolver,
        request: CaptureRequest,
    ): Capture {
        val images =
            request.images.mapIndexedNotNull { index, uri ->
                try {
                    val size =
                        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
                        }
                    if (size != null && size > MAX_IMAGE_BYTES) return@mapIndexedNotNull null
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@mapIndexedNotNull null
                    Capture.Image(fileName(resolver, uri, index), bytes)
                } catch (_: Exception) {
                    // SecurityException, FileNotFoundException, a provider that crashed...
                    null
                }
            }
        return Capture(subject = request.subject, text = request.text, images = images)
    }

    /** The shared file's name with an extension (taken from its type if the name has none). */
    private fun fileName(
        resolver: ContentResolver,
        uri: Uri,
        index: Int,
    ): String {
        val name =
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/')
        val stem = name?.takeIf { it.isNotBlank() } ?: "image-${index + 1}"
        if (stem.substringAfterLast('.', "").isNotEmpty()) return stem
        val extension = resolver.getType(uri)?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) } ?: return stem
        return "$stem.$extension"
    }

    private fun Intent.isImage() = type?.startsWith("image/") == true

    private fun Intent.stream(): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra(Intent.EXTRA_STREAM)
        }

    private fun Intent.streams(): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableArrayListExtra(Intent.EXTRA_STREAM)
        }.orEmpty()
}
