package com.yourname.capsule.service

import android.app.KeyguardManager
import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.palette.graphics.Palette
import com.yourname.capsule.data.CapsuleDatabase
import com.yourname.capsule.data.CardType
import com.yourname.capsule.data.SettingsStore
import com.yourname.capsule.overlay.CallActions
import com.yourname.capsule.overlay.CapsuleOverlay
import com.yourname.capsule.overlay.ClockTimerActions
import com.yourname.capsule.overlay.NotificationEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CapsuleNotificationListener : NotificationListenerService() {
    companion object { @Volatile var instance: CapsuleNotificationListener? = null }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var cachedSettings: com.yourname.capsule.data.CapsuleSettings? = null

    override fun onListenerConnected() {
        instance = this
        // Clear any disabled notification effects hint so Glyph lights, sound & vibration work normally
        runCatching { requestListenerHints(0) }
        scope.launch {
            SettingsStore(this@CapsuleNotificationListener).settings.collect { cachedSettings = it }
        }
    }
    override fun onListenerDisconnected() {
        instance = null
        runCatching {
            requestRebind(android.content.ComponentName(this, CapsuleNotificationListener::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.packageName == "android" ||
            sbn.packageName == "com.android.systemui" || sbn.packageName == "com.google.android.gms"
        ) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val extras = n.extras ?: return
        var title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: ""
        var text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: ""
        if (text.isBlank()) {
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (!lines.isNullOrEmpty()) {
                text = lines.lastOrNull()?.toString().orEmpty()
            }
        }
        if (text.isBlank()) {
            @Suppress("DEPRECATION")
            val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val lastBundle = msgs?.lastOrNull() as? android.os.Bundle
            if (lastBundle != null) {
                text = lastBundle.getCharSequence("text")?.toString().orEmpty()
                if (title.isBlank()) {
                    title = lastBundle.getCharSequence("sender")?.toString().orEmpty()
                }
            }
        }

        if (n.category == Notification.CATEGORY_CALL) {
            val actions = n.actions ?: emptyArray()
            @Suppress("DEPRECATION")
            val extraAnswer = extras.getParcelable<android.app.PendingIntent>("android.answerIntent")
            @Suppress("DEPRECATION")
            val extraDecline = extras.getParcelable<android.app.PendingIntent>("android.declineIntent")
            @Suppress("DEPRECATION")
            val extraHangup = extras.getParcelable<android.app.PendingIntent>("android.hangUpIntent")

            val answer = extraAnswer ?: actions.firstOrNull {
                val t = it.title?.toString().orEmpty()
                t.contains("answer", true) || t.contains("accept", true) || t.contains("pick", true) || t.contains("receive", true)
            }?.actionIntent
            val decline = extraDecline ?: actions.firstOrNull {
                val t = it.title?.toString().orEmpty()
                t.contains("decline", true) || t.contains("reject", true) || t.contains("dismiss", true)
            }?.actionIntent
            val hangup = extraHangup ?: actions.firstOrNull {
                val t = it.title?.toString().orEmpty()
                t.contains("hang", true) || t.contains("end", true)
            }?.actionIntent
            val isOutgoing = text.contains("dialing", true) || text.contains("outgoing", true) ||
                (answer == null && (text.contains("calling", true) || text.contains("ongoing", true)))
            val isIncoming = !isOutgoing && (answer != null || text.contains("incoming", true))
            val large = n.getLargeIcon()
            val callerName = title.ifBlank { CapsuleOverlay.incomingNumber.ifBlank { "Incoming Call" } }
            val sub = text.ifBlank { if (isIncoming) "Incoming call" else "Ongoing call" }
            scope.launch {
                val avBmp = runCatching {
                    large?.loadDrawable(this@CapsuleNotificationListener)?.let { d ->
                        if (d is BitmapDrawable && d.bitmap != null) d.bitmap
                        else {
                            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                            val c = Canvas(b); d.setBounds(0, 0, 96, 96); d.draw(c); b
                        }
                    }
                }.getOrNull()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    CapsuleOverlay.callEvent.value = CallActions(
                        key = sbn.key,
                        caller = callerName,
                        subtitle = sub,
                        isIncoming = isIncoming,
                        avatar = avBmp,
                        answerIntent = answer,
                        declineIntent = decline,
                        hangupIntent = hangup
                    )
                    CapsuleOverlay.phoneRinging.value = isIncoming
                    CapsuleOverlay.showCallPopup.value = isIncoming
                }
            }
            return
        }

        // Google Clock Timer / Stopwatch sync
        if (sbn.packageName.contains("deskclock") || n.category == Notification.CATEGORY_ALARM) {
            val actions = n.actions ?: emptyArray()
            val addMin = actions.firstOrNull { it.title?.toString()?.contains("1", true) == true }?.actionIntent
            val toggle = actions.firstOrNull {
                val t = it.title?.toString().orEmpty()
                t.contains("pause", true) || t.contains("resume", true) || t.contains("stop", true)
            }?.actionIntent
            if (title.isNotBlank() || text.isNotBlank()) {
                CapsuleOverlay.clockTimerEvent.value = ClockTimerActions(
                    key = sbn.key,
                    label = title.ifBlank { "Timer" },
                    timeText = text.ifBlank { "Running" },
                    addMinuteIntent = addMin,
                    toggleIntent = toggle
                )
                return
            }
        }

        if (sbn.isOngoing) {
            val maxProg = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
            val progress = extras.getInt(Notification.EXTRA_PROGRESS, -1)
            val indet = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
            if (maxProg > 0 && progress in 0..maxProg && !indet) {
                val pct = (progress * 100) / maxProg
                CapsuleOverlay.pushProgress(sbn.packageName, title, pct, sbn.key)
            } else if (CapsuleOverlay.progressInfo.value?.key == sbn.key) {
                CapsuleOverlay.progressInfo.value = null
            }
            return
        }

        if (title.isBlank() && text.isBlank()) return
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val replyAct = n.actions?.firstOrNull { !it.remoteInputs.isNullOrEmpty() }
        val seenAct = n.actions?.firstOrNull {
            val t = it.title?.toString().orEmpty()
            t.contains("read", true) || t.contains("seen", true) || t.contains("mark", true)
        }
        val largeIcon = n.getLargeIcon()
        @Suppress("DEPRECATION")
        val bigPicBmp = runCatching { extras.getParcelable<Bitmap>(Notification.EXTRA_PICTURE) }.getOrNull()
        val pkg = sbn.packageName
        val key = sbn.key
        val postTime = sbn.postTime
        val contentIntent = n.contentIntent

        scope.launch {
            val dao = CapsuleDatabase.get(this@CapsuleNotificationListener).cardDao()
            val disabled = runCatching { dao.disabledNotifApps() }.getOrDefault(emptyList())
            if (disabled.none { it.packageName == pkg }) {
                val cfg = cachedSettings ?: runCatching { SettingsStore(this@CapsuleNotificationListener).settings.first() }.getOrNull()
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (km?.isKeyguardLocked == true && cfg?.notifShowOnLockScreen == false) {
                    return@launch
                }
                val avatarBmp = runCatching {
                    largeIcon?.loadDrawable(this@CapsuleNotificationListener)?.let { d ->
                        if (d is BitmapDrawable && d.bitmap != null) d.bitmap
                        else {
                            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                            val c = Canvas(b); d.setBounds(0, 0, 96, 96); d.draw(c); b
                        }
                    }
                }.getOrNull()
                val iconBmp = runCatching {
                    val d = packageManager.getApplicationIcon(pkg)
                    if (d is BitmapDrawable && d.bitmap != null) d.bitmap
                    else {
                        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                        val c = Canvas(b); d.setBounds(0, 0, 96, 96); d.draw(c); b
                    }
                }.getOrNull()
                val accent = (avatarBmp ?: iconBmp)?.let {
                    runCatching { Palette.from(it).generate().getVibrantColor(0xFFD0BCFF.toInt()) }.getOrDefault(0xFFD0BCFF.toInt())
                } ?: 0xFFD0BCFF.toInt()

                val event = NotificationEvent(
                    pkg = pkg,
                    title = title,
                    text = text,
                    bigText = bigText,
                    key = key,
                    time = postTime,
                    appIcon = iconBmp,
                    avatarBitmap = avatarBmp,
                    bigPicture = bigPicBmp,
                    accentColor = accent,
                    contentIntent = contentIntent,
                    replyIntent = replyAct?.actionIntent,
                    seenIntent = seenAct?.actionIntent,
                    remoteInput = replyAct?.remoteInputs?.firstOrNull()
                )
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    CapsuleOverlay.pushNotification(event)
                    if (cfg?.notifOpenInstantly == true) {
                        CapsuleOverlay.expandedCard.value = CardType.NOTIFICATIONS
                    } else {
                        CapsuleOverlay.activeNotifPopup.value = event
                    }
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (CapsuleOverlay.callEvent.value?.key == sbn.key) {
            CapsuleOverlay.callEvent.value = null
            CapsuleOverlay.phoneRinging.value = false
            CapsuleOverlay.showCallPopup.value = false
        }
        if (CapsuleOverlay.clockTimerEvent.value?.key == sbn.key) {
            CapsuleOverlay.clockTimerEvent.value = null
        }
        if (CapsuleOverlay.progressInfo.value?.key == sbn.key) {
            CapsuleOverlay.progressInfo.value = null
        }
        CapsuleOverlay.notifications.removeAll { it.key == sbn.key }
    }

    fun dismiss(key: String) = try { cancelNotification(key) } catch (_: Exception) {}
}
