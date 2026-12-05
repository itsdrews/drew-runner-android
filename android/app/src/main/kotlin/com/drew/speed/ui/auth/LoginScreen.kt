package com.drew.speed.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drew.speed.R
import com.drew.speed.domain.validation.AuthValidator
import com.drew.speed.ui.common.BrandTitle
import com.drew.speed.ui.common.FormTextField
import com.drew.speed.ui.common.PasswordField
import com.drew.speed.ui.common.PrimaryButton
import com.drew.speed.ui.common.UiText
import com.drew.speed.ui.theme.DrewSpeedTheme

@Composable
fun LoginScreen(onRegisterClick: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePassword = viewModel::onTogglePasswordVisibility,
        onSubmit = viewModel::submit,
        onRegisterClick = onRegisterClick
    )
}

@Composable
fun LoginContent(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onRegisterClick: () -> Unit
) {
    AuthScaffold(title = stringResource(R.string.login_title), subtitle = stringResource(R.string.login_subtitle)) {
        state.info?.let { MessageText(it, isError = false) }
        FormTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = stringResource(R.string.field_email),
            error = stringResource(R.string.error_email_invalid).takeIf { state.showEmailError },
            keyboardType = KeyboardType.Email,
            modifier = Modifier.testTag("login_email")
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
            text = stringResource(R.string.login_submit),
            onClick = onSubmit,
            enabled = state.canSubmit,
            loading = state.isLoading,
            modifier = Modifier.testTag("login_submit")
        )
        TextButton(onClick = onRegisterClick, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.login_to_register))
        }
    }
}

/** Moldura comum de login e cadastro: logotipo, título e o formulário rolável acima do teclado. */
@Composable
internal fun AuthScaffold(
    title: String,
    subtitle: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(32.dp))
            BrandTitle(large = true)
            Text(title, style = MaterialTheme.typography.headlineMedium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
internal fun MessageText(text: UiText, isError: Boolean) {
    Text(
        text = text.asString(),
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Preview
@Composable
private fun LoginPreview() {
    DrewSpeedTheme {
        LoginContent(
            state = LoginUiState(email = "drew@speed.com", error = UiText.Res(R.string.login_error_credentials)),
            onEmailChange = {},
            onPasswordChange = {},
            onTogglePassword = {},
            onSubmit = {},
            onRegisterClick = {}
        )
    }
}
