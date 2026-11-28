package com.yourname.capsule.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.yourname.capsule.overlay.CapsuleOverlay
import com.yourname.capsule.overlay.MediaBridge
import com.yourname.capsule.overlay.SystemAction

class CapsuleAccessibilityService : AccessibilityService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    companion object { @Volatile var instance: CapsuleAccessibilityService? = null }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        CapsuleOverlay.attach(this)
        MediaBridge.init(this)
        CallMonitor.register()
        runCatching { startService(Intent(this, SystemEventsReceiver::class.java)) }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        MediaBridge.destroy()
        CallMonitor.unregister()
        CapsuleOverlay.detach()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        return super.onUnbind(intent)
    }

    fun performAction(action: SystemAction) {
        when (action) {
            SystemAction.LOCK -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            SystemAction.SCREENSHOT -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            SystemAction.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            SystemAction.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            SystemAction.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            SystemAction.QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            SystemAction.SCROLL_TO_TOP -> {
                val dm = resources.displayMetrics
                val p = Path().apply {
                    moveTo(dm.widthPixels / 2f, dm.heightPixels * 0.25f)
                    lineTo(dm.widthPixels / 2f, dm.heightPixels * 0.85f)
                }
                dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, 120)).build(), null, null)
            }
            SystemAction.SETTINGS_BATTERY -> openSettings(Intent.ACTION_POWER_USAGE_SUMMARY)
            SystemAction.SETTINGS_BLUETOOTH -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            SystemAction.SETTINGS_DEVICE_INFO -> openSettings(Settings.ACTION_DEVICE_INFO_SETTINGS)
            SystemAction.SETTINGS_DISPLAY -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)
            SystemAction.SETTINGS_LOCATION -> openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            SystemAction.SETTINGS_NETWORK -> openSettings(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            SystemAction.SETTINGS_SECURITY -> openSettings(Settings.ACTION_SECURITY_SETTINGS)
            SystemAction.SETTINGS_VOLUME -> openSettings(Settings.Panel.ACTION_VOLUME)
            SystemAction.SETTINGS_WIFI -> openSettings(Settings.Panel.ACTION_WIFI)
        }
    }

    private fun openSettings(action: String) {
        runCatching { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
