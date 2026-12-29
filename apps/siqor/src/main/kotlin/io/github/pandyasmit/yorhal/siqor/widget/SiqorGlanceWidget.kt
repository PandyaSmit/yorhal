package io.github.pandyasmit.yorhal.siqor.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.pandyasmit.yorhal.siqor.MainActivity
import io.github.pandyasmit.yorhal.siqor.R

/**
 * Compact Tactical OLED home-screen widget showing live Wi-Fi / Hotspot snapshot
 * and a 1-tap SPEED button that jumps straight to NET -> SPEED.
 */
class SiqorGlanceWidget : AppWidgetProvider() {

    companion object {
        private const val PREFS_NAME = "siqor_widget"
        private const val KEY_PRIMARY = "primary"
        private const val KEY_SECONDARY = "secondary"
        private const val KEY_TITLE = "title"

        fun pushSnapshot(context: Context, title: String, primary: String, secondary: String) {
            runCatching {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_TITLE, title)
                    .putString(KEY_PRIMARY, primary)
                    .putString(KEY_SECONDARY, secondary)
                    .apply()
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, SiqorGlanceWidget::class.java))
                if (ids.isNotEmpty()) {
                    for (id in ids) updateSingle(context, mgr, id)
                }
            }
        }

        private fun updateSingle(context: Context, mgr: AppWidgetManager, id: Int) {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = sp.getString(KEY_TITLE, "SIQOR") ?: "SIQOR"
            val primary = sp.getString(KEY_PRIMARY, "Open Siqor") ?: "Open Siqor"
            val secondary = sp.getString(KEY_SECONDARY, "Tap to inspect Wi-Fi") ?: "Tap to inspect Wi-Fi"

            val views = RemoteViews(context.packageName, R.layout.widget_siqor_glance)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_primary, primary)
            views.setTextViewText(R.id.widget_secondary, secondary)

            val homeIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, "HOME")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val homePi = PendingIntent.getActivity(
                context, 20, homeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_info_area, homePi)

            val speedIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, "NET")
                putExtra(MainActivity.EXTRA_OPEN_NET_TOOL, "SPEED")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val speedPi = PendingIntent.getActivity(
                context, 21, speedIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_speed_btn, speedPi)

            mgr.updateAppWidget(id, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingle(context, appWidgetManager, id)
    }
}
