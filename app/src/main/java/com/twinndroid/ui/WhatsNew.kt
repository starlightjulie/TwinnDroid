package com.twinndroid.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.twinndroid.BuildConfig
import com.twinndroid.R

const val FULL_CHANGELOG_URL = "https://github.com/starlightjulie/TwinnDroid/blob/main/CHANGELOG.md"

enum class WhatsNewKind { NEW, CHANGED, FIXED, REMOVED }

data class WhatsNewGroup(val kind: WhatsNewKind, val items: List<String>)

object WhatsNew {
    /** Trims the items, drops blank ones and empty groups, and keeps the order New, Changed, Fixed, Removed. */
    fun groups(
        added: List<String>,
        changed: List<String>,
        fixed: List<String>,
        removed: List<String>,
    ): List<WhatsNewGroup> = listOf(
        WhatsNewKind.NEW to added,
        WhatsNewKind.CHANGED to changed,
        WhatsNewKind.FIXED to fixed,
        WhatsNewKind.REMOVED to removed,
    ).map { (kind, items) -> WhatsNewGroup(kind, items.map { it.trim() }.filter { it.isNotEmpty() }) }
        .filter { it.items.isNotEmpty() }
}

/** The See / Hide what's new button that sits on the build row. */
@Composable
fun WhatsNewButton(expanded: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    TextButton(onClick = onToggle, contentPadding = TightButtonPadding, modifier = modifier) {
        Text(stringResource(if (expanded) R.string.whats_new_hide else R.string.whats_new_see))
    }
}

/** Shows the item's lead-in (up to the first ": " or "? ") in bold, so each item starts with the feature's name. */
internal fun boldLead(item: String): AnnotatedString {
    val cut = listOf(item.indexOf(": "), item.indexOf("? ")).filter { it > 0 }.minOrNull() ?: -1
    if (cut <= 0 || cut > 60) return AnnotatedString(item)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(item.substring(0, cut + 1)) }
        append(item.substring(cut + 1))
    }
}

@Composable
private fun WhatsNewItem(item: String) {
    Row {
        Text("•", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 8.dp))
        Text(boldLead(item), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The list of what changed in this version, shown under the build row while [expanded]. */
@Composable
fun WhatsNewSection(expanded: Boolean) {
    val context = LocalContext.current
    val groups = WhatsNew.groups(
        stringArrayResource(R.array.whats_new_added).toList(),
        stringArrayResource(R.array.whats_new_changed).toList(),
        stringArrayResource(R.array.whats_new_fixed).toList(),
        stringArrayResource(R.array.whats_new_removed).toList(),
    )
    // A patch release lists its own few items first, then the bigger release it builds on.
    val latest = stringArrayResource(R.array.whats_new_latest).map { it.trim() }.filter { it.isNotEmpty() }
    Column {
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.whats_new_title, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (latest.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (item in latest) WhatsNewItem(item)
                    }
                    Text(
                        stringResource(R.string.whats_new_title, stringResource(R.string.whats_new_base_version)),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                for (group in groups) {
                    val (label, color) = when (group.kind) {
                        WhatsNewKind.NEW -> R.string.whats_new_new to MaterialTheme.colorScheme.primary
                        WhatsNewKind.CHANGED -> R.string.whats_new_changed_h to MaterialTheme.colorScheme.tertiary
                        WhatsNewKind.FIXED -> R.string.whats_new_fixed_h to MaterialTheme.colorScheme.secondary
                        WhatsNewKind.REMOVED -> R.string.whats_new_removed_h to MaterialTheme.colorScheme.error
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = color)
                        for (item in group.items) WhatsNewItem(item)
                    }
                }
                TextButton(onClick = { context.openUrl(FULL_CHANGELOG_URL) }, contentPadding = TightButtonPadding) {
                    Text(stringResource(R.string.whats_new_full))
                }
            }
        }
    }
}
