/**
 * The app's own language (per-app language), chosen on the More tab.
 *
 * - Android 13+: kept by the system ([LocaleManager]), so it is the same choice as
 *   Settings → Apps → Dotnote → Language (listed from res/xml/locales_config.xml). Changing it
 *   recreates the activities by itself.
 * - Older Android: kept here in a small SharedPreferences file, read synchronously in
 *   [wrap] from each activity's `attachBaseContext`; [set] recreates the activity.
 *
 * `null` means "follow the phone".
 */
package org.kurodev.dotnote

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

object AppLocale {
    /** The languages the app is translated into, as BCP 47 tags, with their own names. */
    val supported: List<Pair<String, String>> =
        listOf(
            "en" to "English",
            "id" to "Bahasa Indonesia",
            "ja" to "日本語",
            "zh-CN" to "简体中文",
            "es" to "Español",
            "pt-BR" to "Português (Brasil)",
            "ko" to "한국어",
            "fr" to "Français",
            "de" to "Deutsch",
        )

    private const val PREFS = "app_locale"
    private const val KEY = "tag"

    /** The chosen language tag, or `null` to follow the phone. */
    fun current(context: Context): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) null else locales[0].toLanguageTag()
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }

    /** The display name of [tag] from [supported] (matched by language when the region differs). */
    fun nameOf(tag: String): String {
        val locale = Locale.forLanguageTag(tag)
        return supported.firstOrNull { it.first.equals(tag, ignoreCase = true) }?.second
            ?: supported.firstOrNull { Locale.forLanguageTag(it.first).language == normalize(locale.language) }?.second
            ?: locale.getDisplayName(locale)
    }

    /** Switches the app to [tag] (`null` = follow the phone) and redraws [activity] in it. */
    fun set(
        activity: Activity,
        tag: String?,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .apply { if (tag == null) remove(KEY) else putString(KEY, tag) }
                .commit() // commit, not apply: the recreated activity reads it right away
            activity.recreate()
        }
    }

    /**
     * Before Android 13: a context in the chosen language, for `attachBaseContext`. On 13+ the
     * system already applies it, so [base] is returned as is.
     */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = current(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocales(LocaleList(locale)) }
        return base.createConfigurationContext(config)
    }

    /** Java still reports Indonesian as the old code "in". */
    private fun normalize(language: String) = if (language == "in") "id" else language
}
