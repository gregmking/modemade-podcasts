package com.gregmking.modemade.podcasts.feature.settings

import com.gregmking.modemade.podcasts.core.design.OFFERS_WALLPAPER_COLORS
import com.gregmking.modemade.podcasts.core.design.SkinLibraries
import com.gregmking.modemade.podcasts.core.ui.OptionButtons
import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import com.gregmking.modemade.podcasts.core.design.PageSide
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import com.gregmking.modemade.podcasts.core.design.SegmentGap
import com.gregmking.modemade.design.api.AppAboutCard
import com.gregmking.modemade.design.api.AppContentRow
import com.gregmking.modemade.design.api.AppDialog
import com.gregmking.modemade.design.api.AppSection
import com.gregmking.modemade.design.api.AppSettingBadge
import com.gregmking.modemade.design.api.AppSettingIcon
import com.gregmking.modemade.design.api.AppThemePreview
import com.gregmking.modemade.design.api.AppToggle
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.SettingTone
import com.gregmking.modemade.design.api.ThemeMode as UiThemeMode
import com.gregmking.modemade.design.api.UiSymbol
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import com.gregmking.modemade.podcasts.core.design.skinLicenseTitles
import com.gregmking.modemade.podcasts.core.design.skinLicenseText
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.BuildConfig
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.SkipIcon
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.core.ui.openSafely
import com.gregmking.modemade.podcasts.data.backup.Transfer
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PRIVACY_POLICY_URL = "https://github.com/gregmking/modemade-podcasts/blob/main/PRIVACY.md"

/**
 * Space between a row's icon and its title: Material's list item spacing (12 dp), which
 * [SegmentedListItem] uses, so the hand-built Theme row lines up with the others.
 */
private val LeadingGap = 12.dp

/**
 * A new GitHub issue, started with the app version, Android version and phone model, which help
 * with most bug reports. Nothing is sent until the person posts it, and they can edit it first.
 */
private fun feedbackUrl(): String {
    val body = "\n\n---\nModemade Podcasts ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
    return "https://github.com/gregmking/modemade-podcasts/issues/new?body=" + Uri.encode(body)
}

