package com.twinndroid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.lerp
import com.twinndroid.R
import com.twinndroid.ui.hints.HintHost
import com.twinndroid.ui.hints.HintPrefs
import com.twinndroid.ui.theme.AnimatedBackground
import com.twinndroid.ui.theme.Backdrop
import com.twinndroid.ui.theme.LocalBackdrop
import com.twinndroid.ui.theme.rememberBackdrop
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
private fun tabs() = listOf(
    TabItem(stringResource(R.string.tab_clones), Icons.Rounded.Layers),
    TabItem(stringResource(R.string.tab_new_clone), Icons.Rounded.AddCircle),
    TabItem(stringResource(R.string.tab_sandbox), Icons.Rounded.GppGood),
    TabItem(stringResource(R.string.tab_extract), Icons.Rounded.Unarchive),
)

/**
 * The whole app. [playIntro] and [introMs] come from MainActivity, which decides once per activity
 * whether the opening animation plays; hints and the update dialog wait until it's over.
 * [onIntroDone] runs once it has ended, or straight away when it doesn't play.
 */
@Composable
fun TwinnRoot(vm: MainViewModel, playIntro: Boolean = false, introMs: Int = 0, onIntroDone: () -> Unit = {}) {
    BackHandler(enabled = vm.screen != Screen.Home && vm.build == null) {
        when (vm.screen) {
            Screen.Editor -> vm.closeEditor()
            Screen.IconEditor, Screen.Cell -> vm.screen = Screen.Editor
            Screen.Background, Screen.Header, Screen.MyThemes -> vm.screen = Screen.Appearance
            Screen.Language -> vm.screen = Screen.Settings
            else -> vm.screen = Screen.Home
        }
    }
    BackHandler(enabled = vm.build?.running == false) { vm.dismissBuild() }

    // True at once when the intro doesn't play, so nothing extra is drawn then.
    var introFinished by remember { mutableStateOf(!playIntro) }
    val introDone by androidx.compose.runtime.rememberUpdatedState(onIntroDone)
    LaunchedEffect(introFinished) { if (introFinished) introDone() }
    val backdrop = rememberBackdrop()
    // Settles once, on the first launch, whether this install gets hints. The host follows the stored flag.
    val appContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { HintPrefs(appContext).decideOnce(appContext) }
    }
    // Pages aren't inside a Scaffold/Surface, so set the content colour explicitly.
    Box(Modifier.fillMaxSize()) {
        // HintHost follows the hints pref itself; here it only waits for the intro.
        HintHost(enabled = introFinished) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                LocalBackdrop provides backdrop,
            ) { RootContent(vm, backdrop) }
        }
        // Drawn over the real first screen, so the app is ready underneath when it ends.
        if (!introFinished) IntroOverlay(introMs) { introFinished = true }
    }

    vm.message?.let { msg ->
        AlertDialog(
            onDismissRequest = { vm.message = null },
            confirmButton = { TextButton(onClick = { vm.message = null }) { Text(stringResource(R.string.ok)) } },
            text = { Text(msg, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge) },
        )
    }

    vm.appUpdate?.let { update ->
        // Wait while a Get Lab dialog is up; once ours has opened its own gate entry must not hide it.
        var opened by remember(update) { mutableStateOf(false) }
        // The update stays in vm.appUpdate meanwhile, so it appears once the permission question is answered.
        if (introFinished && !vm.notificationsPending && (opened || !ApkInstallGate.active)) {
            SideEffect { opened = true }
            UpdateDialog(update) { vm.appUpdate = null }
        }
    }
}

@Composable
private fun RootContent(vm: MainViewModel, backdrop: Backdrop) {
    Box(Modifier.fillMaxSize()) {
        AnimatedBackground(backdrop)

        val uiAlpha by androidx.compose.animation.core.animateFloatAsState(if (vm.peek) 0f else 1f, label = "peek")
        AnimatedContent(
            modifier = Modifier.graphicsLayer { alpha = uiAlpha },
            targetState = vm.screen,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val enter = slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { w -> if (forward) w / 4 else -w / 4 } +
                    fadeIn(tween(220))
                val exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { w -> if (forward) -w / 6 else w / 6 } +
                    fadeOut(tween(160))
                enter togetherWith exit
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Home -> MainTabs(vm)
                Screen.Editor -> EditorScreen(vm)
                Screen.IconEditor -> IconEditorScreen(vm)
                Screen.Cell -> CellScreen(vm)
                Screen.Settings -> SettingsScreen(vm)
                Screen.Language -> LanguageScreen(vm)
                Screen.Appearance -> AppearanceScreen(vm)
                Screen.Background -> BackgroundScreen(vm)
                Screen.Header -> HeaderSettingsScreen(vm)
                Screen.MyThemes -> MyThemesScreen(vm)
            }
        }

        if (vm.peek) {
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) { vm.peek = false },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    stringResource(R.string.tap_to_return),
                    modifier = Modifier.navigationBarsPadding().padding(32.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }

        AnimatedVisibility(vm.busy, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        AnimatedVisibility(
            vm.build != null,
            enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.96f),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.96f),
        ) {
            vm.build?.let { BuildOverlay(vm, it) }
        }
        vm.startCheck?.let { StartCheckSheet(vm, it) }
    }
}

@Composable
private fun MainTabs(vm: MainViewModel) {
    val sandbox: SandboxViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val pager = rememberPagerState(initialPage = vm.tab) { 4 }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { vm.tab = it } }
    LaunchedEffect(vm.tab) { if (vm.tab != pager.currentPage && !pager.isScrollInProgress) pager.animateScrollToPage(vm.tab) }

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 1,
            key = { it },
        ) { page ->
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val offset = pager.getOffsetDistanceInPages(page).absoluteValue.coerceIn(0f, 1f)
                    alpha = lerp(1f, 0.35f, offset)
                    val scale = lerp(1f, 0.94f, offset)
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                when (page) {
                    0 -> ClonesPage(vm, onNewClone = { scope.launch { pager.animateScrollToPage(1) } }, active = pager.settledPage == 0)
                    1 -> NewClonePage(vm, active = pager.settledPage == 1)
                    MainViewModel.SANDBOX_TAB -> SandboxPage(vm, sandbox, active = pager.settledPage == MainViewModel.SANDBOX_TAB)
                    else -> ExtractPage(vm, active = pager.settledPage == 3)
                }
            }
        }
        CreatorCredit(Modifier.padding(top = 2.dp))
        PillTabBar(
            tabs = tabs(),
            selected = pager.targetPage,
            onSelect = { i -> scope.launch { pager.animateScrollToPage(i, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) } },
        )
    }
}
