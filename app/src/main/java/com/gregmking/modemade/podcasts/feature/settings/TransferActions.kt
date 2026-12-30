package com.gregmking.modemade.podcasts.feature.settings

import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.podcasts.data.backup.TransferProgress
import android.content.ActivityNotFoundException
import android.content.res.Resources
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.LocalSnackbarHostState
import com.gregmking.modemade.podcasts.core.ui.formatNumber
import com.gregmking.modemade.podcasts.data.backup.BackupFile
import com.gregmking.modemade.podcasts.data.backup.LibraryTransfers
import com.gregmking.modemade.podcasts.data.backup.RestoreResult
import com.gregmking.modemade.podcasts.data.backup.Transfer
import com.gregmking.modemade.podcasts.data.backup.TransferResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** The screens' way to [LibraryTransfers], which outlives them. */
@HiltViewModel
class TransfersViewModel @Inject constructor(private val transfers: LibraryTransfers) : ViewModel() {
    val running = transfers.running
    val progress = transfers.progress
    val results = transfers.results
    fun backUp(uri: Uri) = transfers.backUp(uri)
    fun restore(uri: Uri) = transfers.restore(uri)
    fun importOpml(uri: Uri) = transfers.importOpml(uri)
    fun exportOpml(uri: Uri) = transfers.exportOpml(uri)
}

/** Backups and OPML files through Android's file picker. The app frame shows how each one went. */
@Stable
class TransferActions(
    val running: Transfer?,
    val backUp: () -> Unit,
    val restore: () -> Unit,
    val importOpml: () -> Unit,
    val exportOpml: () -> Unit,
    /** How far [running] is, when that can be told. */
    val progress: TransferProgress? = null,
)

@Composable
fun rememberTransferActions(
    vm: TransfersViewModel = hiltViewModel(),
    snackbar: SnackbarHostState = LocalSnackbarHostState.current,
): TransferActions {
    val running by vm.running.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BackupFile.MIME)) { uri -> uri?.let(vm::backUp) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::restore) }
    val saveOpml = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-opml")) { uri -> uri?.let(vm::exportOpml) }
    val openOpml = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importOpml) }
    return remember(running, progress, resources, snackbar) {
        // A phone without a file picker can't do any of these.
        fun pick(transfer: Transfer, launch: () -> Unit): () -> Unit = {
            try {
                launch()
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbar.showSnackbar(resources.failed(transfer)) }
            }
        }
        TransferActions(
            running = running,
            backUp = pick(Transfer.BackUp) { saveBackup.launch("modemade-podcasts-backup-${LocalDate.now()}.json") },
            restore = pick(Transfer.Restore) { openBackup.launch(arrayOf(BackupFile.MIME, "application/octet-stream", "*/*")) },
            // Other apps label OPML files every way there is; let the person pick any file.
            importOpml = pick(Transfer.ImportOpml) { openOpml.launch(arrayOf("text/x-opml", "text/xml", "application/xml", "application/octet-stream", "*/*")) },
            exportOpml = pick(Transfer.ExportOpml) { saveOpml.launch("modemade-podcasts-subscriptions.opml") },
            progress = progress,
        )
    }
}

/** What an import is doing: "Following shows · 22 of 38", once it knows how many there are. */
@Composable
internal fun importingLabel(progress: TransferProgress?): String =
    if (progress == null) stringResource(R.string.opml_importing)
    else stringResource(R.string.opml_importing_count, formatNumber(progress.done), formatNumber(progress.total))

/** What to say about a finished transfer. */
internal fun Resources.message(result: TransferResult): String = when (result) {
    is TransferResult.BackedUp -> {
        val c = result.contents
        val what = counts(c.shows.size, c.episodes.size, c.listens.size)
        if (what.isEmpty()) getString(R.string.backed_up_settings) else getString(R.string.backed_up, what)
    }
    is TransferResult.Restored -> restored(result.result)
    is TransferResult.Imported -> listOfNotNull(
        if (result.followed == 0 && result.failed > 0) null
        else getQuantityString(R.plurals.opml_imported, result.followed, formatNumber(result.followed)),
        unread(result.failed),
    ).joinToString(". ")
    TransferResult.NoFeeds -> getString(R.string.opml_empty)
    TransferResult.Exported -> getString(R.string.opml_exported)
    is TransferResult.Failed -> failed(result.transfer)
}

private fun Resources.restored(r: RestoreResult): String {
    val what = counts(r.shows, r.episodes, r.listens)
    val problems = listOfNotNull(
        unread(r.failedShows),
        if (r.missingEpisodes > 0) getQuantityString(R.plurals.restore_missing_episodes, r.missingEpisodes, formatNumber(r.missingEpisodes)) else null,
    )
    val done = when {
        what.isNotEmpty() -> getString(R.string.restored, what)
        problems.isNotEmpty() -> if (r.settings) getString(R.string.restored_settings) else null
        r.settings -> getString(R.string.restored_settings_only)
        else -> getString(R.string.restore_nothing_new)
    }
    return (listOfNotNull(done) + problems).joinToString(". ")
}

/** "12 shows · 48 episodes · 90 listens", without any that are none. */
private fun Resources.counts(shows: Int, episodes: Int, listens: Int): String =
    listOf(R.plurals.show_count to shows, R.plurals.episode_count to episodes, R.plurals.backup_listens to listens)
        .filter { it.second > 0 }
        .joinToString(" · ") { (id, n) -> getQuantityString(id, n, formatNumber(n)) }

private fun Resources.unread(shows: Int): String? =
    if (shows > 0) getQuantityString(R.plurals.opml_some_failed, shows, formatNumber(shows)) else null

private fun Resources.failed(transfer: Transfer): String = getString(
    when (transfer) {
        Transfer.BackUp -> R.string.back_up_failed
        Transfer.Restore -> R.string.restore_failed
        Transfer.ImportOpml -> R.string.opml_unreadable
        Transfer.ExportOpml -> R.string.opml_export_failed
    },
)
