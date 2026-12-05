package com.twinndroid.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.twinndroid.R
import com.twinndroid.data.ApkSpec
import com.twinndroid.data.AssetLookup
import com.twinndroid.data.ApkSpecs
import com.twinndroid.data.LabGet
import com.twinndroid.data.LabLink
import com.twinndroid.data.UpdateChecker
import com.twinndroid.data.UpdateDownloader
import com.twinndroid.data.VerifyResult
import com.twinndroid.install.InstallResult
import com.twinndroid.install.SessionInstaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch

/** Where a download-and-install is. */
private sealed interface InstallStage {
    data object Idle : InstallStage
    data object Looking : InstallStage
    data object Downloading : InstallStage
    data object Checking : InstallStage
    data object Installing : InstallStage
    data class Failed(val reason: String) : InstallStage
}

/** How many install dialogs are showing. Only one at a time: callers ignore taps while [active]. */
object ApkInstallGate {
    private var count by mutableIntStateOf(0)
    val active: Boolean get() = count > 0
    internal fun enter() { count++ }
    internal fun leave() { count = (count - 1).coerceAtLeast(0) }
}

/** Downloading: a bobbing icon over a bar that glides to each new fraction ([progress] is -1 when the size is unknown). */
@Composable
private fun DownloadingBlock(progress: Float, @StringRes text: Int) {
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bobY",
    )
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(300), label = "progress")
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Download, null, Modifier.size(32.dp).offset(y = bob.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.padding(top = 8.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.padding(top = 6.dp))
        if (progress in 0f..1f) {
            LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.padding(top = 4.dp))
            Text("${(shown * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Looking, checking (round spinner) and installing (pulsing icon over a bar): none has a known length. */
@Composable
private fun BusyBlock(@StringRes text: Int, icon: ImageVector, linear: Boolean) {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.92f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseScale",
    )
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (linear) Icon(icon, null, Modifier.size(32.dp).scale(pulse), tint = MaterialTheme.colorScheme.primary)
        else CircularProgressIndicator(Modifier.size(40.dp))
        Spacer(Modifier.padding(top = 8.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodySmall)
        if (linear) {
            Spacer(Modifier.padding(top = 6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * Downloads [spec]'s official APK, checks it against that spec's own key and hands it to the installer.
 * A null [url] means look up the latest release's asset first. [onDone] gets true once Android accepted
 * the install and false for everything else (cancel, failure, dismiss).
 *
 * With [startOnShow] false the dialog first shows [details] and a [confirmLabel] button; that button
 * runs [onConfirmWithoutInstall] when given (for example "open the release page"), else starts the install.
 */
@Composable
fun ApkInstallDialog(
    spec: ApkSpec,
    title: String,
    url: String?,
    onDone: (installed: Boolean) -> Unit,
    startOnShow: Boolean = true,
    confirmLabel: String = "",
    onConfirmWithoutInstall: (() -> Unit)? = null,
    details: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLab = spec == ApkSpecs.LAB
    var stage by remember { mutableStateOf<InstallStage>(InstallStage.Idle) }
    // Written from the download's IO thread; snapshot state is safe to write from any thread.
    var progress by remember { mutableFloatStateOf(-1f) }
    var job by remember { mutableStateOf<Job?>(null) }

    // Leaving composition (dismiss, finish, anything) stops a running download and deletes this spec's file.
    DisposableEffect(Unit) {
        ApkInstallGate.enter()
        onDispose {
            job?.cancel()
            UpdateDownloader.cleanup(context, spec)
            ApkInstallGate.leave()
        }
    }

    val errDownload = stringResource(R.string.update_err_download)
    // Each failure names the key of the app being installed, never the other one's.
    val errSigner = stringResource(if (isLab) R.string.lab_err_signer else R.string.update_err_signer)
    val errOlder = stringResource(R.string.update_err_older)
    val errUnreadable = stringResource(if (isLab) R.string.lab_err_unreadable else R.string.update_err_unreadable)
    val errInstall = stringResource(if (isLab) R.string.lab_err_install else R.string.update_err_install)
    val errNotAttached = stringResource(R.string.lab_not_attached)
    // A failed lookup is a connection problem, so it reuses the download failure text.

    fun start() {
        progress = -1f
        // Set before launching, so a second tap can't start a second job.
        stage = if (url == null) InstallStage.Looking else InstallStage.Downloading
        job = scope.launch {
            val assetUrl = url ?: when (val found = UpdateChecker.latestAsset(spec.assetName)) {
                is AssetLookup.Found -> found.url
                AssetLookup.NotAttached -> { stage = InstallStage.Failed(errNotAttached); return@launch }
                AssetLookup.Failed -> { stage = InstallStage.Failed(errDownload); return@launch }
            }
            stage = InstallStage.Downloading
            val file = try {
                UpdateDownloader.download(context, spec, assetUrl) { progress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                stage = InstallStage.Failed(errDownload)
                return@launch
            }
            stage = InstallStage.Checking
            when (UpdateDownloader.verify(context, spec, file)) {
                VerifyResult.Ok -> {
                    stage = InstallStage.Installing
                    val result = try {
                        // The package being installed is the spec's own, so Lab is never mistaken for TwinnDroid.
                        SessionInstaller.install(context, spec.packageName, listOf(file))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        InstallResult(false, e.message.orEmpty())
                    }
                    if (result.success || result.cancelled) onDone(result.success)
                    else stage = InstallStage.Failed(errInstall)
                }
                VerifyResult.WrongSigner -> stage = InstallStage.Failed(errSigner)
                VerifyResult.NotNewer -> stage = InstallStage.Failed(errOlder)
                VerifyResult.Unreadable -> stage = InstallStage.Failed(errUnreadable)
            }
        }
    }

    fun cancel() {
        val running = job
        job = null
        // A dialog that started by itself has no idle screen to go back to, so it closes.
        if (!startOnShow) stage = InstallStage.Idle
        // Wait for the download loop to stop before deleting, so it can't write after the delete.
        scope.launch {
            running?.cancelAndJoin()
            UpdateDownloader.cleanup(context, spec)
            if (startOnShow) onDone(false)
        }
    }

    LaunchedEffect(Unit) { if (startOnShow) start() }

    val busy = stage is InstallStage.Looking || stage is InstallStage.Downloading ||
        stage is InstallStage.Checking || stage is InstallStage.Installing
    AlertDialog(
        onDismissRequest = { if (stage is InstallStage.Installing || !busy) onDone(false) else cancel() },
        icon = { Icon(Icons.Rounded.SystemUpdate, null) },
        title = { Text(title) },
        text = {
            Column {
                details?.invoke()
                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 8 }) togetherWith (fadeOut(tween(250)) + slideOutVertically(tween(250)) { -it / 8 }) },
                    label = "installStage",
                ) { st ->
                    // Only the stage's kind picks the content; progress is read live inside it
                    when (st) {
                        InstallStage.Idle -> {}
                        InstallStage.Looking -> BusyBlock(R.string.lab_looking, Icons.Rounded.Search, linear = false)
                        InstallStage.Downloading -> DownloadingBlock(progress, if (isLab) R.string.lab_downloading else R.string.update_downloading)
                        InstallStage.Checking -> BusyBlock(R.string.update_checking, Icons.Rounded.Verified, linear = false)
                        InstallStage.Installing -> BusyBlock(R.string.update_installing, Icons.Rounded.SystemUpdate, linear = true)
                        is InstallStage.Failed -> Column {
                            Spacer(Modifier.padding(top = 12.dp))
                            Text(st.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (stage) {
                InstallStage.Idle -> if (!startOnShow) {
                    Button(onClick = { onConfirmWithoutInstall?.invoke() ?: start() }) { Text(confirmLabel) }
                }
                is InstallStage.Failed -> Button(onClick = {
                    // Lab's APK may not be on the latest release, so Lab opens the list instead.
                    context.openUrl(if (isLab) UpdateChecker.RELEASES_URL else UpdateChecker.LATEST_RELEASE_URL)
                    onDone(false)
                }) { Text(stringResource(R.string.update_open_page)) }
                InstallStage.Looking, InstallStage.Downloading -> TextButton(onClick = { cancel() }) { Text(stringResource(R.string.cancel)) }
                else -> {}
            }
        },
        dismissButton = {
            if (!busy || stage is InstallStage.Installing) TextButton(onClick = { onDone(false) }) { Text(stringResource(R.string.update_dismiss)) }
        },
    )
}

/** What a Get Lab button needs: whether Lab is installed and what to do on tap. */
class LabAccess(val installed: Boolean, val onClick: (packageName: String?) -> Unit)

/**
 * Shared by the three Get Lab buttons. Opens Lab, installs it in the app (showing [ApkInstallDialog])
 * or opens the release page, per [LabLink.getAction]. [installed] is re-read when the dialog closes
 * and whenever the app resumes, so the button flips to Open Lab after the install.
 */
@Composable
fun rememberLabAccess(): LabAccess {
    val context = LocalContext.current
    var installed by remember { mutableStateOf(LabLink.installed(context)) }
    // Saved, so a rotation brings the dialog back (it restarts the download itself).
    var opening by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) installed = LabLink.installed(context)
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    if (opening) {
        // Lab targets an old Android version for its engine, so Play Protect warns about it. Say so first.
        ApkInstallDialog(
            ApkSpecs.LAB,
            stringResource(R.string.lab_getting),
            null,
            onDone = {
                opening = false
                installed = LabLink.installed(context)
            },
            details = { Text(stringResource(R.string.lab_play_protect), style = MaterialTheme.typography.bodySmall) },
        )
    }
    return LabAccess(installed) { pkg ->
        when (LabLink.getAction(context)) {
            // One dialog at a time, this one or the update dialog.
            LabGet.INSTALL_IN_APP -> if (!opening && !ApkInstallGate.active) opening = true
            else -> LabLink.open(context, pkg)
        }
    }
}
