package com.twinndroid.lab.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddHome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.twinndroid.lab.engine.LabApp
import com.twinndroid.lab.engine.LabSpaces
import top.niunaijun.blackboxa.R

/** Lab's home: space chips, the warning, and the apps in the chosen space. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: LabViewModel, onSettings: () -> Unit) {
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var newSpace by rememberSaveable { mutableStateOf(false) }
    var rename by rememberSaveable { mutableStateOf(false) }
    var deleteSpace by rememberSaveable { mutableStateOf(false) }
    var clearApp by remember { mutableStateOf<LabApp?>(null) }
    var removeApp by remember { mutableStateOf<LabApp?>(null) }
    val current = vm.spaces.firstOrNull { it.id == vm.selected }

    // Coming back to Lab after a failed read is the "try again in a moment" the error message promises.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) vm.retryIfFailed() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = pageColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageColor()),
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, stringResource(R.string.lab_settings)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "chips") { SpaceChips(vm, onNew = { newSpace = true }) }
                item(key = "warning") { WarningCard(vm.warningExpanded, vm::toggleWarning) }
                if (current != null) item(key = "space-header") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(current.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.lab_more)) }
                            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.lab_rename_space)) },
                                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                    onClick = { menu = false; rename = true },
                                )
                                if (LabSpaces.canDelete(current.id)) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.lab_delete_space)) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                        onClick = { menu = false; deleteSpace = true },
                                    )
                                }
                            }
                        }
                    }
                }
                val apps = vm.apps
                when {
                    apps == null -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    apps.isEmpty() -> item(key = "empty") {
                        Text(
                            stringResource(R.string.lab_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        )
                    }
                    else -> items(apps, key = { "app-" + it.packageName }) { a ->
                        AppCard(a, vm, onClear = { clearApp = a }, onRemove = { removeApp = a })
                    }
                }
            }
            Button(
                onClick = { showAdd = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(56.dp),
            ) {
                Icon(Icons.Rounded.Add, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.lab_add_app))
            }
        }
    }

    // Task 6 sets pendingAdd; the sheet opens either way.
    if (showAdd || vm.pendingAdd != null) {
        AddAppSheet(
            preselect = vm.pendingAdd,
            onAdd = { pkg -> showAdd = false; vm.clearPendingAdd(); vm.add(pkg) },
            onFile = { uri -> showAdd = false; vm.clearPendingAdd(); vm.addFile(uri) },
            onDismiss = { showAdd = false; vm.clearPendingAdd() },
        )
    }
    if (newSpace) NameDialog(stringResource(R.string.lab_new_space_title), "", stringResource(R.string.lab_create), { newSpace = false }) {
        newSpace = false; vm.newSpace(it)
    }
    if (rename && current != null) NameDialog(stringResource(R.string.lab_rename_space_title), current.name, stringResource(R.string.lab_save), { rename = false }) {
        rename = false; vm.rename(it)
    }
    if (deleteSpace && current != null) ConfirmDialog(
        stringResource(R.string.lab_delete_space_title, current.name),
        stringResource(R.string.lab_delete_space_body),
        stringResource(R.string.lab_delete_space),
        onDismiss = { deleteSpace = false },
    ) { deleteSpace = false; vm.deleteSpace() }
    clearApp?.let { a ->
        ConfirmDialog(stringResource(R.string.lab_clear_title, a.label), stringResource(R.string.lab_clear_body), stringResource(R.string.lab_clear_data), { clearApp = null }) {
            clearApp = null; vm.clear(a)
        }
    }
    removeApp?.let { a ->
        ConfirmDialog(stringResource(R.string.lab_remove_title, a.label), stringResource(R.string.lab_remove_body), stringResource(R.string.lab_remove), { removeApp = null }) {
            removeApp = null; vm.remove(a)
        }
    }
    vm.message?.let { text ->
        AlertDialog(
            onDismissRequest = vm::dismissMessage,
            text = { Text(text) },
            confirmButton = { TextButton(onClick = vm::dismissMessage) { Text(stringResource(R.string.lab_ok)) } },
        )
    }
}

/** One chip per space, then New space. They wrap rather than scroll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaceChips(vm: LabViewModel, onNew: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        vm.spaces.forEach { space ->
            FilterChip(
                selected = vm.selected == space.id,
                onClick = { vm.select(space.id) },
                label = { Text(space.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
        FilterChip(
            selected = false,
            onClick = onNew,
            label = { Text(stringResource(R.string.lab_new_space)) },
            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
        )
    }
}

/** Collapsible to one line, never removable. */
@Composable
private fun WarningCard(expanded: Boolean, onToggle: () -> Unit) {
    val toggleLabel = stringResource(if (expanded) R.string.lab_warning_collapse else R.string.lab_warning_expand)
    TwinnCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClickLabel = toggleLabel, onClick = onToggle)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (expanded) stringResource(R.string.lab_warning_card_title) else stringResource(R.string.lab_warning_short),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = if (expanded) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    toggleLabel,
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.lab_warning_card_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AppCard(a: LabApp, vm: LabViewModel, onClear: () -> Unit, onRemove: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val icon = remember(a.packageName) {
        try { a.icon?.toBitmap(128, 128)?.asImageBitmap() } catch (e: Exception) { null }
    }
    TwinnCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Image(icon, null, Modifier.size(44.dp)) else Spacer(Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(a.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.lab_more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lab_add_shortcut)) },
                            leadingIcon = { Icon(Icons.Rounded.AddHome, null) },
                            onClick = { menu = false; vm.onAddShortcut(a) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lab_clear_data)) },
                            leadingIcon = { Icon(Icons.Rounded.CleaningServices, null) },
                            onClick = { menu = false; onClear() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lab_stop)) },
                            leadingIcon = { Icon(Icons.Rounded.Pause, null) },
                            onClick = { menu = false; vm.stop(a) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lab_remove)) },
                            leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, null) },
                            onClick = { menu = false; onRemove() },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ButtonRow {
                FilledTonalButton(onClick = { vm.open(a) }, modifier = Modifier.weight(1f), contentPadding = TightButtonPadding) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); OneLine(stringResource(R.string.lab_open))
                }
            }
        }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(AppFilter.MAX_SPACE_NAME) },
                label = { Text(stringResource(R.string.lab_space_name)) },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(AppFilter.cleanName(name)) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.lab_cancel)) } },
    )
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.lab_cancel)) } },
    )
}