/** Settings: Playback, your shows, Downloads, Storage, Appearance and About. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onLicenses: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    // Your saved settings, already read when the app started: the switches never show defaults first.
    val saved by vm.state.collectAsStateWithLifecycle()
    val installed by vm.installedModels.collectAsStateWithLifecycle()
    val speechSize by vm.speechModelsSize.collectAsStateWithLifecycle()
    val kept by vm.keptAudio.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    var confirmClearAudio by rememberSaveable { mutableStateOf(false) }

    val files = rememberTransferActions()
    val idle = files.running == null

    SubScreen(stringResource(R.string.settings), contentPadding, onBack) {
        // Only if the screen opens before the app's first read of the store: rather than defaults, nothing, for a frame.
        val s = saved ?: return@SubScreen
        val keepPlaying = s.keepPlaying
        item("brand") {
            AppAboutCard(
                name = stringResource(R.string.app_name),
                version = BuildConfig.VERSION_NAME,
                mark = { Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize()) },
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                summary = if (kept > 0) Formatter.formatShortFileSize(context, kept) else null,
                tag = stringResource(R.string.about_tag),
            )
        }
        group(R.string.settings_playback)
        item {
            SkipRow(s.skipBackSeconds, forward = false, onChange = vm::setSkipBackSeconds, index = 0, count = 4)
        }
        item {
            SkipRow(s.skipForwardSeconds, forward = true, onChange = vm::setSkipForwardSeconds, index = 1, count = 4)
        }
        item {
            SettingRow(
                icon = AppIcons.PlaylistPlay, title = stringResource(R.string.keep_playing),
                subtitle = stringResource(R.string.keep_playing_summary), index = 2, count = 4, onClick = null,
                checked = keepPlaying,
                onCheckedChange = { on -> haptics.toggle(on); vm.setKeepPlaying(on) },
                tone = SettingTone.Green,
            )
        }
        item {
            // Found on the phone, from chapters and transcripts; nothing about what you hear leaves it.
            SettingRow(
                icon = AppIcons.AdOff, title = stringResource(R.string.skip_ad_setting),
                subtitle = stringResource(R.string.skip_ad_summary), index = 3, count = 4, onClick = null,
                checked = s.skipAdButton,
                onCheckedChange = { on -> haptics.toggle(on); vm.setSkipAdButton(on) },
                tone = SettingTone.Green,
            )
        }

        group(R.string.settings_your_shows)
        item {
            SettingRow(
                icon = AppIcons.Save, title = stringResource(R.string.back_up),
                subtitle = stringResource(if (files.running == Transfer.BackUp) R.string.backing_up else R.string.back_up_summary),
                index = 0, count = 4, onClick = files.backUp.takeIf { idle }, tone = SettingTone.Accent,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.Restore, title = stringResource(R.string.restore),
                subtitle = stringResource(if (files.running == Transfer.Restore) R.string.restoring else R.string.restore_summary),
                index = 1, count = 4, onClick = files.restore.takeIf { idle }, tone = SettingTone.Accent,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.UploadFile, title = stringResource(R.string.import_opml),
                subtitle = stringResource(if (files.running == Transfer.ImportOpml) R.string.opml_importing else R.string.import_opml_summary),
                index = 2, count = 4, onClick = files.importOpml.takeIf { idle }, tone = SettingTone.Accent,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.Download, title = stringResource(R.string.export_opml),
                subtitle = stringResource(R.string.export_opml_summary), index = 3, count = 4, onClick = files.exportOpml.takeIf { idle },
                tone = SettingTone.Accent,
            )
        }

        group(R.string.downloads)
        item {
            SettingRow(
                icon = AppIcons.Download, title = stringResource(R.string.auto_download),
                subtitle = stringResource(R.string.auto_download_summary), index = 0, count = 3, onClick = null,
                checked = s.autoDownload,
                onCheckedChange = { on -> haptics.toggle(on); vm.setAutoDownload(on) },
                tone = SettingTone.Cool,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.Wifi, title = stringResource(R.string.download_wifi_only),
                subtitle = stringResource(R.string.download_wifi_only_summary), index = 1, count = 3, onClick = null,
                checked = s.downloadOnWifiOnly,
                onCheckedChange = { on -> haptics.toggle(on); vm.setDownloadOnWifiOnly(on) },
                tone = SettingTone.Cool,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.DeleteSweep, title = stringResource(R.string.remove_played_downloads),
                subtitle = stringResource(R.string.remove_played_downloads_summary), index = 2, count = 3, onClick = null,
                checked = s.removePlayedDownloads,
                onCheckedChange = { on -> haptics.toggle(on); vm.setRemovePlayedDownloads(on) },
                tone = SettingTone.Cool,
            )
        }

        group(R.string.settings_storage)
        item {
            val rows = if (installed.isEmpty()) 1 else 2
            Column {
                SettingRow(
                    icon = AppIcons.Download, title = stringResource(R.string.remove_all_downloads),
                    subtitle = if (kept > 0) Formatter.formatShortFileSize(context, kept) else stringResource(R.string.kept_audio_none),
                    index = 0, count = rows, onClick = { confirmClearAudio = true }.takeIf { kept > 0 }, tone = SettingTone.Warm,
                )
                if (installed.isNotEmpty()) SettingRow(
                    icon = AppIcons.Delete, title = stringResource(R.string.remove_speech_models),
                    subtitle = speechSize.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) },
                    index = 1, count = rows, onClick = vm::removeSpeechModels, tone = SettingTone.Warm,
                )
            }
        }

        group(R.string.settings_appearance)
        item {
            val rowCount = if (OFFERS_WALLPAPER_COLORS) 2 else 1
            AppContentRow(GroupPosition(0, rowCount)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LeadingGap)) {
                        AppSettingBadge(SettingTone.Accent) { Icon(painterResource(AppIcons.Contrast), contentDescription = null) }
                        Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
                    }
                    AppThemePreview(
                        mode = UiThemeMode.valueOf(s.themeMode.name),
                        onMode = { vm.setThemeMode(ThemeMode.valueOf(it.name)) },
                        labels = listOf(
                            stringResource(R.string.theme_system),
                            stringResource(R.string.theme_light),
                            stringResource(R.string.theme_dark),
                        ),
                    )
                }
            }
        }

        if (OFFERS_WALLPAPER_COLORS) item {
            Spacer(Modifier.height(SegmentGap))
            AppToggle(
                label = stringResource(R.string.wallpaper_accent),
                checked = s.nothingWallpaperColors,
                onCheckedChange = vm::setNothingWallpaperColors,
                detail = stringResource(R.string.wallpaper_accent_summary),
                groupPosition = GroupPosition(1, 2),
                leading = { AppSettingIcon(UiSymbol.Settings, SettingTone.Accent) },
            )
        }

        group(R.string.settings_about)
        item { SettingRow(icon = AppIcons.Info, title = stringResource(R.string.version), subtitle = BuildConfig.VERSION_NAME, index = 0, count = 4, onClick = null, tone = SettingTone.Neutral) }
        item {
            val uriHandler = LocalUriHandler.current
            SettingRow(
                icon = AppIcons.Feedback, title = stringResource(R.string.send_feedback), subtitle = stringResource(R.string.send_feedback_summary),
                index = 1, count = 4, onClick = { uriHandler.openSafely(feedbackUrl()) },
                trailing = { Icon(painterResource(AppIcons.OpenInNew), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                tone = SettingTone.Neutral,
            )
        }
        item {
            val uriHandler = LocalUriHandler.current
            SettingRow(
                icon = AppIcons.Privacy, title = stringResource(R.string.privacy_policy), subtitle = null,
                index = 2, count = 4, onClick = { uriHandler.openSafely(PRIVACY_POLICY_URL) },
                trailing = { Icon(painterResource(AppIcons.OpenInNew), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                tone = SettingTone.Neutral,
            )
        }
        item {
            SettingRow(
                icon = AppIcons.Description, title = stringResource(R.string.licenses), subtitle = null,
                index = 3, count = 4, onClick = onLicenses,
                trailing = { Icon(painterResource(AppIcons.ChevronRight), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                tone = SettingTone.Neutral,
            )
        }
    }
    if (confirmClearAudio) AppDialog(
        stringResource(R.string.clear_downloads_title), stringResource(R.string.clear_downloads_message),
        stringResource(R.string.remove_all_downloads), stringResource(R.string.cancel),
        onConfirm = { confirmClearAudio = false; vm.clearKeptAudio() }, onDismiss = { confirmClearAudio = false },
    )
}

/** How far one of the skip buttons goes. */
@Composable
internal fun SkipRow(seconds: Int, forward: Boolean, onChange: (Int) -> Unit, index: Int, count: Int) {
    val choices = SettingsRepository.SKIP_SECONDS
    OptionsRow(
        icon = { SkipIcon(seconds, forward, contentDescription = null) },
        title = stringResource(if (forward) R.string.skip_forward_setting else R.string.skip_back_setting),
        subtitle = pluralStringResource(R.plurals.seconds, seconds, seconds),
        options = choices.map { formatNumber(it) },
        descriptions = choices.map { pluralStringResource(R.plurals.seconds, it, it) },
        selected = choices.indexOf(seconds),
        onSelect = { onChange(choices[it]) },
        index = index, count = count,
    )
}

