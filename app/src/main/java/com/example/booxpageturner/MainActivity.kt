package com.example.booxpageturner

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

@SuppressLint("MissingPermission")
class MainActivity : AppCompatActivity() {

    private val controller by lazy { (application as BooxPageTurnerApp).hidController }
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var statusHint: TextView
    private lateinit var actionButton: MaterialButton
    private lateinit var modeGroup: RadioGroup
    private lateinit var backZone: View
    private lateinit var forwardZone: View

    private var currentState: HidState = HidState.Idle
    private var currentMode: PageTurnMode = PageTurnMode.ARROWS
    private var baseHint: String = ""
    private var pendingConnect = false
    private var unsupportedDialogShown = false
    private var transientHint: Runnable? = null

    private val stateListener = BluetoothHidController.StateListener { state ->
        renderState(state)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            if (pendingConnect) {
                pendingConnect = false
                connectNow()
            }
        } else {
            pendingConnect = false
            showPermissionDialog()
        }
    }

    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (bluetoothAdapter()?.isEnabled == true) {
            connectNow()
        } else {
            showTransientHint(getString(R.string.hint_bluetooth_required))
        }
    }

    private val discoverableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            showTransientHint(getString(R.string.hint_discoverable))
        } else {
            showTransientHint(getString(R.string.hint_discoverable_failed))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContentView(R.layout.activity_main)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        bindViews()
        applyInsets()
        restoreMode()
        setupListeners()
    }

    override fun onStart() {
        super.onStart()
        controller.attach(stateListener)
        renderState(controller.state)

        if (!hasRuntimePermissions() && controller.state == HidState.Idle) {
            val text = getString(R.string.hint_permissions_needed)
            baseHint = text
            statusHint.text = text
        }
    }

    override fun onStop() {
        controller.detach()
        super.onStop()
    }

    override fun onDestroy() {
        transientHint?.let { mainHandler.removeCallbacks(it) }
        if (isFinishing) {
            controller.shutdown()
        }
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    triggerPageTurn(forward = true, source = null)
                }
                return true
            }

            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                    triggerPageTurn(forward = false, source = null)
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bindViews() {
        statusDot = findViewById(R.id.statusDot)
        statusText = findViewById(R.id.statusText)
        statusHint = findViewById(R.id.statusHint)
        actionButton = findViewById(R.id.mainActionButton)
        modeGroup = findViewById(R.id.modeGroup)
        backZone = findViewById(R.id.backZone)
        forwardZone = findViewById(R.id.forwardZone)
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun restoreMode() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        currentMode = PageTurnMode.fromStorage(prefs.getString(KEY_MODE, null))
        modeGroup.check(
            when (currentMode) {
                PageTurnMode.ARROWS -> R.id.modeArrows
                PageTurnMode.PAGE -> R.id.modePage
                PageTurnMode.MEDIA -> R.id.modeMedia
            }
        )
    }

    private fun setupListeners() {
        actionButton.setOnClickListener {
            unsupportedDialogShown = false
            when (currentState) {
                HidState.Ready, is HidState.Connected -> makeDiscoverable()
                HidState.Registering -> Unit
                else -> requestPermissionsAndConnect()
            }
        }

        actionButton.setOnLongClickListener {
            unsupportedDialogShown = false
            controller.shutdown()
            Toast.makeText(this, R.string.toast_registration_reset, Toast.LENGTH_SHORT).show()
            true
        }

        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            currentMode = when (checkedId) {
                R.id.modePage -> PageTurnMode.PAGE
                R.id.modeMedia -> PageTurnMode.MEDIA
                else -> PageTurnMode.ARROWS
            }
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit { putString(KEY_MODE, currentMode.name) }
        }

        backZone.setOnClickListener { triggerPageTurn(forward = false, source = backZone) }
        forwardZone.setOnClickListener { triggerPageTurn(forward = true, source = forwardZone) }
    }

    private fun triggerPageTurn(forward: Boolean, source: View?) {
        (source ?: window.decorView)
            .performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

        if (!controller.send(currentMode, forward)) {
            showTransientHint(getString(R.string.hint_not_connected))
        }
    }

    private fun requestPermissionsAndConnect() {
        if (hasRuntimePermissions()) {
            connectNow()
        } else {
            pendingConnect = true
            permissionLauncher.launch(requiredPermissions())
        }
    }

    private fun connectNow() {
        val adapter = bluetoothAdapter()
        if (adapter == null) {
            controller.start()
            return
        }
        if (!adapter.isEnabled) {
            controller.start()
            runCatching {
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }.onFailure {
                showTransientHint(getString(R.string.hint_bluetooth_required))
            }
            return
        }

        makeDiscoverable()
        controller.start()
    }

    private fun makeDiscoverable() {
        runCatching {
            discoverableLauncher.launch(
                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, DISCOVERABLE_SECONDS)
            )
        }.onFailure {
            showTransientHint(getString(R.string.hint_discoverable_failed))
        }
    }

    private fun renderState(state: HidState) {
        currentState = state

        val dotRes: Int
        val status: String
        val hint: String
        var buttonText = getString(R.string.action_connect)
        var buttonEnabled = true

        when (state) {
            HidState.Idle -> {
                dotRes = R.drawable.dot_idle
                status = getString(R.string.status_idle)
                hint = getString(R.string.hint_idle)
            }

            HidState.BluetoothOff -> {
                dotRes = R.drawable.dot_error
                status = getString(R.string.status_bt_off)
                hint = getString(R.string.hint_bt_off)
                buttonText = getString(R.string.action_enable_bt)
            }

            HidState.BluetoothUnavailable -> {
                dotRes = R.drawable.dot_error
                status = getString(R.string.status_unavailable)
                hint = getString(R.string.hint_unavailable)
                buttonText = getString(R.string.action_retry)
            }

            HidState.ProfileUnsupported -> {
                dotRes = R.drawable.dot_error
                status = getString(R.string.status_profile_unsupported)
                hint = getString(R.string.hint_profile_unsupported)
                buttonText = getString(R.string.action_retry)
            }

            HidState.Registering -> {
                dotRes = R.drawable.dot_ready
                status = getString(R.string.status_registering)
                hint = getString(R.string.hint_registering)
                buttonText = getString(R.string.action_preparing)
                buttonEnabled = false
            }

            HidState.Ready -> {
                dotRes = R.drawable.dot_ready
                status = getString(R.string.status_ready)
                hint = getString(R.string.hint_ready)
                buttonText = getString(R.string.action_discoverable)
            }

            is HidState.Connected -> {
                dotRes = R.drawable.dot_connected
                status = getString(
                    R.string.status_connected,
                    state.deviceName ?: getString(R.string.status_unknown_device)
                )
                hint = getString(R.string.hint_connected)
                buttonText = getString(R.string.action_discoverable)
            }

            is HidState.Error -> {
                dotRes = R.drawable.dot_error
                status = getString(R.string.status_error)
                hint = getString(R.string.hint_error)
                buttonText = getString(R.string.action_retry)
            }
        }

        statusDot.setBackgroundResource(dotRes)
        statusText.text = status
        baseHint = hint
        if (transientHint == null) {
            statusHint.text = hint
        }
        actionButton.text = buttonText
        actionButton.isEnabled = buttonEnabled

        if (state is HidState.ProfileUnsupported && !unsupportedDialogShown) {
            unsupportedDialogShown = true
            showUnsupportedDialog()
        }
    }

    private fun showTransientHint(text: String) {
        transientHint?.let { mainHandler.removeCallbacks(it) }
        statusHint.text = text

        val runnable = Runnable {
            transientHint = null
            statusHint.text = baseHint
        }
        transientHint = runnable
        mainHandler.postDelayed(runnable, TRANSIENT_HINT_MS)
    }

    private fun showPermissionDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_permission_title)
            .setMessage(R.string.dialog_permission_message)
            .setPositiveButton(R.string.action_open_settings) { _, _ -> openAppSettings() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showUnsupportedDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_unsupported_title)
            .setMessage(R.string.dialog_unsupported_message)
            .setPositiveButton(R.string.action_ok, null)
            .show()
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        runCatching { startActivity(intent) }
    }

    private fun bluetoothAdapter(): BluetoothAdapter? =
        getSystemService(BluetoothManager::class.java)?.adapter

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }

    private fun hasRuntimePermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return requiredPermissions().all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    companion object {
        private const val PREFS_NAME = "boox_page_turner"
        private const val KEY_MODE = "page_turn_mode"
        private const val DISCOVERABLE_SECONDS = 300
        private const val TRANSIENT_HINT_MS = 2_200L
    }
}
