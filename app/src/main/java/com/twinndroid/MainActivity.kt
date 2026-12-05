package com.twinndroid

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.twinndroid.ui.IntroRule
import com.twinndroid.ui.AppIcons
import com.twinndroid.ui.MainViewModel
import com.twinndroid.ui.TwinnRoot
import com.twinndroid.ui.theme.ThemeRepository
import com.twinndroid.ui.theme.TwinnTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

class MainActivity : AppCompatActivity() {
    private val vm: MainViewModel by viewModels()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { vm.notificationsPending = false }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash goes as soon as the first frame is drawn.
        val splash = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val theme = ThemeRepository.get(this)
        // Decided once per activity: recomposition can't start it again, and a recreated activity never plays it.
        val opening = theme.config.value.openingAnimation
        val scale = animatorScale()
        val playIntro = IntroRule.shouldPlay(
            opening,
            recreated = savedInstanceState != null,
            animatorScale = scale,
            launcherStart = IntroRule.isLauncherStart(
                intent?.action,
                hasLauncherCategory = intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true,
                flags = intent?.flags ?: 0,
            ),
        )
        val introMs = IntroRule.durationMs(opening, scale)
        // The intro is opaque from its first frame, so the splash goes at once instead of fading over it.
        if (playIntro) splash.setOnExitAnimationListener { it.remove() }
        // Held from the start so the update dialog can't flash up before the permission question.
        if (Build.VERSION.SDK_INT >= 33 && !vm.settings.askedNotifications) vm.notificationsPending = true
        setContent {
            val config by theme.config.collectAsState()
            TwinnTheme(config) { TwinnRoot(vm, playIntro, introMs, onIntroDone = ::askNotificationsOnce) }
        }
    }

    /** First launch on Android 13+: asks once, after the opening animation (or straight away when it doesn't play). */
    private fun askNotificationsOnce() {
        if (Build.VERSION.SDK_INT >= 33 && !vm.settings.askedNotifications) {
            vm.settings.askedNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.notificationsPending = false
        }
    }

    /** The system animator duration scale; 0 means the user removed animations. */
    private fun animatorScale(): Float = runCatching {
        android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppIcons.applyPending(this)
    }

    override fun onResume() {
        super.onResume()
        vm.refreshClones()
    }
}
