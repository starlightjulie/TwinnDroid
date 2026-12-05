package com.twinndroid.ui.hints

import android.content.SharedPreferences
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.twinndroid.R
import com.twinndroid.ui.ButtonRow
import com.twinndroid.ui.OneLine
import com.twinndroid.ui.TightButtonPadding
import com.twinndroid.ui.theme.LocalTwinnExtras
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** How long a hint's target must stay put before the first hint shows, so screen transitions settle. */
private const val SETTLE_MS = 400L

/** How much of a target must show, in dp (also the pixel default in tests, where one dp is one px). */
internal const val MIN_VISIBLE_DP = 48f

/** Scrim taps are ignored for this long after a hint appears. */
private const val TAP_GUARD_MS = 150L

/**
 * Keeps track of the screens' hint lists and where their targets are, and decides which hint shows.
 * Made by [HintHost]; screens reach it through [LocalHints], [ScreenHints] and [hintTarget].
 */
@Stable
class HintController internal constructor(
    private val prefs: HintStore,
    /** The view the host draws in. Targets composed in another window (a dialog, sheet or popup) are ignored. */
    internal val hostView: View? = null,
) {
    private class Queue(val key: Any, val hints: List<Hint>)
    private class Target(val id: String, val bounds: Rect, val full: Rect)

    /** Mirrors [HintPrefs.enabled], so Skip hints and Show hints again take effect right away. */
    internal var on by mutableStateOf(prefs.enabled)
        private set
    internal var seen by mutableStateOf(prefs.seen)
        private set

    private val queues = mutableStateListOf<Queue>()
    private val targets = mutableStateMapOf<Any, Target>()

    internal fun reload() {
        on = prefs.enabled
        seen = prefs.seen
    }

    internal fun setQueue(key: Any, hints: List<Hint>) {
        val i = queues.indexOfFirst { it.key === key }
        when {
            i < 0 -> queues.add(Queue(key, hints))
            queues[i].hints != hints -> queues[i] = Queue(key, hints)
        }
    }

    internal fun removeQueue(key: Any) {
        queues.removeAll { it.key === key }
    }

    /** [bounds] is what is visible after ancestors clip it; [full] is the whole element, clipped or not. */
    internal fun setTarget(token: Any, id: String, bounds: Rect, full: Rect = bounds) {
        val old = targets[token]
        if (old == null || old.id != id || old.bounds != bounds || old.full != full) targets[token] = Target(id, bounds, full)
    }

    internal fun removeTarget(token: Any) {
        targets.remove(token)
    }

    /**
     * Where [id]'s target is inside [area] (the host's bounds in root coordinates), in the host's own
     * coordinates. Null when it has no size, is off-screen, or only a sliver of it shows: at least
     * 60% of its height and width (or [minVisiblePx], whichever is less) must be visible. If several
     * targets share an id, the topmost one wins.
     */
    internal fun boundsOf(id: String, area: Rect, minVisiblePx: Float = MIN_VISIBLE_DP): Rect? =
        targets.values.asSequence()
            .filter { it.id == id }
            .mapNotNull { t ->
                val v = t.bounds.intersect(area)
                val needW = minOf(0.6f * max(t.full.width, t.bounds.width), minVisiblePx)
                val needH = minOf(0.6f * max(t.full.height, t.bounds.height), minVisiblePx)
                v.takeIf { it.width > 0f && it.height > 0f && it.width >= needW && it.height >= needH }
            }
            .minWithOrNull(compareBy<Rect>({ it.top }, { it.left }))
            ?.translate(-area.left, -area.top)

    /** The hint to show now: the first screen (in the order they registered) with a hint ready. */
    internal fun candidate(area: Rect, minVisiblePx: Float = MIN_VISIBLE_DP): Hint? {
        if (!on) return null
        val laidOut = targets.values.mapNotNullTo(HashSet()) { t -> t.id.takeIf { boundsOf(it, area, minVisiblePx) != null } }
        return queues.firstNotNullOfOrNull { HintSequence.next(it.hints, seen, laidOut) }
    }

    /** The hint was read: it won't show again. */
    internal fun done(id: String) {
        seen = seen + id
        prefs.markSeen(id)
    }

    internal fun skipAll() {
        on = false
        prefs.skipAll()
    }
}

/** What [HintController] needs from [HintPrefs]; an interface so tests can use a plain fake. */
internal interface HintStore {
    val enabled: Boolean
    val seen: Set<String>
    fun markSeen(id: String)
    fun skipAll()
}

private class PrefsStore(val prefs: HintPrefs) : HintStore {
    override val enabled get() = prefs.enabled
    override val seen get() = prefs.seen
    override fun markSeen(id: String) = prefs.markSeen(id)
    override fun skipAll() = prefs.skipAll()
}

