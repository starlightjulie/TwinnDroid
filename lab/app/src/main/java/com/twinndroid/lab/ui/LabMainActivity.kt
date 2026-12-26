package com.twinndroid.lab.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twinndroid.lab.LabIcons
import com.twinndroid.lab.LabPrefs
import com.twinndroid.lab.LabUpdates
import com.twinndroid.lab.OpenInLab
import com.twinndroid.lab.ui.theme.LabBackdrop
import com.twinndroid.lab.ui.theme.LabBackground
import com.twinndroid.lab.ui.theme.LabPresets
import com.twinndroid.lab.ui.theme.LabTheme
import com.twinndroid.lab.ui.theme.ThemeMode
import top.niunaijun.blackboxa.R

/**
 * Lab's launcher screen. Order on a fresh install: warning, then storage permission, then home.
 * The engine itself is set up in App, as before. Orientation and screen size changes are handled
 * in the manifest, so this state survives rotation. The home-screen icons are aliases of it (see [LabIcons]).
 */
class LabMainActivity : AppCompatActivity() {
    private enum class Stage { WARNING, STORAGE, HOME }

    private var stage by mutableStateOf(Stage.WARNING)
    private var storagePrompt by mutableStateOf(false)

    /** Look settings, held as state so a change in Settings recolours the app at once. */
    private lateinit var labPrefs: LabPrefs
    private var presetId by mutableStateOf("default")
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var dynamicColor by mutableStateOf(false)
    private var backdrop by mutableStateOf(LabBackdrop.NONE)
    private var icon by mutableStateOf(LabIcons.all.first().alias)
    private var checkUpdates by mutableStateOf(true)

    /** Settings is a simple in-activity screen switch, not a second destination. Saved across recreation. */
    private var showSettings by mutableStateOf(false)

    /** An "add this app" request waiting for the home stage. Saved, so it survives recreation. */
    private var heldRequest by mutableStateOf<String?>(null)

