package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.core.ui.Text
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.gregmking.modemade.design.api.AppTextField
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AlertDialog
import com.gregmking.modemade.podcasts.core.ui.TextButton

/** Asks for the address. It belongs outside the list, which lets go of rows that are out of sight. */
@Composable
internal fun AddressDialog(open: (String) -> Unit, close: () -> Unit) {
    val field = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val add = {
        // Read when it runs, not when the button was drawn.
        val typed = field.text.toString().trim()
        if (typed.isNotEmpty()) { close(); open(typed) }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.search_add_by_address)) },
        text = { AppTextField(field, stringResource(R.string.feed_address), Modifier.focusRequester(focus), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false), onKeyboardAction = add) },
        confirmButton = { TextButton(add, enabled = field.text.isNotBlank()) { Text(stringResource(R.string.add_show)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}