/** The app's [HintController], or null when hints are off. */
val LocalHints: ProvidableCompositionLocal<HintController?> = compositionLocalOf { null }

/**
 * Wraps the app and draws first-time hints over it. When [enabled] is false it only draws [content]
 * and runs no hint logic. When it is true it also follows [HintPrefs.enabled] live, so Skip hints
 * hides them at once and Show hints again (reset, then enabled = true) brings them back without a
 * restart. Callers only need to gate on things like the opening animation.
 */
@Composable
fun HintHost(enabled: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val controller: HintController? = if (enabled) {
        val prefs = remember { HintPrefs(context) }
        val c = remember(view) { HintController(PrefsStore(prefs), view) }
        DisposableEffect(c) {
            c.reload()
            // Held here: SharedPreferences only keeps a weak reference to its listeners.
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> c.reload() }
            prefs.prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        c.takeIf { it.on }
    } else {
        null
    }

    // The host's bounds in root coordinates; targets are clipped to it.
    var area by remember { mutableStateOf<Rect?>(null) }
    val shown = if (controller != null) shownHint(controller, area) else null

    // Content keeps the same place in the tree whatever happens to hints, so its state survives.
    Box(if (controller != null) Modifier.onGloballyPositioned { val r = it.boundsInRoot(); if (r != area) area = r } else Modifier) {
        // While a hint shows, TalkBack can't reach (and activate) the controls underneath either.
        Box(if (shown != null) Modifier.clearAndSetSemantics { } else Modifier) {
            CompositionLocalProvider(LocalHints provides controller, content)
        }
        if (controller != null && shown != null) {
            HintOverlay(controller, shown.first, shown.second, Modifier.matchParentSize())
        }
    }
}

/**
 * The hint to show and its target's bounds in the host's coordinates, or null. Each hint waits until
 * its target has stayed still for [SETTLE_MS], so screen transitions finish and a hint never pops up
 * over a list that is still scrolling. Once shown, it follows its target. If the target goes away,
 * so does the hint.
 */
@Composable
private fun shownHint(controller: HintController, area: Rect?): Pair<Hint, Rect>? {
    val currentArea by rememberUpdatedState(area)
    val minPx = with(LocalDensity.current) { MIN_VISIBLE_DP.dp.toPx() }
    val currentMinPx by rememberUpdatedState(minPx)
    val candidate by remember(controller) {
        derivedStateOf { currentArea?.let { controller.candidate(it, currentMinPx) } }
    }
    val target = candidate?.let { c -> area?.let { controller.boundsOf(c.id, it, minPx) } }
    // The id whose target has held still long enough. Any move restarts the wait until then.
    var settledId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(candidate?.id, target) {
        val id = candidate?.id ?: return@LaunchedEffect
        if (settledId == id) return@LaunchedEffect
        delay(SETTLE_MS)
        settledId = id
    }
    val hint = candidate?.takeIf { it.id == settledId } ?: return null
    return hint to (target ?: return null)
}

/**
 * Lets a screen declare its hints. Call it once per screen with the hints in order; the host shows
 * the first unseen one whose target is on screen. Pass [active] = false while the screen isn't the
 * one in front (for example a pager page that's off to the side). Leaving composition drops the list.
 */
@Composable
fun ScreenHints(hints: List<Hint>, active: Boolean = true) {
    val controller = LocalHints.current ?: return
    val key = remember { Any() }
    val list = if (active) hints else emptyList()
    SideEffect { controller.setQueue(key, list) }
    DisposableEffect(controller, key) { onDispose { controller.removeQueue(key) } }
}

/**
 * Marks this element as the target of hint [id]. Its bounds are kept in root coordinates and follow
 * scrolling and rotation; they're dropped when it leaves composition. Does nothing when hints are off.
 * A target inside another window (a dialog, bottom sheet or popup) is ignored and counts as not laid
 * out, since its bounds aren't in the host's coordinates.
 */
fun Modifier.hintTarget(id: String): Modifier = composed {
    val controller = LocalHints.current
    val view = LocalView.current
    if (controller == null || view !== controller.hostView) {
        Modifier
    } else {
        val token = remember { Any() }
        DisposableEffect(controller, token) { onDispose { controller.removeTarget(token) } }
        Modifier.onGloballyPositioned {
            val full = Rect(it.positionInRoot(), it.size.toSize())
            controller.setTarget(token, id, it.boundsInRoot(), full)
        }
    }
}

