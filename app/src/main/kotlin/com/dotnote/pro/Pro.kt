/**
 * Dotnote Pro: the features added after 1.4.0 that will be paid for once. Everything up to
 * 1.4.0 stays free for good; only what is listed in [ProFeature] can ever be locked.
 *
 * There is no billing yet (it comes last, through RevenueCat), so everything is unlocked. Every
 * Pro feature asks [Pro.has] before it runs, so billing only has to change [Pro.unlocked].
 */
package com.dotnote.pro

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The Pro features. */
enum class ProFeature {
    /** A note as a PDF (or printed), formulas and pictures included. */
    ExportPdf,

    /** Earlier versions of a note, to look at and restore (they're recorded for everyone). */
    VersionHistory,
}

object Pro {
    private val state = MutableStateFlow(true)

    /** Whether Pro is unlocked (bought). Always true until billing is added. */
    val unlocked: StateFlow<Boolean> = state.asStateFlow()

    /** Whether [feature] can be used now. */
    @Suppress("UNUSED_PARAMETER")
    fun has(feature: ProFeature): Boolean = state.value
}
