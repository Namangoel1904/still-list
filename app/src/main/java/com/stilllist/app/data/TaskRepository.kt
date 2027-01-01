package com.stilllist.app.data

import android.content.Context
import android.content.SharedPreferences
import com.stilllist.app.model.FontSizePreset
import com.stilllist.app.model.ScrimStyle
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TemplateCatalog
import com.stilllist.app.model.TodoTask
import com.stilllist.app.model.VerticalPosition
import com.stilllist.app.model.WallpaperSettings
import com.stilllist.app.model.WallpaperTarget
import com.stilllist.app.model.WallpaperTemplate

/**
 * Single thread-safe source of truth backed by SharedPreferences.
 * Ultra-fast, zero SQLite/Room memory overhead, safe for both main app and widget receiver.
 */
class TaskRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        ensureSeeded()
    }

    private fun ensureSeeded() {
        synchronized(LOCK) {
            if (!prefs.getBoolean(KEY_SEEDED, false)) {
                val starter = listOf(
                    TodoTask(
                        title = "Review top 3 priorities for today",
                        priority = TaskPriority.HIGH,
                        order = 0
                    ),
                    TodoTask(
                        title = "Keep phone quiet during deep work block",
                        priority = TaskPriority.NORMAL,
                        order = 1
                    ),
                    TodoTask(
                        title = "Evening walk without screens",
                        priority = TaskPriority.LOW,
                        order = 2
                    ),
                    TodoTask(
                        title = "Set StillList widget on home screen",
                        isDone = true,
                        priority = TaskPriority.NORMAL,
                        order = 3
                    )
                )
                prefs.edit()
                    .putString(KEY_TASKS, TaskJsonCodec.encode(starter))
                    .putBoolean(KEY_SEEDED, true)
                    .apply()
            }
        }
    }

    fun getTasks(): List<TodoTask> {
        synchronized(LOCK) {
            val raw = prefs.getString(KEY_TASKS, null)
            return TaskJsonCodec.sortForDisplay(TaskJsonCodec.decode(raw))
        }
    }

    fun getPendingCount(): Int = getTasks().count { !it.isDone }

    fun getDoneCount(): Int = getTasks().count { it.isDone }

    fun addTask(title: String, priority: TaskPriority = TaskPriority.NORMAL): TodoTask? {
        val cleaned = title.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null)).toMutableList()
            val shifted = current.map { it.copy(order = it.order + 1) }
            val newTask = TodoTask(
                title = cleaned,
                priority = priority,
                order = 0
            )
            val updated = listOf(newTask) + shifted
            saveTasksLocked(updated)
            return newTask
        }
    }

    fun toggleTask(taskId: String): TodoTask? {
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null))
            var toggled: TodoTask? = null
            val updated = current.map { task ->
                if (task.id == taskId) {
                    val next = task.copy(isDone = !task.isDone)
                    toggled = next
                    next
                } else {
                    task
                }
            }
            if (toggled != null) {
                saveTasksLocked(updated)
            }
            return toggled
        }
    }

    fun updateTask(taskId: String, newTitle: String, newPriority: TaskPriority): Boolean {
        val cleaned = newTitle.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return false
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null))
            var found = false
            val updated = current.map { task ->
                if (task.id == taskId) {
                    found = true
                    task.copy(title = cleaned, priority = newPriority)
                } else {
                    task
                }
            }
            if (found) saveTasksLocked(updated)
            return found
        }
    }

    fun deleteTask(taskId: String): Boolean {
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null))
            val updated = current.filterNot { it.id == taskId }
            if (updated.size != current.size) {
                saveTasksLocked(TaskJsonCodec.normalizeOrder(updated))
                return true
            }
            return false
        }
    }

    fun clearCompleted(): Int {
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null))
            val remaining = current.filterNot { it.isDone }
            val removed = current.size - remaining.size
            if (removed > 0) {
                saveTasksLocked(TaskJsonCodec.normalizeOrder(remaining))
            }
            return removed
        }
    }

    fun saveOrder(orderedIds: List<String>) {
        synchronized(LOCK) {
            val current = TaskJsonCodec.decode(prefs.getString(KEY_TASKS, null))
            val byId = current.associateBy { it.id }
            val reordered = orderedIds.mapNotNull { byId[it] }.toMutableList()
            val included = orderedIds.toSet()
            current.filterNot { it.id in included }.forEach { reordered.add(it) }
            val normalized = reordered.mapIndexed { idx, task -> task.copy(order = idx) }
            saveTasksLocked(normalized)
        }
    }

    private fun saveTasksLocked(tasks: List<TodoTask>) {
        prefs.edit()
            .putString(KEY_TASKS, TaskJsonCodec.encode(tasks))
            .putLong(KEY_TASKS_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    fun getSettings(): WallpaperSettings {
        synchronized(LOCK) {
            return WallpaperSettings(
                templateId = prefs.getString(KEY_TEMPLATE_ID, TemplateCatalog.defaultTemplate.id)
                    ?: TemplateCatalog.defaultTemplate.id,
                customImageUri = prefs.getString(KEY_CUSTOM_URI, null),
                customUseDarkText = prefs.getBoolean(KEY_CUSTOM_DARK_TEXT, false),
                headingTitle = prefs.getString(KEY_HEADING_TITLE, "TODAY'S FOCUS")
                    ?: "TODAY'S FOCUS",
                showDate = prefs.getBoolean(KEY_SHOW_DATE, true),
                showProgress = prefs.getBoolean(KEY_SHOW_PROGRESS, true),
                showCompleted = prefs.getBoolean(KEY_SHOW_COMPLETED, true),
                maxVisibleTasks = prefs.getInt(KEY_MAX_VISIBLE, 9).coerceIn(3, 14),
                fontSize = FontSizePreset.fromCode(
                    prefs.getInt(KEY_FONT_SIZE, FontSizePreset.MEDIUM.code)
                ),
                position = VerticalPosition.fromCode(
                    prefs.getInt(KEY_POSITION, VerticalPosition.CENTER.code)
                ),
                scrimStyle = ScrimStyle.fromCode(
                    prefs.getInt(KEY_SCRIM_STYLE, ScrimStyle.VEIL.code)
                ),
                target = WallpaperTarget.fromCode(
                    prefs.getInt(KEY_TARGET, WallpaperTarget.BOTH.code)
                ),
                autoUpdate = prefs.getBoolean(KEY_AUTO_UPDATE, true),
                lastAppliedAt = prefs.getLong(KEY_LAST_APPLIED_AT, 0L)
            )
        }
    }

    fun saveSettings(settings: WallpaperSettings) {
        synchronized(LOCK) {
            prefs.edit()
                .putString(KEY_TEMPLATE_ID, settings.templateId)
                .putString(KEY_CUSTOM_URI, settings.customImageUri)
                .putBoolean(KEY_CUSTOM_DARK_TEXT, settings.customUseDarkText)
                .putString(KEY_HEADING_TITLE, settings.headingTitle.trim())
                .putBoolean(KEY_SHOW_DATE, settings.showDate)
                .putBoolean(KEY_SHOW_PROGRESS, settings.showProgress)
                .putBoolean(KEY_SHOW_COMPLETED, settings.showCompleted)
                .putInt(KEY_MAX_VISIBLE, settings.maxVisibleTasks.coerceIn(3, 14))
                .putInt(KEY_FONT_SIZE, settings.fontSize.code)
                .putInt(KEY_POSITION, settings.position.code)
                .putInt(KEY_SCRIM_STYLE, settings.scrimStyle.code)
                .putInt(KEY_TARGET, settings.target.code)
                .putBoolean(KEY_AUTO_UPDATE, settings.autoUpdate)
                .apply()
        }
    }

    fun markWallpaperApplied(timestamp: Long = System.currentTimeMillis()) {
        synchronized(LOCK) {
            prefs.edit().putLong(KEY_LAST_APPLIED_AT, timestamp).apply()
        }
    }

    fun resolveTemplate(settings: WallpaperSettings = getSettings()): WallpaperTemplate {
        return if (settings.templateId == TemplateCatalog.CUSTOM_ID && !settings.customImageUri.isNullOrBlank()) {
            TemplateCatalog.customFallbackTemplate(settings.customUseDarkText)
        } else {
            TemplateCatalog.findById(settings.templateId)
        }
    }

    companion object {
        private val LOCK = Any()
        private const val PREFS_NAME = "stilllist_store"
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_TASKS = "tasks_json"
        private const val KEY_TASKS_UPDATED_AT = "tasks_updated_at"

        private const val KEY_TEMPLATE_ID = "tpl_id"
        private const val KEY_CUSTOM_URI = "tpl_custom_uri"
        private const val KEY_CUSTOM_DARK_TEXT = "tpl_custom_dark_text"
        private const val KEY_HEADING_TITLE = "heading_title"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_SHOW_PROGRESS = "show_progress"
        private const val KEY_SHOW_COMPLETED = "show_completed"
        private const val KEY_MAX_VISIBLE = "max_visible"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_POSITION = "position"
        private const val KEY_SCRIM_STYLE = "scrim_style"
        private const val KEY_TARGET = "target"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_LAST_APPLIED_AT = "last_applied_at"
    }
}
