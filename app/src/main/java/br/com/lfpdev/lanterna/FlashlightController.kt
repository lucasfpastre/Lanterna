package br.com.lfpdev.lanterna

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Log

/**
 * Centralizes camera flash discovery, torch state toggling, and widget synchronization.
 */
object FlashlightController {

    private const val TAG = "FlashlightController"

    @Volatile
    var isFlashOn: Boolean = false
        private set

    fun findFlashCameraId(cameraManager: CameraManager): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to query camera characteristics", e)
            null
        }
    }

    fun setTorchState(context: Context, enabled: Boolean): Boolean {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = findFlashCameraId(cameraManager) ?: return false
        return try {
            cameraManager.setTorchMode(cameraId, enabled)
            isFlashOn = enabled
            notifyWidgets(context)
            true
        } catch (e: CameraAccessException) {
            Log.e(TAG, "Failed to set torch mode", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Invalid camera ID for torch mode", e)
            false
        }
    }

    fun toggle(context: Context): Boolean {
        val targetState = !isFlashOn
        setTorchState(context, targetState)
        return isFlashOn
    }

    fun syncStateFromSystem(context: Context, enabled: Boolean) {
        if (isFlashOn != enabled) {
            isFlashOn = enabled
            notifyWidgets(context)
        }
    }

    fun notifyWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val widgetClasses = listOf(
            FlashlightWidget::class.java,
            FlashlightInvertedWidget::class.java
        )
        for (widgetClass in widgetClasses) {
            val componentName = ComponentName(context, widgetClass)
            val ids = appWidgetManager.getAppWidgetIds(componentName)
            if (ids.isNotEmpty()) {
                val updateIntent = Intent(context, widgetClass).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(updateIntent)
            }
        }
    }
}
