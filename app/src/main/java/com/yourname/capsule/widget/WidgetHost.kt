package com.yourname.capsule.widget

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.yourname.capsule.R
import com.yourname.capsule.overlay.CapsuleOverlay
import com.yourname.capsule.overlay.GestureConfig
import com.yourname.capsule.overlay.GestureRunner

object WidgetHost {
    const val HOST_ID = 4242
    var host: AppWidgetHost? = null
    lateinit var manager: AppWidgetManager

    fun init(ctx: Context) {
        if (host != null) return
        manager = AppWidgetManager.getInstance(ctx.applicationContext)
        host = AppWidgetHost(ctx.applicationContext, HOST_ID).also { it.startListening() }
    }

    fun createView(ctx: Context, appWidgetId: Int): AppWidgetHostView? {
        if (appWidgetId == -1) return null
        init(ctx)
        val info = manager.getAppWidgetInfo(appWidgetId) ?: return null
        return host?.createView(ctx, appWidgetId, info)?.apply {
            setAppWidget(appWidgetId, info)
        }
    }
}

class WidgetPickerActivity : Activity() {
    private var allocatedId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WidgetHost.init(this)
        allocatedId = WidgetHost.host?.allocateAppWidgetId() ?: -1
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, allocatedId)
        }
        try {
            startActivityForResult(pickIntent, 101)
        } catch (_: SecurityException) {
            if (allocatedId != -1) WidgetHost.host?.deleteAppWidgetId(allocatedId)
            android.widget.Toast.makeText(this, "Widget picker blocked (missing BIND_APPWIDGET permission)", android.widget.Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK) {
            val widgetId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, allocatedId) ?: allocatedId
            val info = WidgetHost.manager.getAppWidgetInfo(widgetId)
            if (requestCode == 101 && info?.configure != null) {
                val cfg = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                try {
                    startActivityForResult(cfg, 102)
                } catch (_: SecurityException) {
                    if (widgetId != -1) WidgetHost.host?.deleteAppWidgetId(widgetId)
                    android.widget.Toast.makeText(this, "Widget configuration blocked by system", android.widget.Toast.LENGTH_SHORT).show()
                    finish()
                }
            } else {
                CapsuleOverlay.boundWidgetId.value = widgetId
                finish()
            }
        } else {
            if (allocatedId != -1) WidgetHost.host?.deleteAppWidgetId(allocatedId)
            finish()
        }
    }
}

class GestureWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.getStringExtra("gesture")) {
            "TAP" -> GestureRunner.run(GestureConfig.onTap)
            "DOUBLE_TAP" -> GestureRunner.run(GestureConfig.onDoubleTap)
            "LONG_PRESS" -> GestureRunner.run(GestureConfig.onLongPress)
            "SWIPE_L" -> GestureRunner.run(GestureConfig.onSwipeLeft)
            "SWIPE_R" -> GestureRunner.run(GestureConfig.onSwipeRight)
        }
    }
}

abstract class BaseGestureWidgetProvider(private val gesture: String, private val label: String) : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val intent = Intent(context, GestureWidgetReceiver::class.java).apply {
                action = "com.yourname.capsule.WIDGET_GESTURE"
                putExtra("gesture", gesture)
            }
            val pi = PendingIntent.getBroadcast(context, gesture.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val rv = RemoteViews(context.packageName, R.layout.gesture_widget_layout).apply {
                setTextViewText(R.id.widget_label, label)
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            appWidgetManager.updateAppWidget(id, rv)
        }
    }
}

class TapWidgetProvider : BaseGestureWidgetProvider("TAP", "Tap")
class LongPressWidgetProvider : BaseGestureWidgetProvider("LONG_PRESS", "Hold")
class DoubleTapWidgetProvider : BaseGestureWidgetProvider("DOUBLE_TAP", "2x Tap")
class SwipeLeftWidgetProvider : BaseGestureWidgetProvider("SWIPE_L", "← Swipe")
class SwipeRightWidgetProvider : BaseGestureWidgetProvider("SWIPE_R", "Swipe →")
