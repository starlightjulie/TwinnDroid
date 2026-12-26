package com.twinndroid.lab.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.niunaijun.blackboxa.R

private class Candidate(val app: PickApp, val icon: Drawable?)

/** The phone's launchable apps. Off the main thread: it reads every label and icon. */
private fun loadCandidates(context: android.content.Context): List<Candidate> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val seen = HashSet<String>()
    return pm.queryIntentActivities(intent, 0).mapNotNull { ri ->
        val info = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
        val pkg = info.packageName
        if (!seen.add(pkg)) return@mapNotNull null
        val label = try { info.loadLabel(pm).toString() } catch (e: Exception) { pkg }
        val icon = try { info.loadIcon(pm) } catch (e: Exception) { null }
        val system = info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        Candidate(PickApp(pkg, label, system), icon)
    }
}

/**
 * Pick a phone app to clone into the current space. With [preselect] that app is pinned first
 * and highlighted, but nothing is added until the user taps Add.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAppSheet(preselect: String?, onAdd: (String) -> Unit, onFile: (Uri) -> Unit, onDismiss: () -> Unit) {
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onFile(uri) }
    val context = LocalContext.current
    var all by remember { mutableStateOf<List<Candidate>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showSystem by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf(preselect) }

    LaunchedEffect(Unit) {
        all = try {
            withContext(Dispatchers.IO) { loadCandidates(context) }
        } catch (e: Exception) {
            loadFailed = true
            emptyList()
        }
        // A package that isn't on the phone (or is Lab itself) can't stay selected.
        val ok = AppFilter.filter(all.orEmpty().map { it.app }, "", true, null).any { it.packageName == chosen }
        if (!ok) chosen = null
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.lab_pick_title), style = MaterialTheme.typography.titleLarge)
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { pickFile.launch(arrayOf("*/*")) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.lab_pick_file), style = MaterialTheme.typography.titleMedium)
                    Text(
                        ".apk, .apks, .xapk, .apkm",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.lab_pick_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.lab_pick_system), Modifier.weight(1f))
                Switch(checked = showSystem, onCheckedChange = { showSystem = it })
            }
            val loaded = all
            if (loaded == null) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val byPkg = remember(loaded) { loaded.associateBy { it.app.packageName } }
                val shown = remember(loaded, query, showSystem, preselect) {
                    AppFilter.filter(loaded.map { it.app }, query, showSystem, preselect)
                }
                if (shown.isEmpty()) {
                    Text(
                        stringResource(if (loadFailed) R.string.lab_pick_error else R.string.lab_pick_none),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(shown, key = { it.packageName }) { p ->
                        val picked = p.packageName == chosen
                                                Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .clickable { chosen = p.packageName }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val bmp = remember(p.packageName) {
                                try { byPkg[p.packageName]?.icon?.toBitmap(96, 96)?.asImageBitmap() } catch (e: Exception) { null }
                            }
                            if (bmp != null) Image(bmp, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    p.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { chosen?.let(onAdd) },
                enabled = chosen != null && all != null,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) { Text(stringResource(R.string.lab_pick_add)) }
        }
    }
}
