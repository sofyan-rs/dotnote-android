/**
 * Find in note: the state ([FindState]) and the bar under the mode switch. Matches are drawn by
 * the Source editor, which also scrolls to the current one.
 */
package org.kurodev.dotnote.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.FindInText
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlineTextField
import org.kurodev.dotnote.ui.dotline.DotlineTextFieldIconButton
import org.kurodev.dotnote.ui.dotline.ScreenTitleAction
import org.kurodev.dotnote.ui.theme.Dotline

@Stable
class FindState {
    val query = TextFieldState()
    var open by androidx.compose.runtime.mutableStateOf(false)
    var index by mutableIntStateOf(0)

    fun matches(text: CharSequence): List<Int> = FindInText.matches(text, query.text.toString())

    /** Start of the current match among [matches], or null. */
    fun current(matches: List<Int>): Int? = if (matches.isEmpty()) null else matches[index.mod(matches.size)]

    fun step(
        by: Int,
        count: Int,
    ) {
        if (count > 0) index = (index + by).mod(count)
    }

    fun close() {
        open = false
        query.edit { replace(0, length, "") }
        index = 0
    }
}

@Composable
fun FindBar(
    find: FindState,
    text: CharSequence,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val query = find.query.text.toString()
    // A new query starts from the first match.
    LaunchedEffect(query) { find.index = 0 }
    val matches = find.matches(text)
    val total = matches.size
    Row(
        modifier.fillMaxWidth().padding(horizontal = Dotline.space.s4, vertical = Dotline.space.s2),
        horizontalArrangement = Arrangement.spacedBy(Dotline.space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DotlineTextField(
            state = find.query,
            label = null,
            modifier = Modifier.weight(1f),
            placeholder = stringResource(R.string.find_placeholder),
            leadingIcon = DotlineIcons.Search,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { find.step(1, total) },
            textFieldModifier = Modifier.focusRequester(focus),
            trailing = {
                if (query.isNotEmpty()) {
                    Text(
                        if (total == 0) stringResource(R.string.find_none) else "${find.index.mod(total) + 1}/$total",
                        style = Dotline.type.label,
                        color = Dotline.colors.inkMuted,
                    )
                }
                DotlineTextFieldIconButton(DotlineIcons.Close, stringResource(R.string.find_close), onClick = find::close, iconSize = 18.dp)
            },
        )
        ScreenTitleAction(DotlineIcons.ChevronUp, stringResource(R.string.find_previous), { find.step(-1, total) })
        ScreenTitleAction(DotlineIcons.ChevronDown, stringResource(R.string.find_next), { find.step(1, total) })
    }
}
