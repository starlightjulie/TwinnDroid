package com.twinndroid.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddHome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twinndroid.R
import com.twinndroid.spaces.Space

/**
 * Sandbox, then each space, then New space. Picking one swaps what the rest of the tab shows.
 * They wrap onto a new line rather than scrolling sideways, which would fight the swipe between tabs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpaceChips(vm: SpacesViewModel, onNew: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = vm.selected == null, onClick = { vm.select(null) }, label = { Text(stringResource(R.string.sandbox_title)) })
        vm.spaces.forEach { space ->
            FilterChip(
                selected = vm.selected == space.userId,
                onClick = { vm.select(space.userId) },
                label = {
                    Text(if (vm.isPaused(space)) space.name + " · " + stringResource(R.string.spaces_paused) else space.name, maxLines = 1)
                },
            )
        }
        FilterChip(
            selected = false,
            onClick = onNew,
            label = { Text(stringResource(R.string.spaces_new)) },
            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
        )
    }
}

/** The page for one space, as items in the Sandbox tab's list. */
fun LazyListScope.spaceItems(vm: SpacesViewModel, onAdd: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    val space = vm.current ?: return
    item(key = "space-${space.userId}") {
        TwinnCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(space.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more)) }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            // Only when the phone said whether it's running. Unknown isn't paused.
                            if (vm.running != null) {
                                if (vm.isPaused(space)) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.spaces_resume)) },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                        onClick = { menu = false; vm.resume() },
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.spaces_pause)) },
                                        leadingIcon = { Icon(Icons.Rounded.Pause, null) },
                                        onClick = { menu = false; vm.pause() },
                                    )
                                }
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.spaces_trim)) },
                                leadingIcon = { Icon(Icons.Rounded.CleaningServices, null) },
                                onClick = { menu = false; vm.trim() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.spaces_rename)) },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                onClick = { menu = false; onRename() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.spaces_delete)) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { menu = false; onDelete() },
                            )
                        }
                    }
                }
                if (vm.isPaused(space)) {
                    Text(stringResource(R.string.spaces_paused), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(stringResource(R.string.spaces_about), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = onAdd, contentPadding = TightButtonPadding) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); OneLine(stringResource(R.string.sandbox_add_app))
                }
            }
        }
    }
    val apps = vm.apps
    when {
        apps == null -> item(key = "space-loading") {
            Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        apps.isEmpty() -> item(key = "space-empty") {
            Text(
                stringResource(R.string.spaces_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
        else -> items(apps, key = { "space-app-" + it.app.packageName }) { SpaceAppCard(vm, it) }
    }
}

@Composable
private fun SpaceAppCard(vm: SpacesViewModel, entry: SpaceEntry) {
    var menu by remember { mutableStateOf(false) }
    TwinnCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                entry.icon?.let { Image(it, null, Modifier.size(44.dp)) } ?: Spacer(Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        entry.app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sandbox_shortcut)) },
                            leadingIcon = { Icon(Icons.Rounded.AddHome, null) },
                            onClick = { menu = false; vm.addShortcut(entry) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.spaces_remove_app)) },
                            leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, null) },
                            onClick = { menu = false; vm.remove(entry) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ButtonRow {
                FilledTonalButton(onClick = { vm.open(entry) }, modifier = Modifier.weight(1f), contentPadding = TightButtonPadding) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); OneLine(stringResource(R.string.open))
                }
            }
        }
    }
}

/** Name entry for a new space or a rename. */
@Composable
fun SpaceNameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim().ifEmpty { initial }) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun SpaceDeleteDialog(name: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spaces_delete_title, name)) },
        text = { Text(stringResource(R.string.spaces_delete_desc)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Pick a space, or make a new one. Used for installing an original into a space, and by the "Why won't it start?" screen. */
@Composable
fun SpacePickerDialog(spaces: List<Space>, canCreate: Boolean, onPick: (Space) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.spaces_pick)) },
        text = {
            Column {
                spaces.forEach { space ->
                    Text(
                        space.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(space) }.padding(vertical = 12.dp),
                    )
                }
                if (canCreate) {
                    Row(Modifier.fillMaxWidth().clickable { onNew() }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.spaces_new), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
