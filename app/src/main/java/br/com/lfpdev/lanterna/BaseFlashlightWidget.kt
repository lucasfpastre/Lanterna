package br.com.lfpdev.lanterna

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Shared AppWidgetProvider implementation for flashlight home-screen widgets.
 */
abstract class BaseFlashlightWidget : AppWidgetProvider() {

    protected abstract val invertIcon: Boolean

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_TOGGLE_FLASH) {
            FlashlightController.toggle(context)
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, this::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            for (appWidgetId in appWidgetIds) {
                updateWidget(context, appWidgetManager, appWidgetId)
            }
        }
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_main)
        val isFlashOn = FlashlightController.isFlashOn

        val iconRes = if (isFlashOn xor invertIcon) {
            R.drawable.ic_flashlight_off
        } else {
            R.drawable.ic_flashlight_on
        }
        val labelRes = if (isFlashOn) R.string.widget_turn_off else R.string.widget_turn_on

        views.setImageViewResource(R.id.widgetButton, iconRes)
        views.setTextViewText(R.id.widgetLabel, context.getString(labelRes))

        val toggleIntent = Intent(context, this::class.java).apply {
            action = ACTION_TOGGLE_FLASH
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            toggleIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        views.setOnClickPendingIntent(R.id.widgetContainer, pendingIntent)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        const val ACTION_TOGGLE_FLASH = "TOGGLE_FLASH"
    }
}
