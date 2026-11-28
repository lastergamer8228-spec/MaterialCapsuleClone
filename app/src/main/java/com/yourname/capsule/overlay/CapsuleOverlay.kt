package com.yourname.capsule.overlay

import android.accessibilityservice.AccessibilityService
import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.yourname.capsule.data.CardType

object CapsuleOverlay {
    private var view: ComposeView? = null
    private var service: AccessibilityService? = null

    val activeCards = mutableStateListOf<CardType>()
    var expandedCard = mutableStateOf<CardType?>(null)
    val notifications = mutableStateListOf<NotificationEvent>()
    var progressInfo = mutableStateOf<ProgressEvent?>(null)
    var charging = mutableStateOf(false)
    var chargePercent = mutableIntStateOf(100)
    var chargeType = mutableStateOf("Charging")
    var chargeTempC = mutableFloatStateOf(30f)

    var torchOn = mutableStateOf(false)
    var torchCameraId: String? = null
    var torchStrength = mutableIntStateOf(1)
    var torchMaxStrength = mutableIntStateOf(1)

    var phoneRinging = mutableStateOf(false)
    var showCallPopup = mutableStateOf(false)
    var incomingNumber: String = ""
    var callEvent = mutableStateOf<CallActions?>(null)
    var clockTimerEvent = mutableStateOf<ClockTimerActions?>(null)

    private fun sendCallIntent(ctx: android.content.Context, pi: PendingIntent) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                val opts = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                pi.send(ctx, 0, null, null, null, null, opts.toBundle())
            } else {
                pi.send()
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun answerCall(ctx: android.content.Context) {
        val pi = callEvent.value?.answerIntent
        if (pi != null) {
            sendCallIntent(ctx, pi)
        } else {
            val tm = ctx.getSystemService(android.content.Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
            @Suppress("DEPRECATION")
            runCatching { tm?.acceptRingingCall() }
        }
        showCallPopup.value = false
        phoneRinging.value = false
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun rejectCall(ctx: android.content.Context) {
        val c = callEvent.value
        val pi = c?.declineIntent ?: c?.hangupIntent
        if (pi != null) {
            sendCallIntent(ctx, pi)
        } else {
            val tm = ctx.getSystemService(android.content.Context.TELECOM_SERVICE) as? android.telecom.TelecomManager
            @Suppress("DEPRECATION")
            runCatching { tm?.endCall() }
        }
        showCallPopup.value = false
        phoneRinging.value = false
        callEvent.value = null
    }

    var miniEvent = mutableStateOf<String?>(null)
    var miniEventSeq = mutableIntStateOf(0)
    var activeNotifPopup = mutableStateOf<NotificationEvent?>(null)
    var isCalibrating = mutableStateOf(false)
    var boundWidgetId = mutableIntStateOf(-1)
    var scannedBarcode = mutableStateOf("")
    var activeCardOverride = mutableStateOf<CardType?>(null)
    private var lastBlur = false
    private var lastFocusable = false

    fun setFocusable(focusable: Boolean) {
        val v = view ?: return
        val s = service ?: return
        if (lastFocusable == focusable) return
        lastFocusable = focusable
        val wm = s.getSystemService(WindowManager::class.java) ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        if (focusable) {
            lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        } else {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        runCatching { wm.updateViewLayout(v, lp) }
    }

    fun setBlurBehind(enabled: Boolean) {
        val v = view ?: return
        val s = service ?: return
        if (lastBlur == enabled) return
        lastBlur = enabled
        val wm = s.getSystemService(WindowManager::class.java) ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            if (enabled) {
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                lp.blurBehindRadius = 45
            } else {
                lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                lp.blurBehindRadius = 0
            }
            runCatching { wm.updateViewLayout(v, lp) }
        }
    }

    fun showMiniEvent(msg: String) {
        miniEvent.value = msg
        miniEventSeq.intValue += 1
    }

    fun attach(s: AccessibilityService) {
        if (view != null) detach()
        lastBlur = false
        lastFocusable = false
        service = s
        val wm = s.getSystemService(WindowManager::class.java)
        val maxHz = runCatching {
            val disp = if (android.os.Build.VERSION.SDK_INT >= 30) s.display else @Suppress("DEPRECATION") wm.defaultDisplay
            disp?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 120f
        }.getOrDefault(120f)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            preferredRefreshRate = maxHz
        }
        view = ComposeView(s).apply {
            (s as? LifecycleOwner)?.let { setViewTreeLifecycleOwner(it) }
            (s as? ViewModelStoreOwner)?.let { setViewTreeViewModelStoreOwner(it) }
            (s as? SavedStateRegistryOwner)?.let { setViewTreeSavedStateRegistryOwner(it) }
            setContent { CapsuleRoot() }
        }
        wm.addView(view, p)
    }

    fun detach() {
        view?.let { v -> (v.parent as? WindowManager)?.removeView(v) }
        view = null
    }

    fun pushNotification(e: NotificationEvent) {
        notifications.removeAll { it.key == e.key }
        notifications.add(0, e)
        if (notifications.size > 20) notifications.removeAt(notifications.size - 1)
    }

    fun pushProgress(pkg: String, title: String, pct: Int, key: String = "") {
        progressInfo.value = ProgressEvent(pkg, title, pct, key)
    }

    fun systemAction(a: SystemAction) = service?.let {
        (it as? com.yourname.capsule.service.CapsuleAccessibilityService)?.performAction(a)
    }
}

data class NotificationEvent(
    val pkg: String,
    val title: String,
    val text: String,
    val bigText: String = "",
    val key: String,
    val time: Long,
    val appIcon: Bitmap? = null,
    val avatarBitmap: Bitmap? = null,
    val bigPicture: Bitmap? = null,
    val accentColor: Int = 0xFFD0BCFF.toInt(),
    val contentIntent: PendingIntent? = null,
    val replyIntent: PendingIntent? = null,
    val seenIntent: PendingIntent? = null,
    val remoteInput: RemoteInput? = null
)

data class CallActions(
    val key: String,
    val caller: String,
    val subtitle: String = "Incoming call",
    val isIncoming: Boolean = true,
    val avatar: Bitmap? = null,
    val answerIntent: PendingIntent? = null,
    val declineIntent: PendingIntent? = null,
    val hangupIntent: PendingIntent? = null
)

data class ClockTimerActions(
    val key: String,
    val label: String,
    val timeText: String,
    val addMinuteIntent: PendingIntent? = null,
    val toggleIntent: PendingIntent? = null
)

data class ProgressEvent(val pkg: String, val title: String, val pct: Int, val key: String = "")

enum class SystemAction {
    LOCK, SCREENSHOT, NOTIFICATIONS, BACK, HOME, QUICK_SETTINGS, SCROLL_TO_TOP,
    SETTINGS_BATTERY, SETTINGS_BLUETOOTH, SETTINGS_DEVICE_INFO, SETTINGS_DISPLAY,
    SETTINGS_LOCATION, SETTINGS_NETWORK, SETTINGS_SECURITY, SETTINGS_VOLUME, SETTINGS_WIFI
}
