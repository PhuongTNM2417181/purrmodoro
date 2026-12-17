package com.purrmodoro.app

import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.domain.tasks.TaskSorter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskSorterTest {

    private val sorter = TaskSorter()

    private val studyTag = Tag(tagId = 1L, name = "Study", customColorHex = "#C85A32")
    private val workTag = Tag(tagId = 2L, name = "Work", customColorHex = "#3E7CB1")

    private fun task(
        id: Long,
        status: TaskStatus = TaskStatus.ACTIVE,
        priority: TaskPriority = TaskPriority.MEDIUM,
        deadline: Long? = null,
        created: Long = 1000L,
        completed: Long? = null,
        tag: Tag? = null
    ) = TaskItem(
        taskId = id,
        title = "Task $id",
        tag = tag,
        priority = priority,
        deadlineEpochMs = deadline,
        status = status,
        totalFocusedMinutes = 0,
        completionBonusClaimed = false,
        bonusClaimedDate = null,
        createdTimeEpochMs = created,
        completedTimeEpochMs = completed
    )

    @Test
    fun allFilterOrdersActiveBeforeCompletedDeterministically() {
        val activeEarliestDeadline = task(id = 1, deadline = 100L, priority = TaskPriority.LOW)
        val activeLaterHigh = task(id = 2, deadline = 200L, priority = TaskPriority.HIGH, created = 100L)
        val activeLaterMediumNewer = task(id = 3, deadline = 200L, priority = TaskPriority.MEDIUM, created = 300L)
        val activeLaterMediumOlder = task(id = 4, deadline = 200L, priority = TaskPriority.MEDIUM, created = 200L)
        val activeNoDeadlineHigh = task(id = 5, deadline = null, priority = TaskPriority.HIGH, created = 100L)
        val activeNoDeadlineLow = task(id = 6, deadline = null, priority = TaskPriority.LOW, created = 500L)
        val completedOlder = task(id = 7, status = TaskStatus.COMPLETED, completed = 400L)
        val completedNewer = task(id = 8, status = TaskStatus.COMPLETED, completed = 900L)

        val shuffled = listOf(
            completedOlder,
            activeNoDeadlineLow,
            activeLaterMediumOlder,
            activeNoDeadlineHigh,
            completedNewer,
            activeLaterHigh,
            activeEarliestDeadline,
            activeLaterMediumNewer
        )

        val sortedIds = sorter.filterAndSort(shuffled, TaskFilter.ALL, selectedTagId = null).map { it.taskId }
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L, 8L, 7L), sortedIds)
    }

    @Test
    fun statusAndTagIntersectionFiltersCorrectly() {
        val items = listOf(
            task(id = 1, status = TaskStatus.ACTIVE, tag = studyTag, deadline = 200L),
            task(id = 2, status = TaskStatus.ACTIVE, tag = workTag, deadline = 100L),
            task(id = 3, status = TaskStatus.ACTIVE, tag = null, deadline = 150L),
            task(id = 4, status = TaskStatus.COMPLETED, tag = studyTag, completed = 500L),
            task(id = 5, status = TaskStatus.COMPLETED, tag = workTag, completed = 600L)
        )

        assertEquals(
            listOf(2L, 3L, 1L),
            sorter.filterAndSort(items, TaskFilter.ACTIVE, selectedTagId = null).map { it.taskId }
        )
        assertEquals(
            listOf(5L, 4L),
            sorter.filterAndSort(items, TaskFilter.COMPLETED, selectedTagId = null).map { it.taskId }
        )
        assertEquals(
            listOf(1L, 4L),
            sorter.filterAndSort(items, TaskFilter.ALL, selectedTagId = studyTag.tagId).map { it.taskId }
        )
        assertEquals(
            listOf(1L),
            sorter.filterAndSort(items, TaskFilter.ACTIVE, selectedTagId = studyTag.tagId).map { it.taskId }
        )
        assertEquals(
            listOf(4L),
            sorter.filterAndSort(items, TaskFilter.COMPLETED, selectedTagId = studyTag.tagId).map { it.taskId }
        )
        assertTrue(
            sorter.filterAndSort(items, TaskFilter.ACTIVE, selectedTagId = 999L).isEmpty()
        )
    }
}