    private val storageResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { stage = Stage.HOME }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge, so the bar icon colours LabTheme picks actually show; screens pad for the bars.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        labPrefs = LabPrefs(this)
        presetId = labPrefs.presetId
        themeMode = labPrefs.themeMode
        dynamicColor = labPrefs.dynamicColor
        backdrop = labPrefs.backdrop
        icon = labPrefs.icon
        checkUpdates = labPrefs.checkUpdates
        if (savedInstanceState != null) {
            // Recreated (dark mode, language switch): go back to where we were, don't restart the flow.
            stage = Stage.values().getOrElse(savedInstanceState.getInt(STATE_STAGE, 0)) { Stage.HOME }
            storagePrompt = savedInstanceState.getBoolean(STATE_PROMPT, false)
            // The launching intent was already read (and consumed) before; only the held request carries over.
            heldRequest = savedInstanceState.getString(STATE_REQUEST)
            showSettings = savedInstanceState.getBoolean(STATE_SETTINGS, false)
        } else {
            takeRequest(intent)
            if (getSharedPreferences("lab", MODE_PRIVATE).getBoolean("warned", false)) afterWarning()
        }
        setContent {
            LabTheme(presetId, themeMode, dynamicColor) {
                when (stage) {
                    Stage.WARNING -> AlertDialog(
                        onDismissRequest = {},
                        title = { Text(stringResource(R.string.lab_warning_title)) },
                        text = { Text(stringResource(R.string.lab_warning_body)) },
                        confirmButton = {
                            TextButton(onClick = {
                                getSharedPreferences("lab", MODE_PRIVATE).edit().putBoolean("warned", true).apply()
                                afterWarning()
                            }) { Text(stringResource(R.string.lab_warning_ok)) }
                        },
                    )
                    Stage.STORAGE -> if (storagePrompt) AlertDialog(
                        onDismissRequest = {},
                        title = { Text(stringResource(R.string.lab_storage_title)) },
                        text = { Text(stringResource(R.string.lab_storage_body)) },
                        confirmButton = {
                            TextButton(onClick = { storagePrompt = false; openAllFilesAccessSettings() }) {
                                Text(stringResource(R.string.lab_storage_grant))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { storagePrompt = false; stage = Stage.HOME }) {
                                Text(stringResource(R.string.lab_storage_later))
                            }
                        },
                    )
                    Stage.HOME -> {
                        val vm: LabViewModel = viewModel()
                        // Applied only here, so the warning and storage dialogs are never skipped.
                        LaunchedEffect(heldRequest) {
                            heldRequest?.let { vm.requestAdd(it); heldRequest = null }
                        }
                        // Once per process, and only here, so it never lands over the warning or storage dialogs.
                        LaunchedEffect(Unit) {
                            if (!updateChecked && labPrefs.checkUpdates) {
                                val found = LabUpdates.check(currentVersion())
                                updateChecked = true
                                updateVersion = found
                            }
                        }
                        updateVersion?.let { v ->
                            UpdateDialog(
                                version = v,
                                onOpen = { updateVersion = null; openReleasePage() },
                                onDismiss = { updateVersion = null },
                            )
                        }
                        LabBackground(backdrop) {
                            if (showSettings) {
                                val settingsVm: SettingsViewModel = viewModel()
                                SettingsScreen(
                                    vm = settingsVm,
                                    spaceId = vm.spaces.firstOrNull { it.id == vm.selected }?.id,
                                    spaceName = vm.spaces.firstOrNull { it.id == vm.selected }?.name ?: "",
                                    presetId = presetId,
                                    mode = themeMode,
                                    dynamic = dynamicColor,
                                    onPreset = {
                                        val next = LabBackdrop.afterPreset(backdrop, LabPresets.byId(presetId), LabPresets.byId(it))
                                        presetId = it; labPrefs.presetId = it
                                        backdrop = next; labPrefs.backdrop = next
                                    },
                                    backdrop = backdrop,
                                    onBackdrop = { backdrop = it; labPrefs.backdrop = it },
                                    icon = icon,
                                    onIcon = { icon = it; labPrefs.icon = it },
                                    onMode = { themeMode = it; labPrefs.themeMode = it },
                                    onDynamic = { dynamicColor = it; labPrefs.dynamicColor = it },
                                    checkUpdates = checkUpdates,
                                    onCheckUpdates = { checkUpdates = it; labPrefs.checkUpdates = it },
                                    onBack = { showSettings = false },
                                )
                            } else {
                                HomeScreen(vm, onSettings = { showSettings = true })
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Not on a rotation or language switch: Lab is still in front then.
        if (!isChangingConfigurations) LabIcons.apply(this, labPrefs.icon)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeRequest(intent)
    }

    /** Reads an add-app request from [intent] once, then strips the extra so it can't be replayed. */
    private fun takeRequest(intent: Intent?) {
        // A crafted extra (say a Serializable that won't unparcel) must not crash Lab: treat it as no request.
        val pkg = try {
            OpenInLab.requested(intent?.action, intent?.getStringExtra(OpenInLab.EXTRA_PACKAGE), packageName)
        } catch (e: Exception) {
            null
        }
        if (intent != null) {
            try {
                intent.action = Intent.ACTION_MAIN
                intent.removeExtra(OpenInLab.EXTRA_PACKAGE)
            } catch (e: Exception) {
                // Nothing more to strip.
            }
        }
        if (pkg != null) {
            heldRequest = pkg
            // The Add sheet lives on the home screen, so leave Settings to let it show.
            showSettings = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_STAGE, stage.ordinal)
        outState.putBoolean(STATE_PROMPT, storagePrompt)
        outState.putString(STATE_REQUEST, heldRequest)
        outState.putBoolean(STATE_SETTINGS, showSettings)
    }

    private fun currentVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    private fun openReleasePage() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(LabUpdates.RELEASE_URL)))
        } catch (e: Exception) {
            Log.w(TAG, "No browser for the release page: ${e.message}")
        }
    }

    private fun afterWarning() {
        stage = Stage.STORAGE
        checkStoragePermission()
    }

    /** Same checks as the old MainActivity. Either asks, or moves on to home. */
    private fun checkStoragePermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (!Environment.isExternalStorageManager()) {
                    Log.w(TAG, "MANAGE_EXTERNAL_STORAGE permission not granted")
                    storagePrompt = true
                    return
                }
            } else if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.w(TAG, "Storage permissions not granted on Android ${Build.VERSION.SDK_INT}")
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    STORAGE_PERMISSION_REQUEST_CODE,
                )
                return
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking storage permission: ${e.message}")
        }
        stage = Stage.HOME
    }

    private fun openAllFilesAccessSettings() {
        try {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
            intent.data = Uri.parse("package:$packageName")
            storageResult.launch(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error opening storage settings: ${e.message}")
            try {
                storageResult.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (e2: Exception) {
                Log.e(TAG, "Error opening fallback storage settings: ${e2.message}")
                stage = Stage.HOME
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE) stage = Stage.HOME
    }

    private companion object {
        /** Process-level, so a recreation (rotation, language switch) doesn't ask GitHub again. */
        var updateChecked = false

        /** A newer Lab version waiting to be shown. Also process-level so a recreation keeps the dialog. */
        var updateVersion by mutableStateOf<String?>(null)

        const val TAG = "LabActivity"
        const val STATE_STAGE = "stage"
        const val STATE_PROMPT = "storage_prompt"
        const val STATE_REQUEST = "held_request"
        const val STATE_SETTINGS = "show_settings"
        const val STORAGE_PERMISSION_REQUEST_CODE = 1001
    }
}
