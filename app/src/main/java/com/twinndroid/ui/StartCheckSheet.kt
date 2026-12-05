package com.twinndroid.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twinndroid.R
import com.twinndroid.data.IssueKind
import com.twinndroid.engine.CrashCause
import com.twinndroid.engine.StartAdvice
import com.twinndroid.engine.TamperRisk
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * "Why won't it start?": starts the clone, watches it for a few seconds and says what went wrong in plain
 * words, with the log behind it and the ways out. Without Shizuku it shows the original's tamper scan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartCheckSheet(vm: MainViewModel, check: StartCheck) {
    val context = LocalContext.current
    val sandbox: SandboxViewModel = viewModel()
    val spaces: SpacesViewModel = viewModel()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showLog by rememberSaveable { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var pickingSpace by remember { mutableStateOf(false) }
    val lab = rememberLabAccess()
    // Asks the phone again once Shizuku was granted from the sheet (the check re-runs and leaves needsShizuku)
    LaunchedEffect(check.needsShizuku, check.running) { spaces.loadLimit() }

    val result = check.result
    val tamper = check.tamper
    val cause = result?.cause
    val canTrySpace = StartAdvice.spaceAllowed(spaces.limit) && vm.sourceInstalled(check.sourcePackage)
    val suggestions = StartAdvice.suggestions(cause, canTrySpace)
    // Without a result (no Shizuku) the buttons only make sense once the scan says something is wrong.
    val showButtons = !check.noLauncher && suggestions.any && (result != null || (check.needsShizuku && tamper != null && tamper.risk != TamperRisk.NONE))

    if (reporting) {
        ReportSheet(
            ReportStart(
                IssueKind.APP_COMPAT,
                StartAdvice.reportPrefill(
                    sourceLabel = check.sourceLabel,
                    sourcePackage = check.sourcePackage,
                    sourceVersion = check.sourceVersion,
                    cause = cause,
                    evidence = result?.evidence,
                    tamper = tamper?.let { t -> t.product?.let { "${t.risk.name}: $it" } ?: t.risk.name },
                ),
            ),
            onDismiss = { reporting = false },
        )
    }
    if (pickingSpace) {
        SpacePickerDialog(
            spaces.spaces,
            canCreate = spaces.canCreate,
            onPick = { pickingSpace = false; spaces.installOriginal(check.sourcePackage, it.userId) },
            onNew = { pickingSpace = false; spaces.installOriginal(check.sourcePackage, null) },
            onDismiss = { pickingSpace = false },
        )
    }
    spaces.message?.let { text ->
        AlertDialog(
            onDismissRequest = { spaces.message = null },
            confirmButton = { TextButton(onClick = { spaces.message = null }) { Text(stringResource(R.string.ok)) } },
            text = { Text(text) },
        )
    }

    ModalBottomSheet(onDismissRequest = vm::closeStartCheck, sheetState = sheet) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.start_check), style = MaterialTheme.typography.titleLarge)
            Text(check.label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

            if (check.running) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.padding(end = 16.dp), strokeWidth = 3.dp)
                    Text(stringResource(R.string.start_check_running, check.label), Modifier.weight(1f))
                }
            }

            if (check.noLauncher) {
                Text(stringResource(R.string.start_no_launcher), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = { reporting = true }) { Text(stringResource(R.string.report_this_app)) }
            }

            if (check.error != null) {
                Text(stringResource(R.string.start_check_failed, check.error), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            } else if (result != null) {
                Text(
                    stringResource(causeText(result.cause)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (result.cause == CrashCause.STARTED_FINE) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                )
                if (result.cause != CrashCause.STARTED_FINE && !result.evidence.isNullOrBlank()) {
                    Text(
                        stringResource(R.string.start_evidence, result.evidence),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (result.lines.isNotEmpty()) {
                    TextButton(onClick = { showLog = !showLog }) {
                        Text(stringResource(if (showLog) R.string.start_hide_log else R.string.start_show_log))
                    }
                    if (showLog) {
                        val text = result.lines.joinToString("\n")
                        SelectionContainer {
                            Column(
                                Modifier.fillMaxWidth().heightIn(max = 260.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp),
                            ) {
                                Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp)
                            }
                        }
                        OutlinedButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("TwinnDroid start log", text))
                        }) { Text(stringResource(R.string.start_copy_log)) }
                    }
                }
            }

            if (check.needsShizuku) {
                Text(stringResource(R.string.start_needs_shizuku), style = MaterialTheme.typography.bodyMedium)
                if (tamper != null) {
                    when (tamper.risk) {
                        TamperRisk.SHIELD -> Text(
                            stringResource(R.string.tamper_shield, tamper.product ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TamperRisk.INTEGRITY -> Text(stringResource(R.string.tamper_integrity), style = MaterialTheme.typography.bodyMedium)
                        TamperRisk.NONE -> Text(
                            stringResource(R.string.start_no_scan_result),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (showButtons) {
                Spacer(Modifier.height(4.dp))
                ButtonRow {
                    if (suggestions.sandbox) {
                        Button(onClick = { vm.startCheckToSandbox(sandbox::addUnchanged) }) { Text(stringResource(R.string.start_try_sandbox)) }
                    }
                    if (suggestions.space) {
                        OutlinedButton(onClick = { pickingSpace = true }) { Text(stringResource(R.string.start_try_space)) }
                    }
                    if (suggestions.lab) {
                        // The original app's package, not the clone's.
                        OutlinedButton(onClick = { lab.onClick(check.sourcePackage) }) {
                            Text(stringResource(if (lab.installed) R.string.lab_open_app else R.string.lab_get))
                        }
                    }
                    if (suggestions.report) {
                        OutlinedButton(onClick = { reporting = true }) { Text(stringResource(R.string.report_this_app)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = vm::closeStartCheck) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

private fun causeText(cause: CrashCause): Int = when (cause) {
    CrashCause.SIGNATURE_CHECK -> R.string.start_cause_signature
    CrashCause.ANTI_TAMPER -> R.string.start_cause_tamper
    CrashCause.MISSING_PART -> R.string.start_cause_missing
    CrashCause.PERMISSION -> R.string.start_cause_permission
    CrashCause.STARTED_FINE -> R.string.start_cause_fine
    CrashCause.UNKNOWN -> R.string.start_cause_unknown
}
