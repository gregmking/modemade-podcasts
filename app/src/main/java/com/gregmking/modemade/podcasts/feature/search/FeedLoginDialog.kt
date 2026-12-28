package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.SurfaceTone
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.podcasts.core.design.IS_NOTHING_SKIN
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.network.FeedLogin
import com.gregmking.modemade.podcasts.data.network.LoginRequired

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeedLoginDialog(request: LoginRequired, dismiss: () -> Unit, submit: (FeedLogin) -> Unit) {
    var user by remember(request) { mutableStateOf("") }
    val password = remember(request) { TextFieldState() }
    val passwordFocus = remember { FocusRequester() }
    val valid = user.isNotBlank() && ':' !in user
    fun signIn() {
        if (valid) submit(FeedLogin(request.space, user, password.text.toString()))
    }
    val form: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.verticalScroll(rememberScrollState())) {
                Text(request.space.origin)
                if (request.rejected) Text(stringResource(R.string.login_failed), color = MaterialTheme.colorScheme.error)
                OutlinedTextField(user, { user = it }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                    isError = ':' in user,
                    supportingText = if (':' in user) ({ Text(stringResource(R.string.invalid_user)) }) else null,
                    label = { Text(stringResource(R.string.username)) })
                OutlinedSecureTextField(state = password, modifier = Modifier.focusRequester(passwordFocus),
                    onKeyboardAction = { signIn() },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                    label = { Text(stringResource(R.string.password)) })
            }
    }
    if (IS_NOTHING_SKIN) {
        // Keep the existing secure fields and validation; the neutral dialog is also SecureOn.
        Dialog(onDismissRequest = dismiss, properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)) {
            AppSurface(Modifier.widthIn(max = 420.dp).fillMaxWidth(), SurfaceTone.Surface) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppText(stringResource(R.string.private_feed), role = TextRole.Headline)
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f, fill = false)) { form(Modifier) }
                    AppButton(stringResource(R.string.sign_in), ::signIn, Modifier.fillMaxWidth(), enabled = valid)
                    AppButton(stringResource(R.string.cancel), dismiss, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
                }
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = dismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn,
        ),
        title = { Text(stringResource(R.string.private_feed)) },
        text = { form(Modifier) },
        confirmButton = {
            TextButton(::signIn, enabled = valid) {
                Text(stringResource(R.string.sign_in))
            }
        },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
