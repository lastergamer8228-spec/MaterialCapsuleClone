package com.yourname.capsule.service

import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import com.yourname.capsule.data.SettingsStore
import com.yourname.capsule.overlay.CapsuleOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SystemEventsReceiver : Service() {
    private lateinit var receiver: BroadcastReceiver
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var disabledEvents: Set<String> = emptySet()
    private var lastDarkMode: Boolean? = null
    private var lastRinger: Int? = null
    private var lastRot: Int? = null
    private var lastBrightMode: Int? = null
    private var lastLowWarned = false
    private var activeWifiNetwork: Network? = null
    private var lastWifiConnected: Boolean? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var camMgr: CameraManager? = null
    private var connMgr: ConnectivityManager? = null

    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (enabled || CapsuleOverlay.torchCameraId == null || CapsuleOverlay.torchCameraId == cameraId) {
                CapsuleOverlay.torchOn.value = enabled
                CapsuleOverlay.torchCameraId = cameraId
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val max = camMgr?.getCameraCharacteristics(cameraId)
                        ?.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
                    CapsuleOverlay.torchMaxStrength.intValue = max
                }
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (CapsuleOverlay.torchCameraId == null || CapsuleOverlay.torchCameraId == cameraId) {
                CapsuleOverlay.torchOn.value = false
            }
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (CapsuleOverlay.torchCameraId == null || CapsuleOverlay.torchCameraId == cameraId) {
                CapsuleOverlay.torchStrength.intValue = newStrengthLevel
            }
        }
    }

    private val netCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val caps = connMgr?.getNetworkCapabilities(network) ?: return
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                emit("VPN_ON", "🔒 VPN connected")
            } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                activeWifiNetwork = network
                if (lastWifiConnected != true) {
                    lastWifiConnected = true
                    emit("WIFI_CONNECTED", "📶 Wi-Fi connected")
                }
            }
        }

        override fun onLost(network: Network) {
            if (network == activeWifiNetwork) {
                activeWifiNetwork = null
                if (lastWifiConnected != false) {
                    lastWifiConnected = false
                    emit("WIFI_DISCONNECTED", "📶 Wi-Fi disconnected")
                }
            }
        }
    }

    private val settingsObs = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            val rot = runCatching { Settings.System.getInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION) }.getOrNull()
            if (rot != null && lastRot != null && rot != lastRot) {
                emit("AUTO_ROTATE", if (rot == 1) "🔄 Auto-rotate on" else "🔒 Rotation locked")
            }
            lastRot = rot

            val bm = runCatching { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) }.getOrNull()
            if (bm != null && lastBrightMode != null && bm != lastBrightMode) {
                emit("ADAPTIVE_BRIGHTNESS", if (bm == 1) "☀️ Adaptive brightness on" else "☀️ Manual brightness")
            }
            lastBrightMode = bm
        }
    }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            SettingsStore(this@SystemEventsReceiver).settings.collect { disabledEvents = it.disabledEvents }
        }
        camMgr = getSystemService(CAMERA_SERVICE) as? CameraManager
        connMgr = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager

        receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) {
                when (i.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                        val pct = (lvl * 100) / scale
                        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                        val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) / 10f
                        val isChg = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL || plugged > 0
                        val kind = when (plugged) {
                            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charging"
                            BatteryManager.BATTERY_PLUGGED_USB -> "USB Charging"
                            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Charging"
                            else -> if (st == BatteryManager.BATTERY_STATUS_FULL) "Charged" else "Charging"
                        }
                        CapsuleOverlay.charging.value = isChg
                        CapsuleOverlay.chargePercent.intValue = pct
                        CapsuleOverlay.chargeType.value = kind
                        CapsuleOverlay.chargeTempC.floatValue = temp
                        if (!isChg && pct <= 5 && !lastLowWarned) {
                            lastLowWarned = true
                            emit("LOW_BATTERY", "🔋 Low battery ($pct%)")
                        } else if (pct > 5) lastLowWarned = false
                    }
                    Intent.ACTION_POWER_CONNECTED -> emit("CHARGING_STARTED", "⚡ ${CapsuleOverlay.chargeType.value} • ${CapsuleOverlay.chargePercent.intValue}%")
                    Intent.ACTION_POWER_DISCONNECTED -> emit("CHARGING_STOPPED", "🔌 Charging stopped")
                    WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                        val state = i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1)
                        if (state == WifiManager.WIFI_STATE_DISABLED) {
                            activeWifiNetwork = null
                            if (!isInitialStickyBroadcast && lastWifiConnected != false) {
                                lastWifiConnected = false
                                emit("WIFI_DISCONNECTED", "📶 Wi-Fi disconnected")
                            } else {
                                lastWifiConnected = false
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val st = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)
                        if (st == BluetoothAdapter.STATE_ON) emit("BLUETOOTH_ON", "🔵 Bluetooth on")
                        else if (st == BluetoothAdapter.STATE_OFF) emit("BLUETOOTH_OFF", "🔵 Bluetooth off")
                    }
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        val dev = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        else @Suppress("DEPRECATION") i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        val name = runCatching { dev?.name }.getOrNull() ?: "Headphones"
                        val bat = runCatching {
                            val m = dev?.javaClass?.getMethod("getBatteryLevel")
                            (m?.invoke(dev) as? Int)?.takeIf { it in 0..100 }
                        }.getOrNull()
                        emit("HEADPHONES_CONNECTED", if (bat != null) "🎧 $name ($bat%)" else "🎧 $name connected")
                    }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> emit("HEADPHONES_DISCONNECTED", "🎧 Headphones disconnected")
                    AudioManager.ACTION_HEADSET_PLUG -> {
                        val on = i.getIntExtra("state", 0) == 1
                        emit(if (on) "HEADPHONES_CONNECTED" else "HEADPHONES_DISCONNECTED", if (on) "🎧 Headphones connected" else "🎧 Headphones disconnected")
                    }
                    Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                        val on = i.getBooleanExtra("state", false)
                        emit(if (on) "AIRPLANE_ON" else "AIRPLANE_OFF", if (on) "✈️ Airplane mode on" else "✈️ Airplane mode off")
                    }
                    AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                        val m = i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                        if (lastRinger != null && m != lastRinger) {
                            val txt = when (m) {
                                AudioManager.RINGER_MODE_SILENT -> "🔇 Silent mode"
                                AudioManager.RINGER_MODE_VIBRATE -> "📳 Vibrate mode"
                                else -> "🔔 Ring mode"
                            }
                            emit("SOUND_MODE", txt)
                        }
                        lastRinger = m
                    }
                    NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                        val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
                        val dnd = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                        emit("DND_MODE", if (dnd) "🌙 Do Not Disturb on" else "☀️ Do Not Disturb off")
                    }
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        val pm = getSystemService(POWER_SERVICE) as? PowerManager
                        emit("BATTERY_SAVER", if (pm?.isPowerSaveMode == true) "🔋 Battery Saver on" else "🔋 Battery Saver off")
                    }
                    LocationManager.MODE_CHANGED_ACTION -> {
                        val lm = getSystemService(LOCATION_SERVICE) as? LocationManager
                        emit("LOCATION_MODE", if (lm?.isLocationEnabled == true) "📍 Location on" else "📍 Location off")
                    }
                    UsbManager.ACTION_USB_DEVICE_ATTACHED -> emit("USB_DEVICE", "🔌 USB mounted")
                    UsbManager.ACTION_USB_DEVICE_DETACHED -> emit("USB_DEVICE", "🔌 USB ejected")
                    Intent.ACTION_USER_PRESENT -> emit("DEVICE_UNLOCK", "🔓 Welcome")
                    Intent.ACTION_CONFIGURATION_CHANGED -> {
                        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                        if (lastDarkMode != null && lastDarkMode != night) {
                            emit("DARK_THEME", if (night) "🌙 Dark theme" else "☀️ Light theme")
                        }
                        lastDarkMode = night
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(LocationManager.MODE_CHANGED_ACTION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        runCatching { camMgr?.registerTorchCallback(torchCb, mainHandler) }
        runCatching { connMgr?.registerDefaultNetworkCallback(netCb) }
        runCatching {
            contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION), false, settingsObs)
            contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE), false, settingsObs)
        }
    }

    private fun emit(key: String, msg: String) {
        if (!disabledEvents.contains(key)) CapsuleOverlay.showMiniEvent(msg)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int) = START_STICKY
    override fun onBind(p: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { unregisterReceiver(receiver) }
        runCatching { camMgr?.unregisterTorchCallback(torchCb) }
        runCatching { connMgr?.unregisterNetworkCallback(netCb) }
        runCatching { contentResolver.unregisterContentObserver(settingsObs) }
        scope.cancel()
        super.onDestroy()
    }
}
