package com.yourname.capsule.overlay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.palette.graphics.Palette
import com.yourname.capsule.service.CapsuleAccessibilityService
import com.yourname.capsule.service.CapsuleNotificationListener

object MediaBridge {
    private var controllers: List<MediaController> = emptyList()
    private val registeredCallbacks = HashMap<String, Pair<MediaController, MediaController.Callback>>()
    private var sessionManager: MediaSessionManager? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    var nowPlaying: MutableState<TrackInfo?> = mutableStateOf(null)
    var excludedApps: Set<String> = emptySet()

    data class TrackInfo(
        val pkg: String,
        val appName: String,
        val title: String,
        val artist: String,
        val playing: Boolean,
        val positionMs: Long,
        val durationMs: Long,
        val lastUpdateElapsedMs: Long = android.os.SystemClock.elapsedRealtime(),
        val speed: Float = 1f,
        val albumArt: Bitmap? = null,
        val appIcon: Bitmap? = null,
        val dominantColor: Int = 0xFF6750A4.toInt()
    ) {
        fun livePositionMs(): Long {
            if (!playing || durationMs <= 0L) return positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
            val delta = (android.os.SystemClock.elapsedRealtime() - lastUpdateElapsedMs) * speed
            return (positionMs + delta.toLong()).coerceIn(0L, durationMs)
        }
    }

    fun destroy() {
        sessionsListener?.let { l -> runCatching { sessionManager?.removeOnActiveSessionsChangedListener(l) } }
        sessionsListener = null
        registeredCallbacks.values.forEach { (ctrl, cb) ->
            runCatching { ctrl.unregisterCallback(cb) }
        }
        registeredCallbacks.clear()
        controllers = emptyList()
    }

    fun init(ctx: Context) {
        destroy()
        val appCtx = ctx.applicationContext
        val msm = appCtx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        sessionManager = msm
        val listenerComponent = ComponentName(appCtx, CapsuleNotificationListener::class.java)
        fun bindControllers(list: List<MediaController>?) {
            registeredCallbacks.values.forEach { (ctrl, cb) -> runCatching { ctrl.unregisterCallback(cb) } }
            registeredCallbacks.clear()
            controllers = (list ?: emptyList()).filterNot { excludedApps.contains(it.packageName) }
            controllers.forEach { c ->
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) { refresh(c) }
                    override fun onMetadataChanged(md: MediaMetadata?) { refresh(c) }
                    override fun onSessionDestroyed() {
                        if (nowPlaying.value?.pkg == c.packageName) nowPlaying.value = null
                    }
                }
                c.registerCallback(cb)
                registeredCallbacks[c.packageName] = c to cb
                refresh(c)
            }
            if (controllers.isEmpty()) nowPlaying.value = null
        }
        try {
            bindControllers(msm.getActiveSessions(listenerComponent))
            val l = MediaSessionManager.OnActiveSessionsChangedListener { list -> bindControllers(list) }
            sessionsListener = l
            msm.addOnActiveSessionsChangedListener(l, listenerComponent)
        } catch (_: SecurityException) {
        }
    }

    private fun refresh(c: MediaController) {
        if (excludedApps.contains(c.packageName)) return
        val md = c.metadata ?: return
        val st = c.playbackState
        val art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val dom = art?.let {
            runCatching { Palette.from(it).generate().getVibrantColor(0xFF6750A4.toInt()) }.getOrDefault(0xFF6750A4.toInt())
        } ?: 0xFF6750A4.toInt()
        val ctx = CapsuleAccessibilityService.instance ?: CapsuleNotificationListener.instance
        val appName = ctx?.let {
            runCatching { it.packageManager.getApplicationLabel(it.packageManager.getApplicationInfo(c.packageName, 0)).toString() }.getOrNull()
        } ?: c.packageName.substringAfterLast('.')
        val appIcon = ctx?.let {
            runCatching {
                val d = it.packageManager.getApplicationIcon(c.packageName)
                if (d is android.graphics.drawable.BitmapDrawable && d.bitmap != null) d.bitmap
                else {
                    val b = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
                    val cv = android.graphics.Canvas(b); d.setBounds(0, 0, 48, 48); d.draw(cv); b
                }
            }.getOrNull()
        }

        nowPlaying.value = TrackInfo(
            pkg = c.packageName,
            appName = appName,
            title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            playing = st?.state == PlaybackState.STATE_PLAYING,
            positionMs = st?.position ?: 0L,
            durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION),
            lastUpdateElapsedMs = st?.lastPositionUpdateTime?.takeIf { it > 0 } ?: android.os.SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed ?: 1f,
            albumArt = art,
            appIcon = appIcon,
            dominantColor = dom
        )
    }

    fun seekTo(ms: Long) {
        controllers.firstOrNull()?.transportControls?.seekTo(ms)
    }

    fun sendCommand(cmd: String) {
        val c = controllers.firstOrNull() ?: return
        val t = c.transportControls
        when (cmd) {
            "play_pause" -> if (nowPlaying.value?.playing == true) t.pause() else t.play()
            "next" -> t.skipToNext()
            "previous" -> t.skipToPrevious()
        }
    }

    fun launchApp(pkg: String) {
        val ctx = CapsuleAccessibilityService.instance ?: return
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun toggleTorch() {
        val ctx = CapsuleAccessibilityService.instance ?: return
        val cam = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = CapsuleOverlay.torchCameraId ?: cam.cameraIdList.firstOrNull {
            cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        val next = !CapsuleOverlay.torchOn.value
        runCatching { cam.setTorchMode(id, next) }.onSuccess {
            CapsuleOverlay.torchOn.value = next
        }
    }

    fun setTorchStrength(level: Int) {
        val ctx = CapsuleAccessibilityService.instance ?: return
        val cam = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = CapsuleOverlay.torchCameraId ?: cam.cameraIdList.firstOrNull {
            cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && level > 0) {
                cam.turnOnTorchWithStrengthLevel(id, level)
            } else {
                cam.setTorchMode(id, level > 0)
            }
        }
    }
}

object CapsuleNotificationListenerProxy {
    fun dismiss(key: String) {
        CapsuleNotificationListener.instance?.dismiss(key)
    }
}
