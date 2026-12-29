package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

/** A way in for a show that search doesn't find: its feed's own address. */
@Composable
internal fun AddByAddress(open: (String) -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    AppListRow(stringResource(R.string.search_add_by_address), Modifier.padding(top = 24.dp), subtitle = stringResource(R.string.search_add_by_address_summary), onClick = { asking = true },
        leading = { AppSymbol(UiSymbol.Add) }, trailing = { AppSymbol(UiSymbol.ChevronRight) }, groupPosition = GroupPosition(0, 1))
    if (!asking) return
    val field = remember { TextFieldState() }
    val add = {
        // Read when it runs, not when the button was drawn.
        val typed = field.text.toString().trim()
        if (typed.isNotEmpty()) { asking = false; open(typed) }
    }
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.search_add_by_address)) },
        text = { AppTextField(field, stringResource(R.string.feed_address), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false), onKeyboardAction = add) },
        confirmButton = { TextButton(add, enabled = field.text.isNotBlank()) { Text(stringResource(R.string.add_show)) } },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
