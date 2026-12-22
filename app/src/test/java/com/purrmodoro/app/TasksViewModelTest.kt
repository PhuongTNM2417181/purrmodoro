package com.purrmodoro.app

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskCompletionResult
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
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
}
