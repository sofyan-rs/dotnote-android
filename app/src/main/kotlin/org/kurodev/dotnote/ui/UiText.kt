/**
 * Text that is turned into a string only when it is shown, in the app's language at that moment.
 *
 * ViewModels and stores build [UiText] instead of a `String`: a ViewModel outlives a language
 * change (the activity is recreated, the ViewModel is not), so a string made earlier would stay
 * in the old language. Composables show it with [asString]; non-UI code (widgets) uses [resolve].
 */
package org.kurodev.dotnote.ui

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed interface UiText {
    /** A string resource; [args] may themselves be [UiText]. */
    data class Res(
        @StringRes val id: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    /** A plurals resource, picked by [count]; [count] is also the first format argument unless [args] are given. */
    data class Plural(
        @PluralsRes val id: Int,
        val count: Int,
        val args: List<Any> = listOf(count),
    ) : UiText

    /** Text that needs no translation (a file name, a message from git). */
    data class Raw(
        val text: String,
    ) : UiText

    /** A short date ("Oct 2", "2 Okt", "10月2日"), with the year when [withYear]. */
    data class Date(
        val date: LocalDate,
        val withYear: Boolean,
    ) : UiText

    /** Several texts in a row with [separator] between them ("2 min ago · 645 chars"). */
    data class Joined(
        val parts: List<UiText>,
        val separator: String = " · ",
    ) : UiText

    fun resolve(resources: Resources): String =
        when (this) {
            is Res -> if (args.isEmpty()) resources.getString(id) else resources.getString(id, *resolveArgs(args, resources))
            is Plural -> resources.getQuantityString(id, count, *resolveArgs(args, resources))
            is Raw -> text
            is Date -> {
                val locale = resources.configuration.locales[0]
                val pattern = DateFormat.getBestDateTimePattern(locale, if (withYear) "yMMMd" else "MMMd")
                date.format(DateTimeFormatter.ofPattern(pattern, locale))
            }
            is Joined -> parts.joinToString(separator) { it.resolve(resources) }
        }

    private fun resolveArgs(
        args: List<Any>,
        resources: Resources,
    ): Array<Any> = args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray()

    companion object {
        fun res(
            @StringRes id: Int,
            vararg args: Any,
        ): UiText = Res(id, args.toList())

        fun plural(
            @PluralsRes id: Int,
            count: Int,
        ): UiText = Plural(id, count)

        fun raw(text: String): UiText = Raw(text)
    }
}

/** The text in the current language; LocalResources changes with the configuration, so it updates with the language. */
@Composable
fun UiText.asString(): String = resolve(LocalResources.current)
