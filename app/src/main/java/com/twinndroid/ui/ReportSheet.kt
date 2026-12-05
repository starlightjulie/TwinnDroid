package com.twinndroid.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.twinndroid.BuildConfig
import com.twinndroid.R
import com.twinndroid.data.DeviceInfo
import com.twinndroid.data.IssueDraft
import com.twinndroid.data.IssueFields
import com.twinndroid.data.IssueKind
import com.twinndroid.data.IssueLink
import com.twinndroid.data.OfficialBuild

/**
 * Where the report sheet starts. A null [kind] shows the three choices first.
 * [prefill] holds form field ids (see [IssueFields]) with the text to start them on.
 */
data class ReportStart(val kind: IssueKind? = null, val prefill: Map<String, String> = emptyMap())

/** What TwinnDroid knows about this phone, used to fill in the device fields of a report. */
fun DeviceInfo.Companion.current(context: Context): DeviceInfo = DeviceInfo(
    twinnVersion = BuildConfig.VERSION_NAME,
    official = OfficialBuild.isOfficial(context),
    android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    phone = "${Build.MANUFACTURER} ${Build.MODEL}",
)

@StringRes
private fun problemLabel(option: String): Int = when (option) {
    "Won't install" -> R.string.report_problem_install
    "Closes straight away" -> R.string.report_problem_closes
    "Crashes later" -> R.string.report_problem_crashes
    "Sign-in fails" -> R.string.report_problem_signin
    else -> R.string.report_problem_other
}

@StringRes
private fun triedLabel(option: String): Int = when (option) {
    "As a clone" -> R.string.report_tried_clone
    "In the sandbox" -> R.string.report_tried_sandbox
    "In a space" -> R.string.report_tried_space
    else -> R.string.report_tried_lab
}

