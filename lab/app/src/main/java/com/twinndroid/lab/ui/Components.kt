// Copied from TwinnDroid's Components.kt so Lab builds on its own.
package com.twinndroid.lab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import com.twinndroid.lab.ui.theme.LocalBackdropOn
import androidx.compose.ui.unit.dp

/** Card with a thin outline. Solid, unless a moving background is on: then a little of it shows through. */
@Composable
fun TwinnCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (LocalBackdropOn.current) container.copy(alpha = 0.86f) else container, contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        content = content,
    )
}

/** Page colour for a Scaffold or its top bar: see-through when a moving background is on. */
@Composable
fun pageColor(): Color = if (LocalBackdropOn.current) Color.Transparent else MaterialTheme.colorScheme.background

/** Horizontal padding for buttons that share a row, so more of them fit before it wraps. */
val TightButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/** A row of buttons that moves to a new line when it runs out of space, and never squeezes a label. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    content: @Composable FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Button label that stays on one line, ellipsised only if it's wider than a whole row. */
@Composable
fun OneLine(text: String) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
