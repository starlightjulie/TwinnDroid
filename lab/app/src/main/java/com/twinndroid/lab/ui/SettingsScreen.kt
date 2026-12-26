package com.twinndroid.lab.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.twinndroid.lab.LabIcons
import com.twinndroid.lab.LabLocales
import com.twinndroid.lab.engine.AppManager
import com.twinndroid.lab.ui.theme.LabBackdrop
import com.twinndroid.lab.ui.theme.LabPresets
import com.twinndroid.lab.ui.theme.ThemeMode
import top.niunaijun.blackboxa.R

private const val REPO_URL = "https://github.com/starlightjulie/TwinnDroid"
private const val RELEASES_URL = "https://github.com/starlightjulie/TwinnDroid/releases"

/**
 * Lab's settings: look, Google services for the current space, background helper, language, about.
 * [presetId], [mode] and [dynamic] are held by the activity so changes recolour the app at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    spaceId: Int?,
    spaceName: String,
    presetId: String,
    mode: ThemeMode,
    dynamic: Boolean,
    onPreset: (String) -> Unit,
    onMode: (ThemeMode) -> Unit,
    onDynamic: (Boolean) -> Unit,
    backdrop: LabBackdrop,
    onBackdrop: (LabBackdrop) -> Unit,
    icon: String,
    onIcon: (String) -> Unit,
    checkUpdates: Boolean,
    onCheckUpdates: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(spaceId) { vm.load(spaceId) }
    Scaffold(
        containerColor = pageColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageColor()),
                title = { Text(stringResource(R.string.lab_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.lab_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LookCard(presetId, mode, dynamic, onPreset, onMode, onDynamic)
            BackdropCard(backdrop, onBackdrop)
            IconCard(icon, onIcon)
            GoogleCard(vm, spaceId, spaceName)
            DaemonCard()
            LanguageCard()
            UpdatesCard(checkUpdates, onCheckUpdates)
            AboutCard()
        }
    }
    vm.message?.let {
        AlertDialog(
            onDismissRequest = vm::dismissMessage,
            text = { Text(it) },
            confirmButton = { TextButton(onClick = vm::dismissMessage) { Text(stringResource(R.string.lab_ok)) } },
        )
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookCard(
    presetId: String,
    mode: ThemeMode,
    dynamic: Boolean,
    onPreset: (String) -> Unit,
    onMode: (ThemeMode) -> Unit,
    onDynamic: (Boolean) -> Unit,
) {
    val canDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dark = when (mode) {
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val presetsOn = !(canDynamic && dynamic)
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(stringResource(R.string.lab_set_look))
            if (canDynamic) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lab_set_wallpaper))
                        Text(
                            stringResource(R.string.lab_set_wallpaper_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = dynamic, onCheckedChange = onDynamic)
                }
            }
            FlowRow(
                Modifier.fillMaxWidth().alpha(if (presetsOn) 1f else 0.4f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LabPresets.all.forEach { preset ->
                    val palette = if (dark) preset.dark else preset.light
                    FilterChip(
                        selected = preset.id == presetId,
                        enabled = presetsOn,
                        onClick = { onPreset(preset.id) },
                        label = { OneLine(preset.name) },
                        leadingIcon = {
                            Row {
                                listOf(palette.primary, palette.secondary, palette.tertiary).forEach { c ->
                                    Box(
                                        Modifier.size(14.dp).background(Color(c), CircleShape),
                                    )
                                    Spacer(Modifier.width(2.dp))
                                }
                            }
                        },
                    )
                }
            }
            ButtonRow {
                listOf(
                    ThemeMode.SYSTEM to R.string.lab_set_mode_system,
                    ThemeMode.LIGHT to R.string.lab_set_mode_light,
                    ThemeMode.DARK to R.string.lab_set_mode_dark,
                ).forEach { (m, label) ->
                    FilterChip(selected = mode == m, onClick = { onMode(m) }, label = { OneLine(stringResource(label)) })
                }
            }
        }
    }
}

@Composable
private fun BackdropCard(backdrop: LabBackdrop, onBackdrop: (LabBackdrop) -> Unit) {
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardTitle(stringResource(R.string.lab_set_backdrop))
            ButtonRow {
                listOf(
                    LabBackdrop.NONE to R.string.lab_backdrop_none,
                    LabBackdrop.CANDY to R.string.lab_backdrop_candy,
                    LabBackdrop.LIGHTS to R.string.lab_backdrop_lights,
                ).forEach { (b, label) ->
                    FilterChip(selected = backdrop == b, onClick = { onBackdrop(b) }, label = { OneLine(stringResource(label)) })
                }
            }
        }
    }
}

@Composable
private fun IconCard(icon: String, onIcon: (String) -> Unit) {
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardTitle(stringResource(R.string.lab_set_icon))
            Text(
                stringResource(R.string.lab_set_icon_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LabIcons.all.forEach { i ->
                    val ring = if (i.alias == icon) MaterialTheme.colorScheme.primary else Color.Transparent
                    Box(
                        Modifier.size(64.dp).border(3.dp, ring, CircleShape).padding(6.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(i.bgStart, i.bgEnd)))
                            .selectable(selected = i.alias == icon, role = Role.RadioButton) { onIcon(i.alias) },
                    ) {
                        // Launchers show the middle two thirds of an adaptive icon.
                        Image(painterResource(i.foreground), i.name, Modifier.fillMaxSize().scale(1.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleCard(vm: SettingsViewModel, spaceId: Int?, spaceName: String) {
    // Hidden when the engine can't do it (or hasn't answered yet).
    if (!vm.gmsSupported) return
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(stringResource(R.string.lab_set_gms))
            Text(stringResource(R.string.lab_set_gms_body, spaceName), style = MaterialTheme.typography.bodyMedium)
            if (spaceId == null) {
                Text(stringResource(R.string.lab_set_gms_no_space))
            } else if (vm.working) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.lab_set_gms_working), style = MaterialTheme.typography.bodySmall)
            } else {
                val installed = vm.gmsInstalled
                if (installed != null) {
                    Text(
                        stringResource(if (installed) R.string.lab_set_gms_installed else R.string.lab_set_gms_missing, spaceName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ButtonRow {
                        if (installed) {
                            OutlinedButton(onClick = { vm.uninstall(spaceId) }, contentPadding = TightButtonPadding) {
                                OneLine(stringResource(R.string.lab_set_gms_remove))
                            }
                        } else {
                            Button(onClick = { vm.install(spaceId) }, contentPadding = TightButtonPadding) {
                                OneLine(stringResource(R.string.lab_set_gms_install))
                            }
                        }
                    }
                } else {
                    CircularProgressIndicator(Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun DaemonCard() {
    // The old loader stores this in its own preferences; read it once, then follow the switch.
    var enabled by remember { mutableStateOf(readDaemon()) }
    TwinnCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardTitle(stringResource(R.string.lab_set_daemon))
                Text(
                    stringResource(R.string.lab_set_daemon_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                try {
                    AppManager.mBlackBoxLoader.invalidDaemonEnable(it)
                } catch (e: Exception) {
                    enabled = readDaemon()
                }
            })
        }
    }
}

private fun readDaemon(): Boolean = try {
    AppManager.mBlackBoxLoader.daemonEnable()
} catch (e: Exception) {
    false
}

@Composable
private fun LanguageCard() {
    // Read fresh each time the screen is composed; the activity recreates after a change anyway.
    val current = LabLocales.match(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)) { CardTitle(stringResource(R.string.lab_set_language)) }
            LanguageRow(stringResource(R.string.lab_set_language_system), current.isEmpty()) { applyLanguage("") }
            LabLocales.all.forEach { lang ->
                LanguageRow(lang.nativeName, current == lang.tag) { applyLanguage(lang.tag) }
            }
        }
    }
}

@Composable
private fun LanguageRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 8.dp))
    }
}

private fun applyLanguage(tag: String) {
    AppCompatDelegate.setApplicationLocales(
        if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag),
    )
}

@Composable
private fun UpdatesCard(enabled: Boolean, onChange: (Boolean) -> Unit) {
    TwinnCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardTitle(stringResource(R.string.lab_set_updates))
                Text(
                    stringResource(R.string.lab_set_updates_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = enabled, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    var showNotice by remember { mutableStateOf(false) }
    TwinnCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardTitle(stringResource(R.string.lab_set_about))
            Text(stringResource(R.string.app_name) + " · " + stringResource(R.string.lab_set_version, version))
            Text(
                stringResource(R.string.lab_set_based_on),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ButtonRow {
                OutlinedButton(onClick = { showNotice = true }, contentPadding = TightButtonPadding) {
                    OneLine(stringResource(R.string.lab_set_notice))
                }
                OutlinedButton(onClick = { openLink(context, REPO_URL) }, contentPadding = TightButtonPadding) {
                    OneLine(stringResource(R.string.lab_set_repo))
                }
                OutlinedButton(onClick = { openLink(context, RELEASES_URL) }, contentPadding = TightButtonPadding) {
                    OneLine(stringResource(R.string.lab_set_releases))
                }
            }
        }
    }
    if (showNotice) {
        val text = remember { readNotice(context) ?: context.getString(R.string.lab_set_notice_missing) }
        AlertDialog(
            onDismissRequest = { showNotice = false },
            title = { Text(stringResource(R.string.lab_set_notice)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showNotice = false }) { Text(stringResource(R.string.lab_set_close)) } },
        )
    }
}

/** The NOTICE text followed by the Apache-2.0 LICENSE text. Null if NOTICE can't be read. */
private fun readNotice(context: Context): String? {
    fun asset(name: String): String? = try {
        context.assets.open(name).bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        null
    }
    val notice = asset("NOTICE") ?: return null
    val license = asset("LICENSE") ?: return notice
    return notice.trimEnd() + "\n\n" + "-".repeat(24) + "\n\n" + license
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // No browser installed: nothing sensible to do.
    }
}
