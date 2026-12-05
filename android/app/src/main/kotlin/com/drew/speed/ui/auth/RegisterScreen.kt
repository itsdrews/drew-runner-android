package com.drew.speed.ui.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drew.speed.R
import com.drew.speed.domain.validation.AuthValidator
import com.drew.speed.ui.common.FormTextField
import com.drew.speed.ui.common.PasswordField
import com.drew.speed.ui.common.PrimaryButton

@Composable
fun RegisterScreen(onBack: () -> Unit, viewModel: RegisterViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RegisterContent(
        state = state,
        onNameChange = viewModel::onNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePassword = viewModel::onTogglePasswordVisibility,
        onSubmit = viewModel::submit,
        onBack = onBack
    )
}

@Composable
fun RegisterContent(
    state: RegisterUiState,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    AuthScaffold(title = stringResource(R.string.register_title)) {
        FormTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = stringResource(R.string.field_name),
            error = pluralStringResource(
                R.plurals.error_name_short,
                AuthValidator.MIN_NAME_LENGTH,
                AuthValidator.MIN_NAME_LENGTH
            ).takeIf {
                state.showNameError
            }
        )
        FormTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = stringResource(R.string.field_email),
            error = stringResource(R.string.error_email_invalid).takeIf { state.showEmailError },
            keyboardType = KeyboardType.Email
        )
        PasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            visible = state.passwordVisible,
            onToggleVisibility = onTogglePassword,
            error = pluralStringResource(
                R.plurals.error_password_short,
                AuthValidator.MIN_PASSWORD_LENGTH,
                AuthValidator.MIN_PASSWORD_LENGTH
            )
                .takeIf { state.showPasswordError },
            onDone = onSubmit
        )
        state.error?.let { MessageText(it, isError = true) }
        PrimaryButton(
            text = stringResource(R.string.register_submit),
            onClick = onSubmit,
            enabled = state.canSubmit,
            loading = state.isLoading
        )
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.register_to_login))
        }
    }
}
