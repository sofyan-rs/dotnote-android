/**
 * Turns the English messages of `CoreError.Lock` (from `:core`) into translated [UiText].
 * `:core` has no Android resources, so the app maps the messages it knows; anything else is
 * shown as it is.
 */
package com.dotnote.lock

import com.dotnote.R
import com.dotnote.core.CoreError
import com.dotnote.core.Lock
import com.dotnote.ui.UiText

/** The text to show for [error]; [fallback] when it has no message. */
fun lockErrorText(
    error: CoreError,
    fallback: UiText? = null,
): UiText {
    val message = error.message ?: return fallback ?: UiText.raw(error.toString())
    val id =
        when (message) {
            "Wrong password." -> R.string.lock_error_wrong_password
            "The current password is wrong." -> R.string.lock_error_current_wrong
            "This vault already has a password." -> R.string.lock_error_already_has_password
            "The vault key file is damaged." -> R.string.lock_error_key_damaged
            "Locking didn't round-trip; the note was left as it is." -> R.string.lock_error_round_trip
            "This note was locked with another vault password." -> R.string.lock_error_other_password
            "The unlocked note isn't valid text." -> R.string.lock_error_invalid_text
            "Use at least ${Lock.MIN_PASSWORD_LEN} characters." -> return tooShortText()
            else -> return UiText.raw(message)
        }
    return UiText.res(id)
}

/** "Use at least 8 characters." */
fun tooShortText(): UiText = UiText.res(R.string.lock_error_too_short, Lock.MIN_PASSWORD_LEN)
