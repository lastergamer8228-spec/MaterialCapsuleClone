package com.yourname.capsule.service

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

object ShizukuHelper {
    fun isAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean {
        if (!isAvailable()) return false
        return runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
    }

    fun requestPermission() {
        if (isAvailable() && !hasPermission()) {
            runCatching { Shizuku.requestPermission(1001) }
        }
    }

    fun applyStatusBarBlacklist(ctx: Context, hideClock: Boolean, hideNotif: Boolean, hideSystem: Boolean): Boolean {
        val items = buildList {
            if (hideClock) add("clock")
            if (hideNotif) add("notification")
            if (hideSystem) addAll(listOf("wifi", "mobile", "bluetooth", "battery", "airplane", "hotspot", "volume"))
        }
        val value = items.joinToString(",")
        return runCatching {
            Settings.Secure.putString(ctx.contentResolver, "icon_blacklist", value)
            true
        }.getOrElse {
            if (hasPermission()) {
                runCatching {
                    val cmd = if (value.isEmpty()) "settings delete secure icon_blacklist" else "settings put secure icon_blacklist $value"
                    val svc = IShizukuService.Stub.asInterface(Shizuku.getBinder())
                    svc?.newProcess(arrayOf("sh", "-c", cmd), null, null)?.waitFor() == 0
                }.getOrDefault(false)
            } else false
        }
    }
}