/**
 * A setting with a few choices, side by side under its title as a connected button group: the
 * chosen one morphs to a full pill and the pressed one widens slightly.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OptionsRow(
    icon: @Composable () -> Unit,
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    index: Int,
    count: Int,
    subtitle: String? = null,
    /** What TalkBack reads for each option, where its label alone isn't enough ("10"). */
    descriptions: List<String>? = null,
) {
    AppContentRow(GroupPosition(index, count), modifier = Modifier.padding(bottom = SegmentGap)) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LeadingGap)) {
                AppSettingBadge(SettingTone.Green) { icon() }
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OptionButtons(options, selected, onSelect, Modifier.padding(top = 12.dp), descriptions)
        }
    }
}

/** A license whose full text ships with the app. */
private enum class License(val title: String, @param:RawRes val text: Int) {
    Apache("Apache License 2.0", R.raw.license_apache_2_0),
    Ofl("SIL Open Font License 1.1 (Google Sans Flex)", R.raw.license_ofl_google_sans_flex),
    Mit("MIT License (MaterialKolor)", R.raw.license_mit_materialkolor),
    Silero("MIT License (Silero VAD)", R.raw.license_silero_vad_mit),
}

/** Everything bundled in the app, and its license. */
private val Libraries = listOf(
    "Android Jetpack: Compose, Material 3, Navigation 3, Lifecycle, DataStore, Room, WorkManager" to "Apache License 2.0",
    "AndroidX Media3 (ExoPlayer, MediaSession, Cast)" to "Apache License 2.0",
    "MaterialKolor" to "MIT License; based on Material Color Utilities, Apache License 2.0",
    "Guava" to "Apache License 2.0",
    "OkHttp and Okio" to "Apache License 2.0",
    "Coil" to "Apache License 2.0",
    "Reorderable" to "Apache License 2.0",
    "sherpa-onnx and ONNX Runtime" to "Apache License 2.0; ONNX Runtime, MIT License",
    "Moonshine speech models (downloaded when first used)" to "MIT License",
    "Silero VAD" to "MIT License",
    "Apache Commons Compress" to "Apache License 2.0",
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache License 2.0",
    "Dagger and Hilt" to "Apache License 2.0",
    "Google Sans Flex" to "SIL Open Font License 1.1",
)

