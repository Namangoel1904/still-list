package com.stilllist.app.model

import java.util.UUID

enum class TaskPriority(val code: Int, val label: String) {
    LOW(0, "Low"),
    NORMAL(1, "Normal"),
    HIGH(2, "High");

    companion object {
        fun fromCode(code: Int): TaskPriority =
            entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

data class TodoTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isDone: Boolean = false,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val createdAt: Long = System.currentTimeMillis(),
    val order: Int = 0
)
