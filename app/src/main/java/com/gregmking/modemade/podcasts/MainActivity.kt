package com.gregmking.modemade.podcasts

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FoundationScreen() }
    }
}

// Temporary neutral UI; the two real style implementations will live in Modemade UI.
@Composable
private fun FoundationScreen() {
    val dark = isSystemInDarkTheme()
    val background = if (dark) Color(0xFF171717) else Color(0xFFF5F5F5)
    val foreground = if (dark) Color(0xFFF5F5F5) else Color(0xFF171717)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText(
            text = stringResource(R.string.foundation_title),
            modifier = Modifier.semantics { heading() },
            style = TextStyle(color = foreground, fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
        )
        BasicText(
            text = stringResource(R.string.foundation_flavor, stringResource(R.string.skin_name)),
            style = TextStyle(color = foreground, fontSize = 16.sp),
        )
        BasicText(
            text = stringResource(R.string.foundation_status),
            style = TextStyle(color = foreground, fontSize = 16.sp),
        )
    }
}
