/**
 * Dotline line icons, drawn with Lucide (https://lucide.dev, ISC licence): 24 dp, 1.5 dp stroke,
 * round caps and joins.
 *
 * The path data is copied from lucide-static 1.59.0 (circles, rects and lines turned into paths).
 * Draw them with `Icon(DotlineIcons.Search, contentDescription)`; the colour comes from `tint`
 * (usually `Dotline.colors.ink` or `inkFaint`). Each comment names the Lucide icon used.
 *
 * To add an icon: pick one on lucide.dev, copy its SVG path data and add one line here.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object DotlineIcons {
    /** Back (top bars). Lucide: chevron-left. */
    val Back: ImageVector by lazy { lineIcon("Back", "M15 18l-6-6 6-6") }

    /** Show password. Lucide: eye. */
    val Eye: ImageVector by lazy {
        lineIcon(
            "Eye",
            "M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    /** Hide password. Lucide: eye-off. */
    val EyeOff: ImageVector by lazy {
        lineIcon(
            "EyeOff",
            "M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49M14.084 14.158a3 3 0 0 1-4.242-4.242M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143M2 2l20 20",
        )
    }

    /** Lucide: check. */
    val Check: ImageVector by lazy { lineIcon("Check", "M20 6 9 17l-5-5") }

    /** ⋮ actions. Lucide: ellipsis-vertical. */
    val More: ImageVector by lazy {
        lineIcon(
            "More",
            "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0zM11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0zM11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0z",
        )
    }

    /** Lucide: pencil. */
    val Edit: ImageVector by lazy {
        lineIcon(
            "Edit",
            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497zM15 5l4 4",
        )
    }

    /** Lucide: code. */
    val Code: ImageVector by lazy { lineIcon("Code", "M16 18l6-6-6-6M8 6l-6 6 6 6") }

    /** Lucide: columns-2. */
    val Columns: ImageVector by lazy {
        lineIcon("Columns", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM12 3v18")
    }

    /** Lucide: link. */
    val Link: ImageVector by lazy {
        lineIcon(
            "Link",
            "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71",
        )
    }

    /** Lucide: image. */
    val Image: ImageVector by lazy {
        lineIcon(
            "Image",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2zM7 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0zM21 15l-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
        )
    }

    /** Lucide: list-checks. */
    val Checklist: ImageVector by lazy { lineIcon("Checklist", "M13 5h8M13 12h8M13 19h8M3 17l2 2 4-4M3 7l2 2 4-4") }

    /** Lucide: list. */
    val BulletList: ImageVector by lazy { lineIcon("BulletList", "M3 5h.01M3 12h.01M3 19h.01M8 5h13M8 12h13M8 19h13") }

    /** Lucide: quote. */
    val Quote: ImageVector by lazy {
        lineIcon(
            "Quote",
            "M16 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2zM5 3a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2 1 1 0 0 1 1 1v1a2 2 0 0 1-2 2 1 1 0 0 0-1 1v2a1 1 0 0 0 1 1 6 6 0 0 0 6-6V5a2 2 0 0 0-2-2z",
        )
    }

    /** Lucide: table. */
    val Table: ImageVector by lazy {
        lineIcon(
            "Table",
            "M12 3v18M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2zM3 9h18M3 15h18",
        )
    }

    /** Move to folder. Lucide: folder-input. */
    val MoveTo: ImageVector by lazy {
        lineIcon(
            "MoveTo",
            "M2 9V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-1M2 13h10M9 16l3-3-3-3",
        )
    }

    /** Lucide: pin. */
    val Pin: ImageVector by lazy {
        lineIcon(
            "Pin",
            "M12 17v5M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z",
        )
    }

    /** Lucide: copy. */
    val Copy: ImageVector by lazy {
        lineIcon(
            "Copy",
            "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-10a2 2 0 0 1 2 -2zM4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
        )
    }

    /** Lucide: share. */
    val Share: ImageVector by lazy { lineIcon("Share", "M12 2v13M16 6l-4-4-4 4M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8") }

    /** Export PDF. Lucide: file-down. */
    val FileDown: ImageVector by lazy {
        lineIcon("FileDown", "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7ZM14 2v4a2 2 0 0 0 2 2h4M12 18v-6M9 15l3 3 3-3")
    }

    /** Version history. Lucide: history. */
    val History: ImageVector by lazy {
        lineIcon("History", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8M3 3v5h5M12 7v5l4 2")
    }

    /** Lucide: lock. */
    val Lock: ImageVector by lazy {
        lineIcon(
            "Lock",
            "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2zM7 11V7a5 5 0 0 1 10 0v4",
        )
    }

    /** Lucide: trash-2. */
    val Trash: ImageVector by lazy {
        lineIcon(
            "Trash",
            "M10 11v6M14 11v6M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6M3 6h18M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
        )
    }

    /** Lucide: list-ordered. */
    val NumberedList: ImageVector by lazy {
        lineIcon(
            "NumberedList",
            "M11 5h10M11 12h10M11 19h10M4 4h1v5M4 9h2M6.5 20H3.4c0-1 2.6-1.925 2.6-3.5a1.5 1.5 0 0 0-2.6-1.02",
        )
    }

    /** Horizontal rule. Lucide: minus. */
    val Rule: ImageVector by lazy { lineIcon("Rule", "M5 12h14") }

    /** Focus mode on. Lucide: maximize. */
    val Maximize: ImageVector by lazy {
        lineIcon("Maximize", "M8 3H5a2 2 0 0 0-2 2v3M21 8V5a2 2 0 0 0-2-2h-3M3 16v3a2 2 0 0 0 2 2h3M16 21h3a2 2 0 0 0 2-2v-3")
    }

    /** Leave focus mode. Lucide: minimize. */
    val Minimize: ImageVector by lazy {
        lineIcon("Minimize", "M8 3v3a2 2 0 0 1-2 2H3M21 8h-3a2 2 0 0 1-2-2V3M3 16h3a2 2 0 0 1 2 2v3M16 21v-3a2 2 0 0 1 2-2h3")
    }

    /** Lucide: chevron-up. */
    val ChevronUp: ImageVector by lazy { lineIcon("ChevronUp", "M18 15l-6-6-6 6") }

    /** Lucide: chevron-down. */
    val ChevronDown: ImageVector by lazy { lineIcon("ChevronDown", "M6 9l6 6 6-6") }

    /** Lucide: chevron-right. */
    val ChevronRight: ImageVector by lazy { lineIcon("ChevronRight", "M9 18l6-6-6-6") }

    /** Lucide: plus. */
    val Plus: ImageVector by lazy { lineIcon("Plus", "M5 12h14M12 5v14") }

    /** Grid layout of the Files tab. Lucide: layout-grid. */
    val Grid: ImageVector by lazy {
        lineIcon(
            "Grid",
            "M4 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM15 3h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM15 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1h-5a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1zM4 14h5a1 1 0 0 1 1 1v5a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-5a1 1 0 0 1 1-1z",
        )
    }

    /** App language. Lucide: languages. */
    val Language: ImageVector by lazy { lineIcon("Language", "M5 8l6 6M4 14l6-6 2-3M2 5h12M7 2h1M22 22l-5-10-5 10M14 18h6") }

    /** List (tree) layout of the Files tab. Lucide: list. */
    val List: ImageVector by lazy { lineIcon("List", "M3 5h.01M3 12h.01M3 19h.01M8 5h13M8 12h13M8 19h13") }

    /** Lucide: folder. */
    val Folder: ImageVector by lazy {
        lineIcon(
            "Folder",
            "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z",
        )
    }

    /** Lucide: search. */
    val Search: ImageVector by lazy { lineIcon("Search", "M21 21l-4.34-4.34M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z") }

    /** Today's daily note (Files header). Lucide: calendar-plus. */
    val Calendar: ImageVector by lazy {
        lineIcon("Calendar", "M8 2v4M16 2v4M21 13V6a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h8M3 10h18M16 19h6M19 16v6")
    }

    /** SYNC tab. Lucide: git-branch. */
    val GitBranch: ImageVector by lazy {
        lineIcon(
            "GitBranch",
            "M15 6a9 9 0 0 0-9 9V3M15 6a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z",
        )
    }

    /** MORE tab. Lucide: settings-2. */
    val Sliders: ImageVector by lazy {
        lineIcon("Sliders", "M14 17H5M19 7h-9M14 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM4 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    }

    /** Lucide: file-plus. */
    val NewNote: ImageVector by lazy {
        lineIcon(
            "NewNote",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2zM14 2v5a1 1 0 0 0 1 1h5M9 15h6M12 18v-6",
        )
    }

    /** Lucide: folder-plus. */
    val NewFolder: ImageVector by lazy {
        lineIcon(
            "NewFolder",
            "M12 10v6M9 13h6M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z",
        )
    }

    /** Sync now. Lucide: refresh-cw. */
    val Sync: ImageVector by lazy {
        lineIcon(
            "Sync",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8M21 3v5h-5M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16M8 16H3v5",
        )
    }

    /** A note file. Lucide: file-text. */
    val Note: ImageVector by lazy {
        lineIcon(
            "Note",
            "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2zM14 2v5a1 1 0 0 0 1 1h5M10 9H8M16 13H8M16 17H8",
        )
    }

    /** Lucide: x. */
    val Close: ImageVector by lazy { lineIcon("Close", "M18 6 6 18M6 6l12 12") }

    /** Lucide: arrow-right. */
    val ArrowRight: ImageVector by lazy { lineIcon("ArrowRight", "M5 12h14M12 5l7 7-7 7") }

    /** Warning card. Lucide: triangle-alert. */
    val Warning: ImageVector by lazy {
        lineIcon(
            "Warning",
            "M21.73 18l-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3M12 9v4M12 17h.01",
        )
    }

    /** A vault. Lucide: layers. */
    val Vault: ImageVector by lazy {
        lineIcon(
            "Vault",
            "M12.83 2.18a2 2 0 0 0-1.66 0L2.6 6.08a1 1 0 0 0 0 1.83l8.58 3.91a2 2 0 0 0 1.66 0l8.58-3.9a1 1 0 0 0 0-1.83zM2 12a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 12M2 17a1 1 0 0 0 .58.91l8.6 3.91a2 2 0 0 0 1.65 0l8.58-3.9A1 1 0 0 0 22 17",
        )
    }

    /** Remove a vault. Lucide: square-minus. */
    val RemoveVault: ImageVector by lazy {
        lineIcon(
            "RemoveVault",
            "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2zM8 12h8",
        )
    }

    /** Check for updates. Lucide: refresh-cw. */
    val Refresh: ImageVector by lazy {
        lineIcon(
            "Refresh",
            "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8M21 3v5h-5M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16M8 16H3v5",
        )
    }

    /** Report a bug. Lucide: bug. */
    val Bug: ImageVector by lazy {
        lineIcon(
            "Bug",
            "M12 20v-9M14 7a4 4 0 0 1 4 4v3a6 6 0 0 1-12 0v-3a4 4 0 0 1 4-4zM14.12 3.88 16 2M21 21a4 4 0 0 0-3.81-4M21 5a4 4 0 0 1-3.55 3.97M22 13h-4M3 21a4 4 0 0 1 3.81-4M3 5a4 4 0 0 0 3.55 3.97M6 13H2M8 2l1.88 1.88M9 7.13V6a3 3 0 1 1 6 0v1.13",
        )
    }

    /** About the app. Lucide: info. */
    val Info: ImageVector by lazy { lineIcon("Info", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0zM12 16v-4M12 8h.01") }

    /** Support the developer. Lucide: heart. */
    val Heart: ImageVector by lazy {
        lineIcon(
            "Heart",
            "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z",
        )
    }

    /** A website. Lucide: globe. */
    val Globe: ImageVector by lazy {
        lineIcon("Globe", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0zM12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20M2 12h20")
    }
}

/**
 * Builds a stroked 24×24 icon from SVG path data. The stroke is black here; `Icon` tints it
 * with the colour you pass. `by lazy` above means each icon is built once, on first use.
 */
private fun lineIcon(
    name: String,
    pathData: String,
): ImageVector =
    ImageVector
        .Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
