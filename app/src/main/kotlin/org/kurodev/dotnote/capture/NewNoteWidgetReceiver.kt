package org.kurodev.dotnote.capture

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import org.kurodev.dotnote.R

/**
 * The "New note" home-screen widget: one tap opens the app on a new note. It always shows the
 * same thing, so it's plain RemoteViews (no Glance, no state). From Android 12 it shows just
 * "+" at 1×1 and "+ New note" from 2 cells wide.
 */
class NewNoteWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val tap =
            PendingIntent.getActivity(
                context,
                0,
                CaptureIntent.newNote(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        fun layout(id: Int) = RemoteViews(context.packageName, id).apply { setOnClickPendingIntent(R.id.new_note_widget_root, tap) }
        val views =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(
                    mapOf(
                        SizeF(40f, 40f) to layout(R.layout.new_note_widget_small),
                        SizeF(110f, 40f) to layout(R.layout.new_note_widget),
                    ),
                )
            } else {
                layout(R.layout.new_note_widget)
            }
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}
