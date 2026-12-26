package com.termoso.android.ui.settings

import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.termoso.android.BuildConfig
import com.termoso.android.R
import com.termoso.android.ui.components.ChevronRow
import com.termoso.android.ui.components.IconTile
import com.termoso.android.ui.components.RowDivider
import com.termoso.android.ui.components.SwitchRow
import com.termoso.android.ui.security.findFragmentActivity
import com.termoso.android.update.AppUpdater
import com.termoso.android.update.Release
import com.termoso.android.update.UPDATES_ENABLED
import com.termoso.android.update.UpdateError
import com.termoso.android.update.UpdateException
import com.termoso.android.update.UpdatePrefs
import com.termoso.android.update.isStartCheckDue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Debug builds have another package name and key, so no release can replace them. */
val updatesEnabled: Boolean = UPDATES_ENABLED && !BuildConfig.DEBUG

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data class Ready(val file: File, val needsPermission: Boolean) : UpdateState
    /** [dialog]: the failure ends something started from a dialog, so it is told there too. */
    data class Failed(val error: UpdateError, val dialog: Boolean = false) : UpdateState
}

class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val updater = AppUpdater(app)
    private val prefs = UpdatePrefs(app)
    private var downloadJob: Job? = null

    internal var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    var checkOnStart by mutableStateOf(prefs.checkOnStart)
        private set

    fun setStartCheck(on: Boolean) {
        prefs.checkOnStart = on
        checkOnStart = on
    }

    /** Silent look for a newer release; only a find is shown, failures are retried next start. */
    fun checkAtStart() {
        if (!checkOnStart || !isStartCheckDue(prefs.lastStartCheck, System.currentTimeMillis())) return
        viewModelScope.launch {
            val release = try {
                withContext(Dispatchers.IO) { updater.check() }
            } catch (_: UpdateException) {
                return@launch
            }
            prefs.lastStartCheck = System.currentTimeMillis()
            if (release != null && state == UpdateState.Idle) state = UpdateState.Available(release)
        }
    }
    private fun launchUpdate(inDialog: Boolean, block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: UpdateException) {
            state = UpdateState.Failed(e.error, inDialog)
        }
    }

    fun check() {
        if (state == UpdateState.Checking || state is UpdateState.Downloading) return
        state = UpdateState.Checking
        launchUpdate(inDialog = false) {
            val release = withContext(Dispatchers.IO) { updater.check() }
            state = if (release == null) UpdateState.UpToDate else UpdateState.Available(release)
        }
    }

    fun download(release: Release) {
        state = UpdateState.Downloading(0)
        downloadJob = launchUpdate(inDialog = true) {
            val file = withContext(Dispatchers.IO) {
                var last = 0
                updater.download(release, coroutineContext) { percent ->
                    if (percent != last && isActive) {
                        last = percent
                        state = UpdateState.Downloading(percent)
                    }
                }
            }
            install(file)
        }
    }

    fun install(file: File) = launchUpdate(inDialog = true) {
        if (updater.canInstall()) {
            state = UpdateState.Ready(file, needsPermission = false)
            withContext(Dispatchers.IO) { updater.install(file) }
        } else {
            state = UpdateState.Ready(file, needsPermission = true)
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        state = UpdateState.Idle
    }

    fun dismiss() {
        state = UpdateState.Idle
    }

    fun failed(error: UpdateError) {
        state = UpdateState.Failed(error, dialog = true)
    }
}

/** One model per activity, shared by the settings rows and the dialogs at the root. */
@Composable
fun activityUpdateViewModel(): UpdateViewModel =
    viewModel(viewModelStoreOwner = checkNotNull(LocalContext.current.findFragmentActivity()))

/** The settings entries: check now, and whether to look at app start. */
@Composable
fun UpdateRows(model: UpdateViewModel = activityUpdateViewModel()) {
    val current = model.state
    ChevronRow(
        title = stringResource(R.string.update_check),
        subtitle = when (current) {
            UpdateState.Checking -> stringResource(R.string.update_checking)
            UpdateState.UpToDate -> stringResource(R.string.update_none)
            is UpdateState.Downloading -> stringResource(R.string.update_downloading, current.percent)
            is UpdateState.Failed -> stringResource(message(current.error))
            else -> stringResource(R.string.update_check_summary)
        },
        leading = { IconTile(Icons.Filled.SystemUpdate) },
        modifier = Modifier.clickable(onClick = model::check),
    )
    RowDivider()
    SwitchRow(
        title = stringResource(R.string.update_check_on_start),
        subtitle = stringResource(R.string.update_check_on_start_summary),
        checked = model.checkOnStart,
        onCheckedChange = model::setStartCheck,
    )
}

/** Looks for an update once the app is open and shows what the updater has to ask. */
@Composable
fun UpdateHost(model: UpdateViewModel = activityUpdateViewModel()) {
    val context = LocalContext.current
    val current = model.state
    LaunchedEffect(Unit) { model.checkAtStart() }
    when (current) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = model::dismiss,
            title = { Text(stringResource(R.string.update_available, current.release.version)) },
            // Release notes are shown as plain text, never rendered or linked.
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(current.release.notes, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { model.download(current.release) }) { Text(stringResource(R.string.update_install)) } },
            dismissButton = { TextButton(onClick = model::dismiss) { Text(stringResource(R.string.cancel)) } },
        )
        is UpdateState.Ready -> AlertDialog(
            onDismissRequest = model::dismiss,
            title = { Text(stringResource(R.string.update_install_now)) },
            text = if (current.needsPermission) {
                { Text(stringResource(R.string.update_allow_sources)) }
            } else {
                null
            },
            confirmButton = {
                TextButton(onClick = { model.install(current.file) }) { Text(stringResource(R.string.update_install_now)) }
            },
            dismissButton = {
                if (current.needsPermission) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                        runCatching { context.startActivity(intent) }
                            .onFailure { model.failed(UpdateError.Installer) }
                    }) { Text(stringResource(R.string.update_open_settings)) }
                } else {
                    TextButton(onClick = model::dismiss) { Text(stringResource(R.string.close)) }
                }
            },
        )
        is UpdateState.Downloading -> AlertDialog(
            // Only the button ends it, a stray tap must not.
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_downloading, current.percent)) },
            confirmButton = { TextButton(onClick = model::cancelDownload) { Text(stringResource(R.string.cancel)) } },
        )
        is UpdateState.Failed -> if (current.dialog) {
            AlertDialog(
                onDismissRequest = model::dismiss,
                text = { Text(stringResource(message(current.error))) },
                confirmButton = { TextButton(onClick = model::dismiss) { Text(stringResource(R.string.close)) } },
            )
        }
        else -> {}
    }
}

private fun message(error: UpdateError): Int = when (error) {
    UpdateError.Network -> R.string.update_error_network
    UpdateError.BadRelease -> R.string.update_error_release
    UpdateError.Checksum -> R.string.update_error_checksum
    UpdateError.WrongPackage -> R.string.update_error_package
    UpdateError.WrongSignature -> R.string.update_error_signature
    UpdateError.Installer -> R.string.update_error_installer
}
