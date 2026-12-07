/**
 * "Open source licenses" (ABOUT): every library in the app with its license, as the licenses
 * ask. The list is generated at build time by the AboutLibraries plugin (res/raw/aboutlibraries.json,
 * from the release dependencies plus app/aboutlibraries/ for what the POMs don't say); tapping a
 * library shows its license text in the same sheet.
 */
package org.kurodev.dotnote.ui.vaults

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.util.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.kurodev.dotnote.R
import org.kurodev.dotnote.ui.dotline.DotlineBottomSheet
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.ListDivider
import org.kurodev.dotnote.ui.dotline.ListGroup
import org.kurodev.dotnote.ui.dotline.ListRow
import org.kurodev.dotnote.ui.dotline.ListRowChevron
import org.kurodev.dotnote.ui.dotline.SheetHeader
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
internal fun LicensesSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    // A few hundred KB of JSON (license texts included): parsed off the main thread.
    val libraries by produceState(emptyList<Library>()) {
        value =
            withContext(Dispatchers.Default) {
                Libs
                    .Builder()
                    .withContext(context)
                    .build()
                    .libraries
                    .sortedBy { it.name.lowercase() }
            }
    }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = libraries.firstOrNull { it.uniqueId == openId }
    // The sheet keeps one height for the list and a license, and leaves the top of the screen free.
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.7f

    DotlineBottomSheet(onDismissRequest = onDismiss) {
        if (open == null) {
            SheetHeader(
                icon = DotlineIcons.Code,
                title = stringResource(R.string.vaults_licenses),
                subtitle = stringResource(R.string.vaults_licenses_count, libraries.size).takeIf { libraries.isNotEmpty() },
            )
            ListGroup(inSheet = true) {
                LazyColumn(Modifier.heightIn(max = maxHeight)) {
                    itemsIndexed(libraries, key = { _, library -> library.uniqueId }) { index, library ->
                        if (index > 0) ListDivider()
                        ListRow(
                            library.name,
                            subtitle = librarySubtitle(library),
                            inSheet = true,
                            onClick = { openId = library.uniqueId },
                            trailing = { ListRowChevron() },
                        )
                    }
                }
            }
        } else {
            ListGroup(inSheet = true) {
                ListRow(
                    stringResource(R.string.vaults_licenses_back),
                    leadingIcon = DotlineIcons.Back,
                    inSheet = true,
                    onClick = { openId = null },
                )
            }
            SheetHeader(icon = DotlineIcons.Code, title = open.name, subtitle = librarySubtitle(open))
            val text =
                open.licenses
                    .joinToString("\n\n") { license ->
                        license.licenseContent
                            ?.trim()
                            .orEmpty()
                            .ifEmpty { license.url.orEmpty() }
                    }
            Text(
                text,
                style = Dotline.type.bodyS,
                color = Dotline.colors.inkMuted,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Dotline.space.s1),
            )
        }
    }
}

/** "1.4.0 · Apache License 2.0": the version (when known) and the license names. */
private fun librarySubtitle(library: Library): String =
    listOfNotNull(
        library.artifactVersion?.takeIf { it.isNotBlank() },
        library.licenses.joinToString(", ") { it.name }.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
