package com.twinndroid.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.twinndroid.BuildConfig
import com.twinndroid.R
import com.twinndroid.data.Languages
import com.twinndroid.data.OfficialBuild
import com.twinndroid.data.BackupManager
import com.twinndroid.spaces.SpacePlan
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twinndroid.engine.SigningKeys
import com.twinndroid.install.ShizukuInstaller
import com.twinndroid.ui.hints.HintCatalog
import com.twinndroid.ui.hints.HintIds
import com.twinndroid.ui.hints.HintPrefs
import com.twinndroid.ui.hints.ScreenHints
import com.twinndroid.ui.hints.hintTarget
import com.twinndroid.ui.theme.ThemeRepository
import androidx.compose.runtime.collectAsState
import android.widget.Toast
import rikka.shizuku.Shizuku

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    ScreenHints(HintCatalog.settings, active = !vm.peek)
    var tick by remember { mutableIntStateOf(0) }
    var useShizuku by remember { mutableStateOf(vm.settings.useShizuku) }
    var autoUpdate by remember { mutableStateOf(vm.settings.autoUpdate) }
    var checkUpdates by remember { mutableStateOf(vm.settings.checkUpdates) }
    var installInApp by remember { mutableStateOf(vm.settings.installUpdatesInApp) }
    val spaces: SpacesViewModel = viewModel()
    // Spaces a restored backup listed, kept until the user recreates them or says no.
    var spacePlans by remember { mutableStateOf<List<SpacePlan>>(emptyList()) }
    val official = remember { OfficialBuild.isOfficial(context) }
    val themeRepo = remember { ThemeRepository.get(context) }
    val themeCfg by themeRepo.config.collectAsState()
    var fingerprint by remember { mutableStateOf(runCatching { SigningKeys.fingerprint(context) }.getOrDefault("?")) }

    DisposableEffect(Unit) {
        val permListener = Shizuku.OnRequestPermissionResultListener { _, _ -> tick++ }
        val binderListener = Shizuku.OnBinderReceivedListener { tick++ }
        val deadListener = Shizuku.OnBinderDeadListener { tick++ }
        Shizuku.addRequestPermissionResultListener(permListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        onDispose {
            Shizuku.removeRequestPermissionResultListener(permListener)
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(deadListener)
        }
    }

    val exportKey = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-pkcs12")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { SigningKeys.export(context, it) }
        }.onFailure { vm.message = context.getString(R.string.export_failed, it.message) }
    }
    val importKey = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)!!.use { SigningKeys.import(context, it) }
            fingerprint = SigningKeys.fingerprint(context)
        }.onFailure { vm.message = context.getString(R.string.key_invalid, it.message) }
    }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { BackupManager.export(context, it) }
        }.onSuccess { vm.message = context.getString(R.string.backup_saved) }.onFailure { vm.message = context.getString(R.string.backup_failed, it.message) }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)!!.use { BackupManager.restore(context, it) }
            fingerprint = SigningKeys.fingerprint(context)
            useShizuku = vm.settings.useShizuku
            autoUpdate = vm.settings.autoUpdate
            spacePlans = BackupManager.restoredSpaces(context)
        }.onSuccess { vm.message = context.getString(R.string.backup_restored) }.onFailure { vm.message = context.getString(R.string.restore_failed, it.message) }
    }

    if (spacePlans.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { spacePlans = emptyList(); BackupManager.clearRestoredSpaces(context) },
            title = { Text(pluralStringResource(R.plurals.spaces_restore_title, spacePlans.size, spacePlans.size)) },
            text = { Text(stringResource(R.string.spaces_restore_desc)) },
            confirmButton = {
                TextButton(enabled = !spaces.busy, onClick = {
                    spaces.recreate(spacePlans) { spacePlans = emptyList(); BackupManager.clearRestoredSpaces(context) }
                }) { Text(stringResource(R.string.spaces_recreate)) }
            },
            dismissButton = {
                TextButton(onClick = { spacePlans = emptyList(); BackupManager.clearRestoredSpaces(context) }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    spaces.message?.let { text ->
        AlertDialog(
            onDismissRequest = { spaces.message = null },
            confirmButton = { TextButton(onClick = { spaces.message = null }) { Text(stringResource(R.string.ok)) } },
            text = { Text(text) },
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = { vm.screen = Screen.Home }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val running = remember(tick) { ShizukuInstaller.isRunning() }
            val granted = remember(tick) { ShizukuInstaller.hasPermission() }

            SettingsCard(stringResource(R.string.language)) {
                Text(stringResource(R.string.language_desc), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.screen = Screen.Language }) {
                    Icon(Icons.Rounded.Translate, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(Languages.currentName() ?: stringResource(R.string.language_system))
                }
            }

            SettingsCard(stringResource(R.string.appearance), Modifier.hintTarget(HintIds.SETTINGS_APPEARANCE)) {
                Text(stringResource(R.string.appearance_desc), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.screen = Screen.Appearance }) { Text(stringResource(R.string.appearance_open)) }
                // The same setting as in Appearance, so the intro can be turned off without going in there.
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.opening_animation), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                OpeningAnimationPicker(themeCfg.openingAnimation, onChange = { v -> themeRepo.update { it.copy(openingAnimation = v) } })
            }

            SettingsCard(stringResource(R.string.shizuku_title)) {
                Text(
                    when {
                        granted -> stringResource(R.string.shizuku_ready)
                        running -> stringResource(R.string.shizuku_unauthorized)
                        else -> stringResource(R.string.shizuku_not_running)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                when {
                    running && !granted -> Button(onClick = ShizukuInstaller::requestPermission) { Text(stringResource(R.string.shizuku_authorize)) }
                    !running -> OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                    }) { Text(stringResource(R.string.shizuku_get)) }
                }
                ToggleRow(stringResource(R.string.shizuku_use), stringResource(R.string.shizuku_use_desc), useShizuku) {
                    useShizuku = it; vm.settings.useShizuku = it
                }
            }

            SettingsCard(stringResource(R.string.updates)) {
                Text(
                    stringResource(R.string.updates_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
                ToggleRow(stringResource(R.string.auto_update), stringResource(R.string.auto_update_desc), autoUpdate, enabled = granted || autoUpdate) {
                    autoUpdate = it; vm.settings.autoUpdate = it
                }
                ToggleRow(stringResource(R.string.check_app_updates), stringResource(R.string.check_app_updates_desc), checkUpdates) {
                    checkUpdates = it; vm.settings.checkUpdates = it
                }
                ToggleRow(stringResource(R.string.update_in_app), stringResource(R.string.update_in_app_desc), installInApp && official, enabled = official) {
                    installInApp = it; vm.settings.installUpdatesInApp = it
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { vm.checkForAppUpdate(manual = true) }) { Text(stringResource(R.string.check_now)) }
            }

            SettingsCard(stringResource(R.string.signing_key)) {
                Text(
                    stringResource(R.string.signing_key_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text("SHA-256", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(fingerprint, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp)
                Spacer(Modifier.height(12.dp))
                ButtonRow {
                    OutlinedButton(onClick = { exportKey.launch("twinndroid-key.p12") }) { Text(stringResource(R.string.export)) }
                    OutlinedButton(onClick = { importKey.launch(arrayOf("*/*")) }) { Text(stringResource(R.string.import_)) }
                }
            }

            SettingsCard(stringResource(R.string.backup_title)) {
                Text(
                    stringResource(R.string.backup_desc),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                ButtonRow {
                    Button(onClick = { exportBackup.launch("TwinnDroid-backup.zip") }) { Text(stringResource(R.string.back_up)) }
                    OutlinedButton(onClick = { importBackup.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text(stringResource(R.string.restore)) }
                }
            }

            var reporting by remember { mutableStateOf(false) }
            SettingsCard(stringResource(R.string.help_feedback), Modifier.hintTarget(HintIds.SETTINGS_HELP)) {
                Text(stringResource(R.string.help_feedback_desc), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                ButtonRow {
                    OutlinedButton(onClick = { reporting = true }) { Text(stringResource(R.string.report_title)) }
                    OutlinedButton(onClick = {
                        HintPrefs(context).apply { reset(); decided = true; enabled = true }
                        Toast.makeText(context, R.string.hints_back_on, Toast.LENGTH_SHORT).show()
                    }) { Text(stringResource(R.string.hints_show_again)) }
                }
            }
            if (reporting) ReportSheet(ReportStart(), onDismiss = { reporting = false })

            // TwinnDroid Lab is a separate app on purpose: apps in it share its identity, so it must never be TwinnDroid itself.
            SettingsCard(stringResource(R.string.lab_title)) {
                val lab = rememberLabAccess()
                Text(stringResource(R.string.lab_desc), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                ButtonRow {
                    OutlinedButton(onClick = { lab.onClick(null) }) {
                        Text(stringResource(if (lab.installed) R.string.lab_open else R.string.lab_get))
                    }
                }
            }

            SettingsCard(stringResource(R.string.about)) {
                Text("TwinnDroid ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.about_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                var whatsNewOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (official) Icons.Rounded.Verified else Icons.Rounded.WarningAmber, null,
                        Modifier.size(18.dp),
                        tint = if (official) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (official) R.string.official_build else R.string.unofficial_build),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (official) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    WhatsNewButton(whatsNewOpen, Modifier.hintTarget(HintIds.SETTINGS_WHATS_NEW)) { whatsNewOpen = !whatsNewOpen }
                }
                if (!official) {
                    Text(
                        stringResource(R.string.unofficial_build_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WhatsNewSection(whatsNewOpen)
                Spacer(Modifier.height(8.dp))
                ButtonRow {
                    OutlinedButton(onClick = { context.openUrl(CREATOR_GITHUB) }) {
                        Icon(painterResource(R.drawable.ic_github), null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("StarlightJulie")
                    }
                    OutlinedButton(onClick = { context.openUrl(CREATOR_KOFI) }) {
                        Icon(Icons.Rounded.LocalCafe, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ko-fi")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.license_notice),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { context.openUrl(LICENSE_URL) },
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TwinnCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