@StringRes
private fun officialLabel(option: String): Int = when (option) {
    "Yes" -> R.string.report_official_yes
    "No" -> R.string.report_official_no
    else -> R.string.report_official_unsure
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(start: ReportStart, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val device = remember { DeviceInfo.current(context) }
    var kind by remember { mutableStateOf(start.kind) }
    var title by remember { mutableStateOf("") }
    val fields = remember {
        mutableStateMapOf<String, String>().apply {
            put(IssueFields.VERSION, device.twinnVersion)
            put(IssueFields.OFFICIAL, if (device.official) "Yes" else "No")
            put(IssueFields.ANDROID, device.android)
            put(IssueFields.PHONE, device.phone)
            putAll(start.prefill)
        }
    }
    val tried = remember {
        mutableStateMapOf<String, Boolean>().apply {
            // A start of "As a clone" (from the start check) begins with that box ticked.
            start.prefill[IssueFields.TRIED]?.split(',')?.map { it.trim() }
                ?.filter { it in IssueFields.TRIED_OPTIONS }?.forEach { put(it, true) }
        }
    }
    var pendingUrl by remember { mutableStateOf<String?>(null) }
    var failedUrl by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    fun field(id: String) = fields[id].orEmpty()

    fun send() {
        val k = kind ?: return
        failedUrl = null
        copied = false
        val values = LinkedHashMap(fields)
        if (k == IssueKind.APP_COMPAT) {
            val picked = IssueFields.TRIED_OPTIONS.filter { tried[it] == true }
            if (picked.isNotEmpty()) {
                val joined = picked.joinToString(", ")
                // GitHub may ignore checkbox pre-fill, so the choice also goes into the text.
                values[IssueFields.TRIED] = picked.joinToString(",")
                val what = values[IssueFields.WHAT_HAPPENED].orEmpty()
                values[IssueFields.WHAT_HAPPENED] = (if (what.isBlank()) "" else what.trimEnd() + "\n\n") + "Tried: $joined"
            }
        }
        if (k == IssueKind.SUGGESTION) {
            // The suggestion form has no device fields.
            listOf(IssueFields.VERSION, IssueFields.OFFICIAL, IssueFields.ANDROID, IssueFields.PHONE).forEach(values::remove)
        }
        val result = IssueLink.build(IssueDraft(k, title.trim(), values))
        if (result.trimmed && pendingUrl == null) {
            pendingUrl = result.url
        } else {
            pendingUrl = null; failedUrl = null; copied = false
            val opened = runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (opened) {
                onDismiss()
            } else {
                // Keep the sheet and everything typed; offer the link to copy instead.
                failedUrl = result.url
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.report_title), style = MaterialTheme.typography.titleLarge)

            val k = kind
            if (k == null) {
                KindChoice(R.string.report_bug, R.string.report_bug_desc) { kind = IssueKind.BUG }
                KindChoice(R.string.report_suggestion, R.string.report_suggestion_desc) { kind = IssueKind.SUGGESTION }
                KindChoice(R.string.report_app, R.string.report_app_desc) { kind = IssueKind.APP_COMPAT }
            } else {
                Text(
                    stringResource(
                        when (k) {
                            IssueKind.BUG -> R.string.report_bug
                            IssueKind.SUGGESTION -> R.string.report_suggestion
                            IssueKind.APP_COMPAT -> R.string.report_app
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; pendingUrl = null; failedUrl = null; copied = false },
                    label = { Text(stringResource(R.string.report_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                when (k) {
                    IssueKind.BUG -> {
                        TextField(IssueFields.WHAT_HAPPENED, R.string.report_field_what, fields, multiline = true) { pendingUrl = null; failedUrl = null; copied = false }
                        TextField(IssueFields.EXPECTED, R.string.report_field_expected, fields, multiline = true) { pendingUrl = null; failedUrl = null; copied = false }
                        TextField(IssueFields.STEPS, R.string.report_field_steps, fields, multiline = true) { pendingUrl = null; failedUrl = null; copied = false }
                    }
                    IssueKind.SUGGESTION ->
                        TextField(IssueFields.DESCRIPTION, R.string.report_field_idea, fields, multiline = true) { pendingUrl = null; failedUrl = null; copied = false }
                    IssueKind.APP_COMPAT -> {
                        TextField(IssueFields.APP_NAME, R.string.report_field_app_name, fields) { pendingUrl = null; failedUrl = null; copied = false }
                        TextField(IssueFields.PACKAGE, R.string.report_field_package, fields) { pendingUrl = null; failedUrl = null; copied = false }
                        TextField(IssueFields.APP_VERSION, R.string.report_field_app_version, fields) { pendingUrl = null; failedUrl = null; copied = false }
                        TextField(IssueFields.TAMPER, R.string.report_field_tamper, fields) { pendingUrl = null; failedUrl = null; copied = false }
                        ChoiceField(
                            label = stringResource(R.string.report_field_problem),
                            options = IssueFields.PROBLEM_OPTIONS,
                            selected = field(IssueFields.PROBLEM),
                            optionLabel = { stringResource(problemLabel(it)) },
                            onPick = { fields[IssueFields.PROBLEM] = it; pendingUrl = null; failedUrl = null; copied = false },
                        )
                        Text(stringResource(R.string.report_field_tried), style = MaterialTheme.typography.labelLarge)
                        IssueFields.TRIED_OPTIONS.forEach { option ->
                            Row(
                                Modifier.fillMaxWidth().toggleable(
                                    value = tried[option] == true,
                                    role = Role.Checkbox,
                                    onValueChange = { tried[option] = it; pendingUrl = null; failedUrl = null; copied = false },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = tried[option] == true, onCheckedChange = null)
                                Text(stringResource(triedLabel(option)), Modifier.padding(start = 12.dp))
                            }
                        }
                        TextField(IssueFields.WHAT_HAPPENED, R.string.report_field_what, fields, multiline = true) { pendingUrl = null; failedUrl = null; copied = false }
                    }
                }

                if (k != IssueKind.SUGGESTION) {
                    Text(
                        stringResource(R.string.report_device),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    TextField(IssueFields.VERSION, R.string.report_field_version, fields) { pendingUrl = null; failedUrl = null; copied = false }
                    ChoiceField(
                        label = stringResource(R.string.report_field_official),
                        options = IssueFields.OFFICIAL_OPTIONS,
                        selected = field(IssueFields.OFFICIAL),
                        optionLabel = { stringResource(officialLabel(it)) },
                        onPick = { fields[IssueFields.OFFICIAL] = it; pendingUrl = null; failedUrl = null; copied = false },
                    )
                    TextField(IssueFields.ANDROID, R.string.report_field_android, fields) { pendingUrl = null; failedUrl = null; copied = false }
                    TextField(IssueFields.PHONE, R.string.report_field_phone, fields) { pendingUrl = null; failedUrl = null; copied = false }
                }

                if (pendingUrl != null) {
                    Text(
                        stringResource(R.string.report_trimmed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                failedUrl?.let { url ->
                    Text(
                        stringResource(R.string.report_no_browser),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    OutlinedButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("TwinnDroid report", url))
                        copied = true
                    }) { Text(stringResource(if (copied) R.string.report_link_copied else R.string.report_copy_link)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = ::send, enabled = title.isNotBlank()) {
                        Text(stringResource(if (pendingUrl != null) R.string.report_continue else R.string.report_send))
                    }
                    if (start.kind == null) {
                        OutlinedButton(onClick = { kind = null; pendingUrl = null; failedUrl = null; copied = false }) { Text(stringResource(R.string.back)) }
                    }
                }
                Text(
                    stringResource(R.string.report_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun KindChoice(@StringRes title: Int, @StringRes desc: Int, onClick: () -> Unit) {
    TwinnCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TextField(
    id: String,
    @StringRes label: Int,
    fields: MutableMap<String, String>,
    multiline: Boolean = false,
    onEdit: () -> Unit,
) {
    OutlinedTextField(
        value = fields[id].orEmpty(),
        onValueChange = { fields[id] = it; onEdit() },
        label = { Text(stringResource(label)) },
        singleLine = !multiline,
        minLines = if (multiline) 3 else 1,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(
    label: String,
    options: List<String>,
    selected: String,
    optionLabel: @Composable (String) -> String,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = if (selected in options) optionLabel(selected) else "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { onPick(option); open = false })
            }
        }
    }
}
