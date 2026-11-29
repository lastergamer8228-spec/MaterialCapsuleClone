package com.yourname.capsule.overlay

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import com.yourname.capsule.data.CardType

enum class GestureKind(val label: String) {
    NONE("None"),
    OPEN_SEARCH("App Search"),
    LAUNCH_CHATGPT("Open ChatGPT"),
    LOCK_SCREEN("Lock Screen"),
    SCREENSHOT("Take Screenshot"),
    SCROLL_TO_TOP("Fast Scroll to Top"),
    MEDIA_PLAY_PAUSE("Media Play / Pause"),
    MEDIA_NEXT("Media Next"),
    MEDIA_PREV("Media Previous"),
    TOGGLE_FLASHLIGHT("Toggle Flashlight"),
    OPEN_NOTIFICATIONS("Open Notifications"),
    OPEN_SHORTCUTS("Open Shortcuts"),
    OPEN_SLIDER("Open Slider"),
    OPEN_BARCODE("Open Barcode / QR"),
    SWITCH_MAIN_CARD("Switch Main Card"),
    TOGGLE_COMPACT("Toggle Compact Mode"),
    SETTINGS_BATTERY("Battery Screen"),
    SETTINGS_BLUETOOTH("Bluetooth Screen"),
    SETTINGS_DEVICE_INFO("Device Info Screen"),
    SETTINGS_DISPLAY("Display Screen"),
    SETTINGS_LOCATION("Location Screen"),
    SETTINGS_NETWORK("Network Screen"),
    SETTINGS_SECURITY("Security Screen"),
    SETTINGS_VOLUME("Volume Screen"),
    SETTINGS_WIFI("Wi-Fi Screen")
}

object GestureConfig {
    var onTap: GestureKind = GestureKind.OPEN_SEARCH
    var onDoubleTap: GestureKind = GestureKind.MEDIA_PLAY_PAUSE
    var onLongPress: GestureKind = GestureKind.LOCK_SCREEN
    var onSwipeLeft: GestureKind = GestureKind.MEDIA_NEXT
    var onSwipeRight: GestureKind = GestureKind.MEDIA_PREV

    // "If Active" Dynamic Card gestures
    var onActiveTap: GestureKind = GestureKind.OPEN_NOTIFICATIONS
    var onActiveDoubleTap: GestureKind = GestureKind.SWITCH_MAIN_CARD
    var onActiveLongPress: GestureKind = GestureKind.TOGGLE_COMPACT
    var onActiveSwipeLeft: GestureKind = GestureKind.MEDIA_NEXT
    var onActiveSwipeRight: GestureKind = GestureKind.MEDIA_PREV

    var swipeThresholdPx: Float = 80f
    var activeCardsSnapshot: List<CardType> = emptyList()
    var compactOverride: Boolean = false
    var onToggleCompact: (() -> Unit)? = null
    var onTriggerRipple: (() -> Unit)? = null
}

fun Modifier.capsuleGestures(isActiveCard: Boolean = false): Modifier = pointerInput(isActiveCard) {
    detectTapGestures(
        onTap = {
            GestureConfig.onTriggerRipple?.invoke()
            GestureRunner.run(if (isActiveCard) GestureConfig.onActiveTap else GestureConfig.onTap)
        },
        onDoubleTap = {
            GestureConfig.onTriggerRipple?.invoke()
            GestureRunner.run(if (isActiveCard) GestureConfig.onActiveDoubleTap else GestureConfig.onDoubleTap)
        },
        onLongPress = {
            GestureConfig.onTriggerRipple?.invoke()
            GestureRunner.run(if (isActiveCard) GestureConfig.onActiveLongPress else GestureConfig.onLongPress)
        }
    )
}.pointerInput(isActiveCard) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        var totalX = 0f
        var triggered = false
        awaitFirstDown(requireUnconsumed = false)
        val thresh = GestureConfig.swipeThresholdPx.coerceIn(30f, 200f)
        var pressed: Boolean
        do {
            val e = awaitPointerEvent()
            totalX += e.changes.first().positionChange().x
            if (kotlin.math.abs(totalX) > touchSlop) {
                e.changes.forEach { it.consume() }
            }
            if (!triggered && kotlin.math.abs(totalX) >= thresh) {
                triggered = true
                GestureConfig.onTriggerRipple?.invoke()
                if (totalX < 0f) {
                    GestureRunner.run(if (isActiveCard) GestureConfig.onActiveSwipeLeft else GestureConfig.onSwipeLeft)
                } else {
                    GestureRunner.run(if (isActiveCard) GestureConfig.onActiveSwipeRight else GestureConfig.onSwipeRight)
                }
            }
            pressed = e.changes.any { it.pressed }
        } while (pressed)
    }
}

object GestureRunner {
    fun run(kind: GestureKind) {
        when (kind) {
            GestureKind.NONE -> {}
            GestureKind.LOCK_SCREEN -> CapsuleOverlay.systemAction(SystemAction.LOCK)
            GestureKind.SCREENSHOT -> CapsuleOverlay.systemAction(SystemAction.SCREENSHOT)
            GestureKind.SCROLL_TO_TOP -> CapsuleOverlay.systemAction(SystemAction.SCROLL_TO_TOP)
            GestureKind.MEDIA_PLAY_PAUSE -> MediaBridge.sendCommand("play_pause")
            GestureKind.MEDIA_NEXT -> MediaBridge.sendCommand("next")
            GestureKind.MEDIA_PREV -> MediaBridge.sendCommand("previous")
            GestureKind.OPEN_SEARCH -> CapsuleOverlay.expandedCard.value = CardType.SEARCH
            GestureKind.LAUNCH_CHATGPT -> MediaBridge.launchApp("com.openai.chatgpt")
            GestureKind.TOGGLE_FLASHLIGHT -> MediaBridge.toggleTorch()
            GestureKind.OPEN_NOTIFICATIONS -> CapsuleOverlay.expandedCard.value = CardType.NOTIFICATIONS
            GestureKind.OPEN_SHORTCUTS -> CapsuleOverlay.expandedCard.value = CardType.SHORTCUTS
            GestureKind.OPEN_SLIDER -> CapsuleOverlay.expandedCard.value = CardType.SLIDER
            GestureKind.OPEN_BARCODE -> CapsuleOverlay.expandedCard.value = CardType.BARCODE
            GestureKind.SWITCH_MAIN_CARD -> {
                val list = GestureConfig.activeCardsSnapshot
                if (list.size > 1) {
                    val cur = CapsuleOverlay.activeCardOverride.value ?: list.first()
                    val idx = list.indexOf(cur)
                    CapsuleOverlay.activeCardOverride.value = list[(idx + 1) % list.size]
                }
            }
            GestureKind.TOGGLE_COMPACT -> GestureConfig.onToggleCompact?.invoke()
            GestureKind.SETTINGS_BATTERY -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_BATTERY)
            GestureKind.SETTINGS_BLUETOOTH -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_BLUETOOTH)
            GestureKind.SETTINGS_DEVICE_INFO -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_DEVICE_INFO)
            GestureKind.SETTINGS_DISPLAY -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_DISPLAY)
            GestureKind.SETTINGS_LOCATION -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_LOCATION)
            GestureKind.SETTINGS_NETWORK -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_NETWORK)
            GestureKind.SETTINGS_SECURITY -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_SECURITY)
            GestureKind.SETTINGS_VOLUME -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_VOLUME)
            GestureKind.SETTINGS_WIFI -> CapsuleOverlay.systemAction(SystemAction.SETTINGS_WIFI)
        }
    }
}
