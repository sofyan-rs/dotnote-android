/**
 * TopBar: the header row of a pushed screen (editor, Clone, Move to, the lock screens): a round
 * back/close [ScreenTitleAction], then a caption or title, then optional actions.
 *
 * It keeps the circle 12 dp off the screen edge and the text 12 dp off the circle, with 8 dp
 * above and below, so the header doesn't sit tight against the status bar and the edge.
 */
package org.kurodev.dotnote.ui.dotline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.kurodev.dotnote.ui.theme.Dotline

@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Dotline.space.s3, vertical = Dotline.space.s2),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
