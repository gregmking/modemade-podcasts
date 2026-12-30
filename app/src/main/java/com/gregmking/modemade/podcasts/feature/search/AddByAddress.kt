package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppListRow
import com.gregmking.modemade.design.api.AppSymbol
import com.gregmking.modemade.design.api.AppTextField
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AlertDialog
import com.gregmking.modemade.podcasts.core.ui.TextButton

/** Asks for the address. It belongs outside the list, which lets go of rows that are out of sight. */
@Composable
internal fun AddressDialog(open: (String) -> Unit, close: () -> Unit) {
    val field = rememberTextFieldState()
    val add = {
        // Read when it runs, not when the button was drawn.
        val typed = field.text.toString().trim()
        if (typed.isNotEmpty()) { close(); open(typed) }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.search_add_by_address)) },
        text = { AppTextField(field, stringResource(R.string.feed_address), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false), onKeyboardAction = add) },
        confirmButton = { TextButton(add, enabled = field.text.isNotBlank()) { Text(stringResource(R.string.add_show)) } },
        dismissButton = { TextButton(close) { Text(stringResource(R.string.cancel)) } },
    )
}
