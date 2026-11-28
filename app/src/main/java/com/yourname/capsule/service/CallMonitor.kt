package com.yourname.capsule.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.yourname.capsule.overlay.CapsuleOverlay

object CallMonitor {
    private var telephonyManager: TelephonyManager? = null
    private var callback: TelephonyCallback? = null

    fun register() {
        val svc = CapsuleAccessibilityService.instance ?: return
        unregister()
        if (ContextCompat.checkSelfPermission(svc, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        val tm = svc.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        telephonyManager = tm
        val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                when (state) {
                    TelephonyManager.CALL_STATE_RINGING -> {
                        CapsuleOverlay.phoneRinging.value = true
                        CapsuleOverlay.showCallPopup.value = true
                    }
                    TelephonyManager.CALL_STATE_OFFHOOK -> {
                        CapsuleOverlay.phoneRinging.value = false
                        CapsuleOverlay.showCallPopup.value = false
                    }
                    TelephonyManager.CALL_STATE_IDLE -> {
                        CapsuleOverlay.phoneRinging.value = false
                        CapsuleOverlay.showCallPopup.value = false
                        CapsuleOverlay.callEvent.value = null
                    }
                }
            }
        }
        runCatching {
            tm.registerTelephonyCallback(svc.mainExecutor, cb)
            callback = cb
        }
    }

    fun unregister() {
        val cb = callback ?: return
        runCatching { telephonyManager?.unregisterTelephonyCallback(cb) }
        callback = null
    }
}
