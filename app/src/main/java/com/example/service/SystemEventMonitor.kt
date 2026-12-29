package com.example.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import com.example.data.BatteryInfo
import com.example.data.BluetoothInfo
import com.example.data.IslandEventType
import com.example.data.IslandStateHub
import com.example.data.NetworkTelemetry
import com.example.data.RingerModeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Monitors real device hardware & system broadcasts:
 * - Battery % / charging / fast charge / temperature / low battery alerts
 * - Bluetooth ACL connect/disconnect + earbud battery level
 * - Ringer / Vibrate / Silent mode switches
 * - Camera AvailabilityCallback (green privacy dot) + Torch/Flashlight toggle
 * - AudioRecordingCallback (orange privacy dot)
 * - Network download/upload speeds via TrafficStats & hotspot indicator
 * - Orientation change for smart auto-hide in landscape fullscreen
 */
class SystemEventMonitor(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val wifiManager = context.applicationContext.getSystemService(WifiManager::class.java)

    private var backCameraId: String? = null
    private var lastChargingState: Boolean? = null
    private var lastLowBatteryAlerted = false
    private var lastRingerMode: Int? = null
    private var networkJob: Job? = null
    private var isStarted = false

    private val activeCameras = mutableSetOf<String>()

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            // Avoid counting our own torch toggle as camera-in-use
            if (IslandStateHub.runtime.value.flashlightOn && cameraId == backCameraId) return
            activeCameras.add(cameraId)
            IslandStateHub.updateRuntime { it.copy(cameraInUse = activeCameras.isNotEmpty()) }
        }

        override fun onCameraAvailable(cameraId: String) {
            activeCameras.remove(cameraId)
            IslandStateHub.updateRuntime { it.copy(cameraInUse = activeCameras.isNotEmpty()) }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == backCameraId) {
                IslandStateHub.updateRuntime { it.copy(flashlightOn = enabled) }
            }
        }
    }

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val active = !configs.isNullOrEmpty()
            IslandStateHub.updateRuntime { it.copy(micInUse = active) }
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryIntent(intent)
                Intent.ACTION_POWER_CONNECTED -> {
                    if (IslandStateHub.config.value.batteryAlertsEnabled) {
                        IslandStateHub.showTransientEvent(IslandEventType.CHARGING, 3600L)
                        IslandStateHub.triggerEdgeLight(0xFF2EE57DL)
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastChargingState = false
                }
                Intent.ACTION_BATTERY_LOW -> {
                    if (IslandStateHub.config.value.batteryAlertsEnabled && !lastLowBatteryAlerted) {
                        lastLowBatteryAlerted = true
                        IslandStateHub.showTransientEvent(IslandEventType.BATTERY_LOW, 4200L)
                        IslandStateHub.triggerEdgeLight(0xFFD71921L)
                    }
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerModeChanged()
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(intent, connected = true)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(intent, connected = false)
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> handleBluetoothBattery(intent)
                Intent.ACTION_CONFIGURATION_CHANGED -> updateOrientationAutoHide()
            }
        }
    }

    fun start() {
        if (isStarted) return
        backCameraId = findFlashCameraId()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        val stickyBattery = context.registerReceiver(systemReceiver, filter, Context.RECEIVER_EXPORTED)
        stickyBattery?.let { handleBatteryIntent(it) }

        syncCurrentRingerMode(showPopup = false)
        updateOrientationAutoHide()

        runCatching { cameraManager?.registerAvailabilityCallback(cameraCallback, handler) }
        runCatching { cameraManager?.registerTorchCallback(torchCallback, handler) }
        runCatching { audioManager?.registerAudioRecordingCallback(recordingCallback, handler) }

        IslandStateHub.toggleFlashlight = { toggleTorch() }
        IslandStateHub.toggleCallMute = {
            audioManager?.let { am ->
                val newMute = !am.isMicrophoneMute
                am.isMicrophoneMute = newMute
                IslandStateHub.updateRuntime { st ->
                    st.copy(activeCall = st.activeCall?.copy(isMuted = newMute))
                }
            }
        }
        IslandStateHub.toggleCallSpeaker = {
            audioManager?.let { am ->
                @Suppress("DEPRECATION")
                val newSpeaker = !am.isSpeakerphoneOn
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = newSpeaker
                IslandStateHub.updateRuntime { st ->
                    st.copy(activeCall = st.activeCall?.copy(isSpeaker = newSpeaker))
                }
            }
        }

        startNetworkTelemetry()
        isStarted = true
    }

    fun stop() {
        if (!isStarted) return
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        runCatching { audioManager?.unregisterAudioRecordingCallback(recordingCallback) }
        networkJob?.cancel()
        isStarted = false
    }

    private fun handleBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 280)
        val tempC = tempTenths / 10f
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)

        val plugLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val bm = context.getSystemService(BatteryManager::class.java)
        val currentMicroAmps = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val isFast = isCharging && (
            plugged == BatteryManager.BATTERY_PLUGGED_AC ||
                kotlin.math.abs(currentMicroAmps) >= 1_800_000 ||
                voltageMv >= 4450
            )
        val isLow = pct <= 15 && !isCharging
        if (pct > 20 || isCharging) lastLowBatteryAlerted = false

        val info = BatteryInfo(
            percentage = pct,
            isCharging = isCharging,
            isFastCharging = isFast,
            isLow = isLow,
            temperatureC = tempC,
            plugTypeLabel = plugLabel
        )
        IslandStateHub.updateRuntime { it.copy(battery = info) }

        if (lastChargingState == false && isCharging && IslandStateHub.config.value.batteryAlertsEnabled) {
            IslandStateHub.showTransientEvent(IslandEventType.CHARGING, 3600L)
            IslandStateHub.triggerEdgeLight(0xFF2EE57DL)
        }
        lastChargingState = isCharging
    }

    private fun handleRingerModeChanged() {
        syncCurrentRingerMode(showPopup = IslandStateHub.config.value.ringerAlertsEnabled)
    }

    private fun syncCurrentRingerMode(showPopup: Boolean) {
        val raw = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val state = when (raw) {
            AudioManager.RINGER_MODE_SILENT -> RingerModeState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerModeState.VIBRATE
            else -> RingerModeState.NORMAL
        }
        IslandStateHub.updateRuntime { it.copy(ringerMode = state) }
        if (showPopup && lastRingerMode != null && lastRingerMode != raw) {
            IslandStateHub.showTransientEvent(IslandEventType.RINGER_MODE, 2400L)
        }
        lastRingerMode = raw
    }

    @SuppressLint("MissingPermission")
    private fun handleBluetoothEvent(intent: Intent, connected: Boolean) {
        val device: BluetoothDevice? = intent.getParcelableExtra(
            BluetoothDevice.EXTRA_DEVICE,
            BluetoothDevice::class.java
        )
        val name = runCatching { device?.name }.getOrNull().orEmpty().ifBlank { "Bluetooth Audio" }
        val battery = if (device != null) readBluetoothBatteryLevel(device) else -1
        IslandStateHub.updateRuntime {
            it.copy(
                bluetooth = if (connected) {
                    BluetoothInfo(deviceName = name, connected = true, batteryPercent = battery)
                } else null
            )
        }
        if (connected && IslandStateHub.config.value.bluetoothAlertsEnabled) {
            IslandStateHub.showTransientEvent(IslandEventType.BLUETOOTH, 3600L)
            IslandStateHub.triggerEdgeLight(0xFF2B7CFFL)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleBluetoothBattery(intent: Intent) {
        val device: BluetoothDevice? = intent.getParcelableExtra(
            BluetoothDevice.EXTRA_DEVICE,
            BluetoothDevice::class.java
        )
        val level = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
        if (level in 0..100) {
            val name = runCatching { device?.name }.getOrNull()
                ?: IslandStateHub.runtime.value.bluetooth?.deviceName
                ?: "Bluetooth Audio"
            IslandStateHub.updateRuntime {
                it.copy(
                    bluetooth = BluetoothInfo(
                        deviceName = name,
                        connected = true,
                        batteryPercent = level
                    )
                )
            }
        }
    }

    private fun readBluetoothBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            (method.invoke(device) as? Int)?.takeIf { it in 0..100 } ?: -1
        }.getOrDefault(-1)
    }

    private fun findFlashCameraId(): String? {
        val cm = cameraManager ?: return null
        return runCatching {
            cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }

    fun toggleTorch() {
        val cm = cameraManager ?: return
        val id = backCameraId ?: findFlashCameraId() ?: return
        backCameraId = id
        val next = !IslandStateHub.runtime.value.flashlightOn
        runCatching {
            cm.setTorchMode(id, next)
            IslandStateHub.updateRuntime { it.copy(flashlightOn = next) }
        }
    }

    private fun updateOrientationAutoHide() {
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val shouldHide = isLandscape && IslandStateHub.config.value.autoHideLandscapeFullscreen
        IslandStateHub.updateRuntime { it.copy(isHiddenByFullscreen = shouldHide) }
    }

    private fun startNetworkTelemetry() {
        networkJob?.cancel()
        networkJob = scope.launch(Dispatchers.Default) {
            var prevRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
            var prevTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
            while (isActive) {
                delay(1500L)
                if (!IslandStateHub.config.value.networkSpeedEnabled) continue
                val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val dl = ((curRx - prevRx).coerceAtLeast(0L) / 1.5).toLong()
                val ul = ((curTx - prevTx).coerceAtLeast(0L) / 1.5).toLong()
                prevRx = curRx
                prevTx = curTx
                val hotspot = checkHotspotEnabled()
                IslandStateHub.updateRuntime {
                    it.copy(
                        network = NetworkTelemetry(
                            downloadBytesPerSec = dl,
                            uploadBytesPerSec = ul,
                            hotspotActive = hotspot
                        )
                    )
                }
            }
        }
    }

    private fun checkHotspotEnabled(): Boolean {
        val wm = wifiManager ?: return false
        return runCatching {
            val method = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            method.invoke(wm) as? Boolean ?: false
        }.getOrDefault(false)
    }

    companion object {
        fun formatSpeed(bytesPerSec: Long): String {
            return when {
                bytesPerSec >= 1_048_576L -> String.format("%.1fM", bytesPerSec / 1_048_576.0)
                bytesPerSec >= 1024L -> "${bytesPerSec / 1024L}K"
                else -> "${bytesPerSec}B"
            }
        }
    }
}