/** Settings › Open-source licenses: what's bundled, then each license's full text. */
@Composable
fun LicensesScreen(contentPadding: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    val texts = remember(context) {
        License.entries.map { LicenseText(it.title) { rewrapped(context.resources.openRawResource(it.text).bufferedReader().use { file -> file.readText() }) } } +
            skinLicenseTitles().mapIndexed { i, title -> LicenseText(title) { skinLicenseText(context, i) } }
    }
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    SubScreen(stringResource(R.string.licenses), contentPadding, onBack) {
        val libraries = Libraries + SkinLibraries
        itemsIndexed(libraries) { i, (name, license) ->
            SettingRow(icon = null, title = name, subtitle = license, index = i, count = libraries.size, onClick = null)
        }
        group(R.string.license_texts)
        itemsIndexed(texts, key = { i, _ -> "license-$i" }) { i, license ->
            val expanded = open == i
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, Motion.component(), label = "license-chevron")
            SettingRow(
                icon = null, title = license.title, subtitle = null, index = i, count = texts.size,
                onClick = { open = if (expanded) null else i },
                trailing = {
                    Icon(
                        painterResource(AppIcons.KeyboardArrowDown),
                        contentDescription = stringResource(if (expanded) R.string.hide else R.string.show),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(rotation),
                    )
                },
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(Motion.surface()) + fadeIn(Motion.fade()),
                exit = shrinkVertically(Motion.surface()) + fadeOut(Motion.fade()),
            ) {
                val text by produceState("", license) { value = withContext(Dispatchers.IO) { license.read() } }
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                )
            }
        }
    }
}

/** A license's name, and a way to read its full text, which touches the disk. */
private class LicenseText(val title: String, val read: () -> String)

/** The files wrap lines at 80 columns; each paragraph is wrapped to the screen instead. */
private fun rewrapped(text: String): String = text.split(Regex("\\n\\s*\\n"))
    .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }

/** A settings page: its name, then its rows. */
@Composable
private fun SubScreen(title: String, contentPadding: PaddingValues, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val layoutDirection = LocalLayoutDirection.current
    PlatformPage(title, null, large = true, onBack = onBack,
        modifier = Modifier.padding(start = contentPadding.calculateStartPadding(layoutDirection), end = contentPadding.calculateEndPadding(layoutDirection)), actions = {}) {
        // Clears the mini player and the system navigation, which rows scroll behind.
        LazyColumn(contentPadding = PaddingValues(start = PageSide, end = PageSide, bottom = contentPadding.calculateBottomPadding() + 24.dp), modifier = Modifier.fillMaxSize()) { content() }
    }
}

private fun LazyListScope.group(@StringRes label: Int) = item {
    AppSection(stringResource(label), Modifier.padding(top = 18.dp, bottom = 6.dp))
}
