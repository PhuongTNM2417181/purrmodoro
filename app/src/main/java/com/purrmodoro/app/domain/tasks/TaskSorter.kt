package com.purrmodoro.app.domain.tasks

import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus

class TaskSorter {

    fun filterAndSort(
        tasks: List<TaskItem>,
        statusFilter: TaskFilter,
        selectedTagId: Long?
    ): List<TaskItem> {
        return tasks
            .asSequence()
            .filter { task -> matchesStatus(task, statusFilter) }
            .filter { task -> selectedTagId == null || task.tag?.tagId == selectedTagId }
            .sortedWith(TASK_COMPARATOR)
            .toList()
    }

    private fun matchesStatus(task: TaskItem, filter: TaskFilter): Boolean = when (filter) {
        TaskFilter.ALL -> true
        TaskFilter.ACTIVE -> task.status == TaskStatus.ACTIVE
        TaskFilter.COMPLETED -> task.status == TaskStatus.COMPLETED
    }

    private companion object {
        private fun priorityRank(priority: TaskPriority): Int = when (priority) {
            TaskPriority.HIGH -> 0
            TaskPriority.MEDIUM -> 1
            TaskPriority.LOW -> 2
        }

        val TASK_COMPARATOR = Comparator<TaskItem> { a, b ->
            val aIsCompleted = a.status == TaskStatus.COMPLETED
            val bIsCompleted = b.status == TaskStatus.COMPLETED
            if (aIsCompleted != bIsCompleted) {
                return@Comparator if (aIsCompleted) 1 else -1
            }

            if (!aIsCompleted) {
                val aHasDeadline = a.deadlineEpochMs != null
                val bHasDeadline = b.deadlineEpochMs != null
                if (aHasDeadline != bHasDeadline) {
                    return@Comparator if (aHasDeadline) -1 else 1
                }
                if (aHasDeadline && bHasDeadline) {
                    val deadlineCmp = a.deadlineEpochMs!!.compareTo(b.deadlineEpochMs!!)
                    if (deadlineCmp != 0) return@Comparator deadlineCmp
                }
                val priorityCmp = priorityRank(a.priority).compareTo(priorityRank(b.priority))
                if (priorityCmp != 0) return@Comparator priorityCmp

                val createdCmp = b.createdTimeEpochMs.compareTo(a.createdTimeEpochMs)
                if (createdCmp != 0) return@Comparator createdCmp

                a.taskId.compareTo(b.taskId)
            } else {
                val aCompleted = a.completedTimeEpochMs ?: Long.MIN_VALUE
                val bCompleted = b.completedTimeEpochMs ?: Long.MIN_VALUE
                val completedCmp = bCompleted.compareTo(aCompleted)
                if (completedCmp != 0) return@Comparator completedCmp

                val createdCmp = b.createdTimeEpochMs.compareTo(a.createdTimeEpochMs)
                if (createdCmp != 0) return@Comparator createdCmp

                a.taskId.compareTo(b.taskId)
            }
        }
    }
}
