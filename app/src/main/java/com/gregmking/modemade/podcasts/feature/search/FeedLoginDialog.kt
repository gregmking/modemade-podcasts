package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.autofill.ContentType
import com.gregmking.modemade.design.api.AppTextField
import com.gregmking.modemade.podcasts.core.ui.AlertDialog
import com.gregmking.modemade.podcasts.core.ui.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.input.TextFieldState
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
    val user = remember(request) { TextFieldState() }
    val name = user.text.toString()
    val password = remember(request) { TextFieldState() }
    val passwordFocus = remember { FocusRequester() }
    fun valid(name: String) = name.isNotBlank() && ':' !in name
    // Reads the fields when it runs. Compose may keep an earlier copy of this callback, so nothing typed may be captured.
    val signIn = {
        val typed = user.text.toString()
        if (valid(typed)) submit(FeedLogin(request.space, typed, password.text.toString()))
    }
    // Nothing's dialog already scrolls what it holds.
    val scroll = if (!MATERIAL_SCREENS) Modifier else Modifier.verticalScroll(rememberScrollState())
    val form: @Composable () -> Unit = {
            Column(scroll, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(request.space.origin)
                if (request.rejected) Text(stringResource(R.string.login_failed), color = MaterialTheme.colorScheme.error)
                AppTextField(user, stringResource(R.string.username), Modifier.semantics { contentType = ContentType.Username },
                    error = if (':' in name) stringResource(R.string.invalid_user) else null,
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    onKeyboardAction = { passwordFocus.requestFocus() })
                AppTextField(password, stringResource(R.string.password),
                    Modifier.focusRequester(passwordFocus).semantics { contentType = ContentType.Password }, secret = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                    onKeyboardAction = signIn)
            }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn,
        ),
        title = { Text(stringResource(R.string.private_feed)) },
        text = form,
        confirmButton = {
            TextButton(signIn, enabled = valid(name)) {
                Text(stringResource(R.string.sign_in))
            }
        },
        dismissButton = { TextButton(dismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
