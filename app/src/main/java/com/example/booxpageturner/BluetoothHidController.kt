package com.example.booxpageturner

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

sealed interface HidState {
    object Idle : HidState
    object BluetoothOff : HidState
    object BluetoothUnavailable : HidState
    object ProfileUnsupported : HidState
    object Registering : HidState
    object Ready : HidState
    data class Connected(val deviceName: String?) : HidState
    data class Error(val reason: HidError) : HidState
}

enum class HidError {
    REGISTER_FAILED,
    UNEXPECTED
}

@SuppressLint("MissingPermission")
class BluetoothHidController(context: Context) {

    fun interface StateListener {
        fun onStateChanged(state: HidState)
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)

    var state: HidState = HidState.Idle
        private set

    private var listener: StateListener? = null
    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private var registered = false
    private var registering = false
    private var released = false
    private var proxyRequested = false
    private var receiverRegistered = false

    private val adapterReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                BluetoothAdapter.STATE_OFF -> onAdapterOff()
                BluetoothAdapter.STATE_ON -> onAdapterOn()
            }
        }
    }

    private val profileTimeout = Runnable {
        if (hidDevice == null) {
            proxyRequested = false
            if (!released) setState(HidState.ProfileUnsupported)
        }
    }

    private val registrationTimeout = Runnable {
        if (registering && !registered) {
            registering = false
            runCatching { hidDevice?.unregisterApp() }
            if (!released) setState(HidState.Error(HidError.REGISTER_FAILED))
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            proxyRequested = false
            mainHandler.removeCallbacks(profileTimeout)
            if (released) {
                runCatching {
                    bluetoothManager?.adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                }
                return
            }
            val hid = proxy as? BluetoothHidDevice
            if (hid == null) {
                setState(HidState.ProfileUnsupported)
                return
            }
            hidDevice = hid
            registerApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = null
            connectedDevice = null
            registered = false
            registering = false
            proxyRequested = false
            if (!released) {
                val adapterOff = bluetoothManager?.adapter?.isEnabled == false
                setState(if (adapterOff) HidState.BluetoothOff else HidState.BluetoothUnavailable)
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
            mainHandler.removeCallbacks(registrationTimeout)
            registering = false
            registered = isRegistered

            when {
                isRegistered -> {
                    connectedDevice = pluggedDevice
                    publishConnectionState()
                }

                released -> setState(HidState.Idle)

                else -> {
                    connectedDevice = null
                    setState(HidState.Error(HidError.REGISTER_FAILED))
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    publishConnectionState()
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice?.address == device.address) {
                        connectedDevice = null
                    }
                    publishConnectionState()
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ) }
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ) }
        }

        override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) = Unit

        override fun onInterruptData(device: BluetoothDevice, reportId: Byte, data: ByteArray) = Unit

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            connectedDevice = null
            publishConnectionState()
        }
    }

    fun attach(stateListener: StateListener) {
        listener = stateListener
        stateListener.onStateChanged(state)
    }

    fun detach() {
        listener = null
    }

    fun start() {
        released = false
        ensureAdapterReceiver()

        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            setState(HidState.BluetoothUnavailable)
            return
        }
        if (!adapter.isEnabled) {
            setState(HidState.BluetoothOff)
            return
        }
        if (registered) {
            publishConnectionState()
            return
        }
        if (registering) return

        val existing = hidDevice
        if (existing != null) {
            registerApp()
            return
        }

        if (proxyRequested) return
        proxyRequested = true
        setState(HidState.Registering)

        val accepted = runCatching {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        }.getOrDefault(false)

        if (!accepted) {
            proxyRequested = false
            setState(HidState.ProfileUnsupported)
            return
        }

        mainHandler.postDelayed(profileTimeout, PROFILE_TIMEOUT_MS)
    }

    fun shutdown() {
        released = true
        registering = false
        mainHandler.removeCallbacks(profileTimeout)
        mainHandler.removeCallbacks(registrationTimeout)

        val hid = hidDevice
        if (hid != null) {
            runCatching { hid.unregisterApp() }
            runCatching {
                bluetoothManager?.adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
            }
        }

        hidDevice = null
        connectedDevice = null
        registered = false
        proxyRequested = false

        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(adapterReceiver) }
            receiverRegistered = false
        }

        setState(HidState.Idle)
    }

    fun send(mode: PageTurnMode, forward: Boolean): Boolean {
        val hid = hidDevice ?: return false
        val device = connectedDevice ?: return false
        if (!registered) return false

        val report = mode.reportFor(forward)
        val sent = runCatching {
            hid.sendReport(device, report.reportId, report.payload)
        }.getOrDefault(false)
        if (!sent) return false

        mainHandler.postDelayed({
            runCatching {
                hid.sendReport(device, report.reportId, ByteArray(report.payload.size))
            }
        }, KEY_UP_DELAY_MS)

        return true
    }

    private fun registerApp() {
        val hid = hidDevice ?: run {
            setState(HidState.ProfileUnsupported)
            return
        }
        if (registering || registered) return

        registering = true
        setState(HidState.Registering)

        val accepted = registerHidApp(hid)

        if (!accepted) {
            registering = false
            setState(HidState.Error(HidError.REGISTER_FAILED))
            return
        }

        mainHandler.postDelayed(registrationTimeout, REGISTRATION_TIMEOUT_MS)
    }

    private fun registerHidApp(hid: BluetoothHidDevice): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hid.registerApp(
                SDP_SETTINGS,
                QOS_SETTINGS,
                QOS_SETTINGS,
                appContext.mainExecutor,
                hidCallback
            )
        } else {
            val method = BluetoothHidDevice::class.java.getMethod(
                "registerApp",
                BluetoothHidDeviceAppSdpSettings::class.java,
                BluetoothHidDeviceAppQosSettings::class.java,
                BluetoothHidDeviceAppQosSettings::class.java,
                BluetoothHidDevice.Callback::class.java,
                Handler::class.java
            )
            method.invoke(
                hid,
                SDP_SETTINGS,
                QOS_SETTINGS,
                QOS_SETTINGS,
                hidCallback,
                mainHandler
            ) as Boolean
        }
    }.getOrDefault(false)

    private fun ensureAdapterReceiver() {
        if (receiverRegistered) return
        val ok = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                adapterReceiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.isSuccess
        receiverRegistered = ok
    }

    private fun onAdapterOff() {
        mainHandler.post {
            registering = false
            registered = false
            connectedDevice = null
            mainHandler.removeCallbacks(profileTimeout)
            mainHandler.removeCallbacks(registrationTimeout)

            hidDevice?.let { hid ->
                runCatching {
                    bluetoothManager?.adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
                }
            }
            hidDevice = null
            proxyRequested = false

            if (!released) setState(HidState.BluetoothOff)
        }
    }

    private fun onAdapterOn() {
        mainHandler.post {
            if (!released && state == HidState.BluetoothOff) {
                setState(HidState.Idle)
            }
        }
    }

    private fun publishConnectionState() {
        if (released) return
        val device = connectedDevice
        setState(
            if (registered) {
                if (device != null) HidState.Connected(safeName(device)) else HidState.Ready
            } else {
                HidState.Idle
            }
        )
    }

    private fun safeName(device: BluetoothDevice): String? =
        runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { device.address }.getOrNull()

    private fun setState(newState: HidState) {
        if (state == newState) return
        state = newState
        listener?.onStateChanged(newState)
    }

    companion object {
        private const val APP_NAME = "Boox Page Turner"
        private const val APP_DESCRIPTION = "Wireless page turn remote"
        private const val APP_PROVIDER = "BooxPageTurner"

        private const val PROFILE_TIMEOUT_MS = 6_000L
        private const val REGISTRATION_TIMEOUT_MS = 6_000L
        private const val KEY_UP_DELAY_MS = 14L

        private val REPORT_DESCRIPTOR: ByteArray = intArrayOf(
            0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
            0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00,
            0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
            0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
            0x95, 0x05, 0x75, 0x01, 0x05, 0x08, 0x19, 0x01,
            0x29, 0x05, 0x91, 0x02,
            0x95, 0x01, 0x75, 0x03, 0x91, 0x01,
            0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65,
            0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
            0xC0,
            0x05, 0x0C, 0x09, 0x01, 0xA1, 0x01, 0x85, 0x02,
            0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x02,
            0x09, 0xE9, 0x09, 0xEA, 0x81, 0x02,
            0x95, 0x06, 0x81, 0x01,
            0xC0
        ).map { it.toByte() }.toByteArray()

        private val SDP_SETTINGS = BluetoothHidDeviceAppSdpSettings(
            APP_NAME,
            APP_DESCRIPTION,
            APP_PROVIDER,
            BluetoothHidDevice.SUBCLASS1_KEYBOARD,
            REPORT_DESCRIPTOR
        )

        private val QOS_SETTINGS = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            11250,
            -1
        )
    }
}
