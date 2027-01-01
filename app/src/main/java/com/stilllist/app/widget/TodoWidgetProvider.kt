package com.stilllist.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import com.stilllist.app.R
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.ui.MainActivity
import com.stilllist.app.wallpaper.WallpaperUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Adaptive, ultra-lightweight home screen widget.
 * Supports:
 * - Tapping any task row to mark done / undone directly from the home screen
 * - Tapping '+' to open a compact floating quick-add dialog over the home screen
 * - Automatically updating the static wallpaper right after a toggle via goAsync()
 *   with zero ongoing background services or polling!
 */
class TodoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val repo = TaskRepository(context)
                val toggled = repo.toggleTask(taskId) ?: return

                // Immediately refresh widget UI so tap feels instant
                refreshAllWidgets(context)

                // Re-render static wallpaper once via short-lived goAsync() coroutine
                if (repo.getSettings().autoUpdate) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            WallpaperUpdater.applyNow(context.applicationContext)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
                // Keep lint happy
                toggled.hashCode()
            }

            ACTION_REFRESH_WIDGET -> {
                refreshAllWidgets(context)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        WallpaperUpdater.applyNow(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TASK = "com.stilllist.app.ACTION_TOGGLE_TASK"
        const val ACTION_REFRESH_WIDGET = "com.stilllist.app.ACTION_REFRESH_WIDGET"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, TodoWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            ids.forEach { id ->
                updateSingleWidget(appContext, manager, id)
            }
            @Suppress("DEPRECATION")
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widgetListView)
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val repo = TaskRepository(context)
            val settings = repo.getSettings()
            val template = repo.resolveTemplate(settings)
            val pendingCount = repo.getPendingCount()

            val views = RemoteViews(context.packageName, R.layout.widget_todo)

            // Match the soothing tone (light/dark) of the selected wallpaper template
            views.setInt(
                R.id.widgetRoot,
                "setBackgroundResource",
                if (template.isDark) R.drawable.bg_widget_dark else R.drawable.bg_widget_light
            )

            val titleColor = template.headingColor
            val mutedColor = template.mutedTextColor
            val iconColor = if (template.isDark) 0xFFEDEAE3.toInt() else 0xFF2D3831.toInt()

            views.setTextColor(R.id.widgetTitle, titleColor)
            views.setTextColor(R.id.widgetCount, mutedColor)
            views.setTextColor(R.id.widgetEmptyView, mutedColor)
            views.setInt(R.id.widgetDivider, "setBackgroundColor", withAlpha(template.accentColor, 65))
            views.setInt(R.id.widgetAddBtn, "setColorFilter", iconColor)
            views.setInt(R.id.widgetSyncBtn, "setColorFilter", mutedColor)

            views.setTextViewText(R.id.widgetTitle, "StillList")
            views.setTextViewText(
                R.id.widgetCount,
                when (pendingCount) {
                    0 -> "All clear"
                    1 -> "1 pending"
                    else -> "$pendingCount pending"
                }
            )

            // Open main app when tapping header
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPi = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                openAppIntent,
                immutableFlags()
            )
            views.setOnClickPendingIntent(R.id.widgetHeaderArea, openAppPi)

            // Quick add dialog when tapping '+'
            val quickAddIntent = Intent(context, QuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val quickAddPi = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 2,
                quickAddIntent,
                immutableFlags()
            )
            views.setOnClickPendingIntent(R.id.widgetAddBtn, quickAddPi)

            // Sync wallpaper button
            val refreshIntent = Intent(context, TodoWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 3,
                refreshIntent,
                immutableFlags()
            )
            views.setOnClickPendingIntent(R.id.widgetSyncBtn, refreshPi)

            // Wire RemoteViewsService for the scrollable task list
            val serviceIntent = Intent(context, TodoWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // Unique URI prevents Android from reusing stale factories across updates
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widgetListView, serviceIntent)
            views.setEmptyView(R.id.widgetListView, R.id.widgetEmptyView)

            // PendingIntent template for toggling any task row directly
            val toggleTemplateIntent = Intent(context, TodoWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_TASK
            }
            val toggleTemplatePi = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 4,
                toggleTemplateIntent,
                mutableFlags()
            )
            views.setPendingIntentTemplate(R.id.widgetListView, toggleTemplatePi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun withAlpha(color: Int, alpha: Int): Int {
            return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
        }

        private fun immutableFlags(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
        }

        private fun mutableFlags(): Int {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
        }
    }
}
