/**
 * "Set a notes password". Shown on the first
 * "Lock note" in a vault without a password (and from Vaults → Notes password).
 *
 * Password field with a strength meter, confirm field with MATCH, the fingerprint checkbox,
 * the "There's no reset." card and **Set password and lock**.
 */
package org.kurodev.dotnote.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kurodev.dotnote.R
import org.kurodev.dotnote.core.PasswordStrength
import org.kurodev.dotnote.ui.asString
import org.kurodev.dotnote.ui.dotline.BottomActionBar
import org.kurodev.dotnote.ui.dotline.DotMeter
import org.kurodev.dotnote.ui.dotline.DotlineCheckboxRow
import org.kurodev.dotnote.ui.dotline.DotlineIcons
import org.kurodev.dotnote.ui.dotline.DotlinePasswordField
import org.kurodev.dotnote.ui.dotline.PrimaryButton
import org.kurodev.dotnote.ui.dotline.readableWidth
import org.kurodev.dotnote.ui.dotline.safeDrawingPaddingExceptBottom
import org.kurodev.dotnote.ui.dotnoteViewModel
import org.kurodev.dotnote.ui.theme.Dotline
import org.kurodev.dotnote.ui.theme.DotnoteTheme

/**
 * @param notePath the note to lock once the password is set, or null.
 * @param onDone called after the password is set (or on Cancel): go back.
 */
@Composable
fun SetPasswordScreen(
    notePath: String?,
    onDone: () -> Unit,
) {
    val viewModel = dotnoteViewModel(key = "set-password-$notePath") { SetPasswordViewModel(it, notePath) }
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val password = rememberTextFieldState()
    val confirm = rememberTextFieldState()
    // rememberSaveable: the tick survives rotation. On by default when the phone supports it (mockup).
    var fingerprint by rememberSaveable { mutableStateOf(ui.fingerprintUnavailable == null) }
    val authenticator = rememberBiometricAuthenticator()

    SecureWindowEffect()
    // snapshotFlow watches the field text; typing clears an old error.
    LaunchedEffect(password, confirm) {
        snapshotFlow { password.text.toString() + "\u0000" + confirm.text.toString() }.collect { viewModel.clearError() }
    }

    SetPasswordContent(
        ui = ui,
        password = password,
        confirm = confirm,
        fingerprint = fingerprint,
        onFingerprintChange = { fingerprint = it },
        onSubmit = {
            viewModel.submit(password.text.toString(), confirm.text.toString(), fingerprint, authenticator, onDone)
        },
        onCancel = onDone,
    )
}

/** The stateless layout of [SetPasswordScreen]. */
@Composable
private fun SetPasswordContent(
    ui: SetPasswordUi,
    password: TextFieldState,
    confirm: TextFieldState,
    fingerprint: Boolean,
    onFingerprintChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val rating = PasswordStrength.rate(password.text.toString())
    val locksNote = ui.noteTitle != null

    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Dotline.colors.bg)
            .safeDrawingPaddingExceptBottom()
            .readableWidth(),
    ) {
        LockTopBar(DotlineIcons.Close, stringResource(R.string.lock_cancel), onCancel, caption = lockVaultCaption(ui.vaultName))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = Dotline.space.s4, end = Dotline.space.s4, top = Dotline.space.s3, bottom = Dotline.space.s5),
            verticalArrangement = Arrangement.spacedBy(Dotline.space.s5),
        ) {
            val body =
                ui.noteTitle?.let { stringResource(R.string.lock_set_body_for_note, it) }
                    ?: stringResource(R.string.lock_set_body)
            LockHeading(stringResource(R.string.lock_set_title), body)
            Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s4)) {
                Column(verticalArrangement = Arrangement.spacedBy(Dotline.space.s2)) {
                    DotlinePasswordField(
                        state = password,
                        label = stringResource(R.string.lock_password),
                        placeholder = stringResource(R.string.lock_password_placeholder),
                        passwordVisible = showPassword,
                        onPasswordVisibleChange = { showPassword = it },
                        errorText = ui.error?.asString(),
                        enabled = !ui.busy,
                        textFieldModifier = Modifier.focusRequester(focus),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dotline.space.s3), verticalAlignment = Alignment.CenterVertically) {
                        DotMeter(
                            count = PasswordStrength.METER_DOTS,
                            lit = rating.level,
                            contentDescription = stringResource(R.string.lock_password_strength),
                        )
                        Text(passwordRatingLabel(rating), style = Dotline.type.label, color = Dotline.colors.inkMuted)
                    }
                }
                DotlinePasswordField(
                    state = confirm,
                    label = stringResource(R.string.lock_confirm_password),
                    placeholder = stringResource(R.string.lock_confirm_placeholder),
                    passwordVisible = showPassword,
                    onPasswordVisibleChange = null,
                    trailing = { ConfirmStatus(password.text, confirm.text) },
                    enabled = !ui.busy,
                    onKeyboardAction = { onSubmit() },
                )
                DotlineCheckboxRow(
                    text = stringResource(R.string.lock_unlock_with_fingerprint),
                    checked = fingerprint && ui.fingerprintUnavailable == null,
                    onCheckedChange = onFingerprintChange,
                    supportingText = ui.fingerprintUnavailable?.asString(),
                    enabled = ui.fingerprintUnavailable == null && !ui.busy,
                )
            }
            NoResetWarning()
        }
        BottomActionBar {
            PrimaryButton(
                text =
                    stringResource(
                        when {
                            ui.busy -> R.string.lock_setting_password
                            locksNote -> R.string.lock_set_password_and_lock
                            else -> R.string.lock_set_password
                        },
                    ),
                onClick = onSubmit,
                icon = DotlineIcons.Lock,
                enabled = !ui.busy && password.text.isNotEmpty() && confirm.text.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---- Previews -------------------------------------------------------------------------------

@Composable
private fun SetPasswordPreview(dark: Boolean) {
    DotnoteTheme(dark = dark) {
        SetPasswordContent(
            ui = SetPasswordUi(vaultName = "Personal", noteTitle = "Example"),
            password = rememberTextFieldState("correct-horse-87"),
            confirm = rememberTextFieldState("correct-horse-87"),
            fingerprint = true,
            onFingerprintChange = {},
            onSubmit = {},
            onCancel = {},
        )
    }
}

@Preview(name = "Dark", widthDp = 390, heightDp = 844)
@Composable
private fun SetPasswordDarkPreview() = SetPasswordPreview(dark = true)

@Preview(name = "Light", widthDp = 390, heightDp = 844)
@Composable
private fun SetPasswordLightPreview() = SetPasswordPreview(dark = false)
