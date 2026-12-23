package com.purrmodoro.app

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskCompletionResult
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.domain.repository.BatchDeleteResult
import com.purrmodoro.app.domain.repository.TagMutationResult
import com.purrmodoro.app.domain.repository.TaskMutationResult
import com.purrmodoro.app.domain.repository.TaskRepository
import com.purrmodoro.app.domain.tasks.KotlinxLocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskSorter
import com.purrmodoro.app.feature.tasks.viewmodel.TasksSnackbarMessage
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEffect
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEvent
import com.purrmodoro.app.feature.tasks.viewmodel.TasksViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeTaskRepository(
        initialTasks: List<TaskItem> = emptyList(),
        initialTags: List<Tag> = emptyList(),
        initialLink: ActiveTimerLinkState = ActiveTimerLinkState(isTimerActive = false, linkedTaskId = null)
    ) : TaskRepository {
        val tasksFlow = MutableStateFlow(initialTasks)
        val tagsFlow = MutableStateFlow(initialTags)
        val activeLinkFlow = MutableStateFlow(initialLink)
        var toggleCallCount = 0
        var toggleGate: CompletableDeferred<Unit>? = null

        override fun observeTasksWithTags(): Flow<List<TaskItem>> = tasksFlow
        override fun observeTags(): Flow<List<Tag>> = tagsFlow
        override fun observeTaskById(taskId: Long): Flow<TaskItem?> =
            tasksFlow.map { list -> list.firstOrNull { it.taskId == taskId } }

        override fun observeDailyBonusCount(localDate: String): Flow<Int> = MutableStateFlow(0)
        override fun observeActiveTimerLink(): Flow<ActiveTimerLinkState> = activeLinkFlow

        override suspend fun createTask(
            title: String,
            tagId: Long?,
            priority: TaskPriority,
            deadlineEpochMs: Long?
        ): TaskMutationResult = TaskMutationResult.Success(1L)

        override suspend fun updateTask(
            taskId: Long,
            title: String,
            tagId: Long?,
            priority: TaskPriority,
            deadlineEpochMs: Long?
        ): TaskMutationResult = TaskMutationResult.Success(taskId)

        override suspend fun deleteTask(taskId: Long): TaskMutationResult {
            tasksFlow.value = tasksFlow.value.filterNot { it.taskId == taskId }
            return TaskMutationResult.Success(taskId)
        }

        override suspend fun updateTasksTag(taskIds: Set<Long>, tagId: Long?): Int {
            val resolvedTag = tagId?.let { id -> tagsFlow.value.firstOrNull { it.tagId == id } }
            var count = 0
            tasksFlow.value = tasksFlow.value.map { task ->
                if (task.taskId in taskIds) {
                    count += 1
                    task.copy(tag = resolvedTag)
                } else {
                    task
                }
            }
            return count
        }

        override suspend fun deleteTasksBatch(taskIds: Set<Long>): BatchDeleteResult {
            val activeLink = activeLinkFlow.value
            val skippedId = if (activeLink.isTimerActive && activeLink.linkedTaskId in taskIds) {
                activeLink.linkedTaskId
            } else {
                null
            }
            val deletableIds = taskIds.filterNot { it == skippedId }.toSet()
            val before = tasksFlow.value.size
            tasksFlow.value = tasksFlow.value.filterNot { it.taskId in deletableIds }
            val deletedCount = before - tasksFlow.value.size
            return BatchDeleteResult(deletedCount = deletedCount, skippedActiveTaskId = skippedId)
        }

        override suspend fun toggleTaskCompletion(taskId: Long): Result<TaskCompletionResult> {
            toggleCallCount += 1
            toggleGate?.await()
            val existing = tasksFlow.value.first { it.taskId == taskId }
            val updated = existing.copy(status = TaskStatus.COMPLETED)
            tasksFlow.value = tasksFlow.value.map { if (it.taskId == taskId) updated else it }
            return Result.success(
                TaskCompletionResult(
                    task = updated,
                    coinsAwarded = 0,
                    ineligibilityReason = null,
                    updatedDailyBonusCount = 0
                )
            )
        }

        override suspend fun recordCompletedFocusMinutes(taskId: Long, addedMinutes: Int) = Unit

        override suspend fun createTag(name: String, customColorHex: String): TagMutationResult =
            TagMutationResult.Success(1L)

        override suspend fun updateTag(tagId: Long, name: String, customColorHex: String): TagMutationResult =
            TagMutationResult.Success(tagId)

        override suspend fun deleteTag(tagId: Long): TagMutationResult {
            tagsFlow.value = tagsFlow.value.filterNot { it.tagId == tagId }
            tasksFlow.value = tasksFlow.value.map { if (it.tag?.tagId == tagId) it.copy(tag = null) else it }
            return TagMutationResult.Success(tagId)
        }
    }

    private fun sampleTask(id: Long, tag: Tag? = null): TaskItem = TaskItem(
        taskId = id,
        title = "Study #$id",
        tag = tag,
        priority = TaskPriority.MEDIUM,
        deadlineEpochMs = null,
        status = TaskStatus.ACTIVE,
        totalFocusedMinutes = 0,
        completionBonusClaimed = false,
        bonusClaimedDate = null,
        createdTimeEpochMs = 1_000L,
        completedTimeEpochMs = null
    )

    private fun createViewModel(repo: FakeTaskRepository): TasksViewModel {
        return TasksViewModel(
            taskRepository = repo,
            taskSorter = TaskSorter(),
            localDateResolver = KotlinxLocalDateResolver { TimeZone.UTC },
            clockProvider = object : ClockProvider { override fun nowEpochMs(): Long = 1_000_000L }
        )
    }

    @Test
    fun `requesting delete on actively linked task dismisses editor modal and surfaces notice`() = runTest {
        val task = sampleTask(10L)
        val repo = FakeTaskRepository(
            initialTasks = listOf(task),
            initialLink = ActiveTimerLinkState(isTimerActive = true, linkedTaskId = 10L)
        )
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(TasksUiEvent.OpenEditTaskModal(task))
        runCurrent()
        assertEquals(10L, vm.taskEditorState.value?.editingTaskId)

        vm.onEvent(TasksUiEvent.RequestDeleteTask(task))
        runCurrent()

        assertNull(vm.taskEditorState.value)
        assertEquals(TasksSnackbarMessage.BlockedByActiveTimer, vm.uiState.value.snackbarMessage)
    }

    @Test
    fun `requesting focus on different task while timer active emits NavigateToFocusTask`() = runTest {
        val repo = FakeTaskRepository(
            initialTasks = listOf(sampleTask(10L), sampleTask(20L)),
            initialLink = ActiveTimerLinkState(isTimerActive = true, linkedTaskId = 10L)
        )
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val effects = mutableListOf<TasksUiEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.collect { effects.add(it) } }
        runCurrent()

        vm.onEvent(TasksUiEvent.RequestFocusTask(20L))
        runCurrent()

        assertEquals(listOf(TasksUiEffect.NavigateToFocusTask(20L)), effects)
    }

    @Test
    fun `deleting selected tag resets selectedTagId to null`() = runTest {
        val tag = Tag(tagId = 5L, name = "Thesis", customColorHex = "#B86B77")
        val repo = FakeTaskRepository(
            initialTasks = listOf(sampleTask(1L, tag = tag)),
            initialTags = listOf(tag)
        )
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(TasksUiEvent.SelectTagFilter(5L))
        runCurrent()
        assertEquals(5L, vm.uiState.value.selectedTagId)

        vm.onEvent(TasksUiEvent.RequestDeleteTag(tag))
        vm.onEvent(TasksUiEvent.ConfirmDeleteTag)
        runCurrent()

        assertNull(vm.uiState.value.selectedTagId)
        assertTrue(vm.uiState.value.tags.isEmpty())
    }

    @Test
    fun `rapid double tap on toggleTaskCompletion ignores duplicate in-flight call`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeTaskRepository(initialTasks = listOf(sampleTask(1L))).apply {
            toggleGate = gate
        }
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(TasksUiEvent.ToggleTaskCompletion(1L))
        vm.onEvent(TasksUiEvent.ToggleTaskCompletion(1L))
        runCurrent()
        assertEquals(1, repo.toggleCallCount)

        gate.complete(Unit)
        runCurrent()
        assertEquals(1, repo.toggleCallCount)
    }

    @Test
    fun `batch tag update assigns tag to all selected tasks and clears selection`() = runTest {
        val studyTag = Tag(tagId = 5L, name = "Study", customColorHex = "#B86B77")
        val repo = FakeTaskRepository(
            initialTasks = listOf(sampleTask(1L), sampleTask(2L), sampleTask(3L)),
            initialTags = listOf(studyTag)
        )
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(TasksUiEvent.ToggleTaskSelection(1L))
        vm.onEvent(TasksUiEvent.ToggleTaskSelection(3L))
        runCurrent()
        assertEquals(setOf(1L, 3L), vm.uiState.value.selectedTaskIds)
        assertTrue(vm.uiState.value.isSelectionMode)

        vm.onEvent(TasksUiEvent.ApplyBatchTag(5L))
        runCurrent()

        assertTrue(vm.uiState.value.selectedTaskIds.isEmpty())
        assertEquals(studyTag, repo.tasksFlow.value.first { it.taskId == 1L }.tag)
        assertNull(repo.tasksFlow.value.first { it.taskId == 2L }.tag)
        assertEquals(studyTag, repo.tasksFlow.value.first { it.taskId == 3L }.tag)
        assertEquals(TasksSnackbarMessage.BatchTagUpdated(2, "Study"), vm.uiState.value.snackbarMessage)
    }

    @Test
    fun `batch delete skips active focus task and deletes remaining selected tasks`() = runTest {
        val repo = FakeTaskRepository(
            initialTasks = listOf(sampleTask(1L), sampleTask(2L), sampleTask(3L)),
            initialLink = ActiveTimerLinkState(isTimerActive = true, linkedTaskId = 2L)
        )
        val vm = createViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        runCurrent()

        vm.onEvent(TasksUiEvent.SelectAllVisibleTasks)
        runCurrent()
        assertEquals(setOf(1L, 2L, 3L), vm.uiState.value.selectedTaskIds)

        vm.onEvent(TasksUiEvent.RequestBatchDelete)
        runCurrent()
        assertTrue(vm.uiState.value.isBatchDeleteDialogOpen)

        vm.onEvent(TasksUiEvent.ConfirmBatchDelete)
        runCurrent()

        assertEquals(listOf(2L), repo.tasksFlow.value.map { it.taskId })
        assertTrue(vm.uiState.value.selectedTaskIds.isEmpty())
        assertEquals(TasksSnackbarMessage.BatchDeleted(2, skippedActive = true), vm.uiState.value.snackbarMessage)
    }
}
