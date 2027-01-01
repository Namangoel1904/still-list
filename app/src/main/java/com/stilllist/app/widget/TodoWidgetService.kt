package com.stilllist.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.stilllist.app.R
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TodoTask
import com.stilllist.app.model.WallpaperTemplate

class TodoWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return TodoWidgetFactory(applicationContext)
    }
}

private class TodoWidgetFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var tasks: List<TodoTask> = emptyList()
    private lateinit var template: WallpaperTemplate

    override fun onCreate() {
        reload()
    }

    override fun onDataSetChanged() {
        reload()
    }

    private fun reload() {
        val repo = TaskRepository(context)
        val settings = repo.getSettings()
        template = repo.resolveTemplate(settings)
        val all = repo.getTasks()
        tasks = if (settings.showCompleted) all else all.filter { !it.isDone }
    }

    override fun onDestroy() {
        tasks = emptyList()
    }

    override fun getCount(): Int = tasks.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_todo_item)
        if (position < 0 || position >= tasks.size) return views

        val task = tasks[position]
        views.setTextViewText(R.id.widgetItemTitle, task.title)

        if (task.isDone) {
            views.setImageViewResource(R.id.widgetItemCheck, R.drawable.ic_check_circle_filled)
            views.setInt(R.id.widgetItemCheck, "setColorFilter", template.accentColor)
            views.setTextColor(R.id.widgetItemTitle, template.completedTextColor)
            views.setInt(
                R.id.widgetItemTitle,
                "setPaintFlags",
                Paint.ANTI_ALIAS_FLAG or Paint.STRIKE_THRU_TEXT_FLAG
            )
            views.setViewVisibility(R.id.widgetItemPriority, View.GONE)
        } else {
            views.setImageViewResource(R.id.widgetItemCheck, R.drawable.ic_check_circle_outline)
            val ringColor = if (task.priority == TaskPriority.HIGH) {
                template.highPriorityColor
            } else {
                template.checkboxBorderColor
            }
            views.setInt(R.id.widgetItemCheck, "setColorFilter", ringColor)
            views.setTextColor(R.id.widgetItemTitle, template.primaryTextColor)
            views.setInt(R.id.widgetItemTitle, "setPaintFlags", Paint.ANTI_ALIAS_FLAG)

            if (task.priority == TaskPriority.HIGH) {
                views.setViewVisibility(R.id.widgetItemPriority, View.VISIBLE)
                views.setInt(R.id.widgetItemPriority, "setColorFilter", template.highPriorityColor)
            } else {
                views.setViewVisibility(R.id.widgetItemPriority, View.GONE)
            }
        }

        // Fill-in intent so tapping anywhere on the row toggles completion
        val fillInIntent = Intent().apply {
            putExtra(TodoWidgetProvider.EXTRA_TASK_ID, task.id)
        }
        views.setOnClickFillInIntent(R.id.widgetItemRoot, fillInIntent)

        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        return tasks.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()
    }

    override fun hasStableIds(): Boolean = true
}
