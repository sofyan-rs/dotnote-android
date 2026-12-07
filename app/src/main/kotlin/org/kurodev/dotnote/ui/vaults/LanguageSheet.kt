/**
 * The app language: a row in APPEARANCE on the More tab ("Language · English ›") and the sheet
 * it opens (follow the phone, or one of [AppLocale.supported], each named in its own language).
 */
package org.kurodev.dotnote.ui.vaults

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.kurodev.dotnote.AppLocale
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.ListRowValue
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.theme.Dotline

/** "Language" with the current choice ("System default" or e.g. "Bahasa Indonesia"). */
@Composable
fun LanguageRow(onClick: () -> Unit) {
    val context = LocalContext.current
    // Read again after a language change (the configuration changes with it).
    val configuration = LocalConfiguration.current
    val current = remember(configuration) { AppLocale.current(context) }
    ListRow(
        stringResource(R.string.language),
        leadingIcon = DotlineIcons.Language,
        onClick = onClick,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3), verticalAlignment = Alignment.CenterVertically) {
                ListRowValue(current?.let(AppLocale::nameOf) ?: stringResource(R.string.language_system))
                ListRowChevron()
            }
        },
    )
}

/** Pick the app language. Choosing one closes the sheet; the screen redraws in that language. */
@Composable
fun LanguageSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = remember { AppLocale.current(context) }
    val currentLanguage = current?.let(AppLocale::nameOf)
    val choose = { tag: String? ->
        onDismiss()
        if (tag != current) (context as? Activity)?.let { AppLocale.set(it, tag) }
    }
    DotlineBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(icon = DotlineIcons.Language, title = stringResource(R.string.language))
        ListGroup(inSheet = true) {
            LanguageOption(stringResource(R.string.language_system), selected = current == null, onClick = { choose(null) })
            AppLocale.supported.forEach { (tag, name) ->
                ListDivider()
                LanguageOption(name, selected = currentLanguage == name, onClick = { choose(tag) })
            }
        }
    }
}

@Composable
private fun LanguageOption(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ListRow(
        name,
        inSheet = true,
        selected = false,
        role = androidx.compose.ui.semantics.Role.RadioButton,
        onClick = onClick,
        trailing = {
            if (selected) Icon(DotlineIcons.Check, contentDescription = stringResource(R.string.selected), tint = Dotline.colors.ink)
        },
    )
}
