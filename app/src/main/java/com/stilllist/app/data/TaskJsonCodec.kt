package com.stilllist.app.data

import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TodoTask
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight pure-JSON serializer/deserializer for tasks.
 * Avoids Room/SQLite/reflection bloat for minimal APK size and instant startup on older phones.
 */
object TaskJsonCodec {

    fun encode(tasks: List<TodoTask>): String {
        val array = JSONArray()
        tasks.forEach { task ->
            val obj = JSONObject()
                .put("id", task.id)
                .put("title", task.title)
                .put("isDone", task.isDone)
                .put("priority", task.priority.code)
                .put("createdAt", task.createdAt)
                .put("order", task.order)
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(raw: String?): List<TodoTask> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<TodoTask>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isEmpty() || title.isEmpty()) continue
                result.add(
                    TodoTask(
                        id = id,
                        title = title,
                        isDone = obj.optBoolean("isDone", false),
                        priority = TaskPriority.fromCode(obj.optInt("priority", TaskPriority.NORMAL.code)),
                        createdAt = obj.optLong("createdAt", 0L),
                        order = obj.optInt("order", i)
                    )
                )
            }
            normalizeOrder(result)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Keeps active tasks ordered consistently above completed tasks when desired,
     * preserving the user's manual ordering within each group.
     */
    fun sortForDisplay(tasks: List<TodoTask>): List<TodoTask> {
        return tasks.sortedWith(
            compareBy<TodoTask> { it.isDone }
                .thenBy { it.order }
                .thenBy { it.createdAt }
        )
    }

    /**
     * Selects the subset of tasks to render on the wallpaper along with how many are hidden.
     */
    fun selectForWallpaper(
        tasks: List<TodoTask>,
        showCompleted: Boolean,
        maxVisible: Int
    ): Pair<List<TodoTask>, Int> {
        val sorted = sortForDisplay(tasks)
        val filtered = if (showCompleted) sorted else sorted.filter { !it.isDone }
        val limit = maxVisible.coerceAtLeast(1)
        val visible = filtered.take(limit)
        val overflow = (filtered.size - visible.size).coerceAtLeast(0)
        return visible to overflow
    }

    fun normalizeOrder(tasks: List<TodoTask>): List<TodoTask> {
        return tasks
            .sortedWith(compareBy<TodoTask> { it.order }.thenBy { it.createdAt })
            .mapIndexed { index, task -> task.copy(order = index) }
    }
}
