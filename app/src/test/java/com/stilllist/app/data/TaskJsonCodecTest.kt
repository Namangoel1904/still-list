package com.stilllist.app.data

import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TodoTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskJsonCodecTest {

    @Test
    fun roundTripSerializationPreservesFieldsAndOrder() {
        val original = listOf(
            TodoTask(
                id = "a",
                title = "Read 20 pages",
                isDone = false,
                priority = TaskPriority.HIGH,
                createdAt = 100L,
                order = 0
            ),
            TodoTask(
                id = "b",
                title = "Walk outside",
                isDone = true,
                priority = TaskPriority.LOW,
                createdAt = 200L,
                order = 1
            )
        )

        val encoded = TaskJsonCodec.encode(original)
        val decoded = TaskJsonCodec.decode(encoded)

        assertEquals(2, decoded.size)
        assertEquals("a", decoded[0].id)
        assertEquals("Read 20 pages", decoded[0].title)
        assertEquals(TaskPriority.HIGH, decoded[0].priority)
        assertEquals(false, decoded[0].isDone)
        assertEquals("b", decoded[1].id)
        assertEquals(TaskPriority.LOW, decoded[1].priority)
        assertEquals(true, decoded[1].isDone)
    }

    @Test
    fun malformedJsonFallsBackSafelyToEmptyList() {
        assertTrue(TaskJsonCodec.decode("{not-json").isEmpty())
        assertTrue(TaskJsonCodec.decode("").isEmpty())
        assertTrue(TaskJsonCodec.decode(null).isEmpty())
    }

    @Test
    fun sortForDisplayPlacesPendingAboveCompleted() {
        val tasks = listOf(
            TodoTask(id = "1", title = "Done first", isDone = true, order = 0),
            TodoTask(id = "2", title = "Pending B", isDone = false, order = 2),
            TodoTask(id = "3", title = "Pending A", isDone = false, order = 1)
        )

        val sorted = TaskJsonCodec.sortForDisplay(tasks)
        assertEquals(listOf("3", "2", "1"), sorted.map { it.id })
    }

    @Test
    fun selectForWallpaperFiltersCompletedAndReportsOverflow() {
        val tasks = (1..6).map { i ->
            TodoTask(
                id = "$i",
                title = "Task $i",
                isDone = i == 6,
                order = i
            )
        }

        val (visibleNoDone, overflowNoDone) = TaskJsonCodec.selectForWallpaper(
            tasks = tasks,
            showCompleted = false,
            maxVisible = 3
        )
        assertEquals(listOf("1", "2", "3"), visibleNoDone.map { it.id })
        assertEquals(2, overflowNoDone)

        val (visibleWithDone, overflowWithDone) = TaskJsonCodec.selectForWallpaper(
            tasks = tasks,
            showCompleted = true,
            maxVisible = 4
        )
        assertEquals(4, visibleWithDone.size)
        assertEquals(2, overflowWithDone)
    }
}
