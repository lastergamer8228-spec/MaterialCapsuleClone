package com.yourname.capsule.service

import android.content.Context
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import com.yourname.capsule.overlay.CapsuleOverlay

object CallMonitor {
    @Suppress("DEPRECATION")
    fun register() {
        val svc = CapsuleAccessibilityService.instance ?: return
        val tm = svc.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        runCatching {
            tm.listen(object : PhoneStateListener() {
                override fun onCallStateChanged(state: Int, num: String?) {
                    when (state) {
                        TelephonyManager.CALL_STATE_RINGING -> {
                            CapsuleOverlay.phoneRinging.value = true
                            CapsuleOverlay.showCallPopup.value = true
                            CapsuleOverlay.incomingNumber = num ?: ""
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
            }, PhoneStateListener.LISTEN_CALL_STATE)
        }
    }
}