/** Dim layer with a spotlight on [target], the hint card, and the "More about this" sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HintOverlay(controller: HintController, hint: Hint, target: Rect, modifier: Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val cut = with(density) { target.inflate(8.dp.toPx()) }
    val radius = with(density) { 16.dp.toPx() }
    var moreOpen by remember(hint.id) { mutableStateOf(false) }

    val skipped = stringResource(R.string.hints_skipped)
    val next = { controller.done(hint.id) }
    val skip = {
        controller.skipAll()
        Toast.makeText(context, skipped, Toast.LENGTH_LONG).show()
    }

    // Back dismisses the hint instead of leaving the app under it. Keyed so each hint registers
    // again and stays ahead of any back handler the screen added meanwhile.
    key(hint.id) { BackHandler { next() } }

    // Scrim taps wait a moment after each new hint, so the second tap of a quick double tap doesn't
    // dismiss the next hint unread. Back and the card's buttons work at once.
    var armed by remember(hint.id) { mutableStateOf(false) }
    LaunchedEffect(hint.id) {
        delay(TAP_GUARD_MS)
        armed = true
    }

    val currentCut by rememberUpdatedState(cut)
    val onTap by rememberUpdatedState<(Offset) -> Unit> { at ->
        if (armed) {
            if (currentCut.contains(at)) moreOpen = true else next()
        }
    }

    Box(modifier) {
        // The scrim takes every touch, so nothing underneath ever reacts. TalkBack skips it.
        Spacer(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics { }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawBehind {
                    drawRect(Color.Black.copy(alpha = 0.6f))
                    drawRoundRect(
                        color = Color.Black,
                        topLeft = cut.topLeft,
                        size = cut.size,
                        cornerRadius = CornerRadius(radius, radius),
                        blendMode = BlendMode.Clear,
                    )
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var tap = true
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) tap = false
                                change.consume()
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                        if (tap) onTap(down.position)
                    }
                },
        )
        HintCardPlacement(cut) {
            HintCard(hint, onGotIt = next, onSkip = skip, onMore = { moreOpen = true })
        }
    }

    if (moreOpen) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        // Closing the sheet any way counts as having read the hint.
        ModalBottomSheet(onDismissRequest = { moreOpen = false; next() }, sheetState = sheet) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                Text(
                    stringResource(R.string.hints_more_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(4.dp))
                Text(stringResource(hint.title), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(hint.more), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        scope.launch { sheet.hide() }.invokeOnCompletion { moreOpen = false; next() }
                    },
                    modifier = Modifier.align(Alignment.End),
                    contentPadding = TightButtonPadding,
                ) { OneLine(stringResource(R.string.hints_got_it)) }
            }
        }
    }
}

/** Puts the card below the spotlight if it fits, otherwise above, inside the safe drawing area. */
@Composable
private fun HintCardPlacement(cut: Rect, card: @Composable () -> Unit) {
    val insets = WindowInsets.safeDrawing
    Layout(content = card, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val margin = 16.dp.roundToPx()
        val gap = 12.dp.roundToPx()
        val left = insets.getLeft(this, layoutDirection) + margin
        val right = w - insets.getRight(this, layoutDirection) - margin
        val top = insets.getTop(this) + margin
        val bottom = h - insets.getBottom(this) - margin
        val placeable = measurables.first().measure(
            Constraints(
                maxWidth = minOf(right - left, 420.dp.roundToPx()).coerceAtLeast(0),
                maxHeight = (bottom - top).coerceAtLeast(0),
            ),
        )
        val x = (cut.center.x - placeable.width / 2f).roundToInt().coerceIn(left, max(left, right - placeable.width))
        val below = cut.bottom.roundToInt() + gap
        val above = cut.top.roundToInt() - gap - placeable.height
        val y = when {
            below + placeable.height <= bottom -> below
            above >= top -> above
            else -> (bottom - placeable.height).coerceAtLeast(top) // a huge target: overlap it rather than leave the screen
        }
        layout(w, h) { placeable.place(x, y) }
    }
}

@Composable
private fun HintCard(hint: Hint, onGotIt: () -> Unit, onSkip: () -> Unit, onMore: () -> Unit) {
    val title = stringResource(hint.title)
    val moreLabel = stringResource(R.string.hints_more_title)
    // Always opaque (not glass) so it reads cleanly over the scrim; outlines still follow Appearance.
    Surface(
        modifier = Modifier
            .semantics {
                liveRegion = LiveRegionMode.Polite
                paneTitle = title
                // TalkBack can't tap inside the spotlight, so the "more" sheet is offered as an action.
                customActions = listOf(CustomAccessibilityAction(moreLabel) { onMore(); true })
            }
            // Taps on the card's text stay on the card instead of reaching the scrim.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        border = if (LocalTwinnExtras.current.outlines) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
        } else {
            null
        },
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(hint.body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            ButtonRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onSkip, contentPadding = TightButtonPadding) { OneLine(stringResource(R.string.hints_skip)) }
                Button(onClick = onGotIt, contentPadding = TightButtonPadding) { OneLine(stringResource(R.string.hints_got_it)) }
            }
        }
    }
}
