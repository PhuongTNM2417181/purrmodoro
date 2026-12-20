package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.purrmodoro.app.core.navigation.ActiveTimerBannerState
import com.purrmodoro.app.core.navigation.ActiveTimerStatus
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TagColorPalette
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.feature.tasks.viewmodel.TaskCardUiModel

private const val PREVIEW_CREATED_MS = 1_797_600_000_000L
private const val PREVIEW_FUTURE_DEADLINE_MS = 1_797_780_000_000L
private const val PREVIEW_PAST_DEADLINE_MS = 1_797_510_000_000L

private val PreviewTagStudy = Tag(
    tagId = 1L,
    name = "Study",
    customColorHex = TagColorPalette.swatches[4] // Slate Blue
)

private val PreviewTagWork = Tag(
    tagId = 2L,
    name = "Work",
    customColorHex = TagColorPalette.swatches[0] // Terracotta
)

private val PreviewTagPersonal = Tag(
    tagId = 3L,
    name = "Personal",
    customColorHex = TagColorPalette.swatches[1] // Sage
)

private val PreviewTagUrgent = Tag(
    tagId = 4L,
    name = "Urgent",
    customColorHex = TagColorPalette.swatches[2] // Honey
)

private fun previewTaskModel(
    id: Long,
    title: String,
    tag: Tag? = PreviewTagWork,
    priority: TaskPriority = TaskPriority.MEDIUM,
    deadlineEpochMs: Long? = PREVIEW_FUTURE_DEADLINE_MS,
    status: TaskStatus = TaskStatus.ACTIVE,
    totalFocusedMinutes: Int = 0,
    completionBonusClaimed: Boolean = false,
    isOverdue: Boolean = false,
    isFocusReady: Boolean = false,
    isLockedByActiveTimer: Boolean = false,
    bonusStatusText: String = ""
): TaskCardUiModel = TaskCardUiModel(
    task = TaskItem(
        taskId = id,
        title = title,
        tag = tag,
        priority = priority,
        deadlineEpochMs = deadlineEpochMs,
        status = status,
        totalFocusedMinutes = totalFocusedMinutes,
        completionBonusClaimed = completionBonusClaimed,
        bonusClaimedDate = if (completionBonusClaimed) "2026-12-19" else null,
        createdTimeEpochMs = PREVIEW_CREATED_MS,
        completedTimeEpochMs = if (status == TaskStatus.COMPLETED) PREVIEW_FUTURE_DEADLINE_MS else null
    ),
    isOverdue = isOverdue,
    bonusStatusText = bonusStatusText,
    isFocusReady = isFocusReady,
    isLockedByActiveTimer = isLockedByActiveTimer
)

@Composable
private fun TaskPreviewSection(
    title: String,
    content: @Composable () -> Unit
) {
    PurrmodoroTheme {
        val colors = PurrmodoroTheme.colors
        val spacing = PurrmodoroTheme.spacing
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = title,
                style = PurrmodoroTheme.typography.labelBadge,
                color = colors.textSecondary
            )
            content()
        }
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Active · Unfocused (0m)")
@Composable
fun TaskCardActiveUnfocusedPreview() {
    TaskPreviewSection(title = "ACTIVE · CHƯA FOCUS (0M)") {
        // 1. HIGH priority + Tag + Future deadline
        TaskCard(
            model = previewTaskModel(
                id = 1L,
                title = "Hoàn thiện báo cáo sprint",
                tag = PreviewTagWork,
                priority = TaskPriority.HIGH,
                deadlineEpochMs = PREVIEW_FUTURE_DEADLINE_MS
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 2. MEDIUM priority, no Tag, no deadline
        TaskCard(
            model = previewTaskModel(
                id = 2L,
                title = "Dọn dẹp lại danh sách backlog",
                tag = null,
                priority = TaskPriority.MEDIUM,
                deadlineEpochMs = null
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 3. LOW priority + Tag + Future deadline
        TaskCard(
            model = previewTaskModel(
                id = 3L,
                title = "Đọc 20 trang sách buổi tối",
                tag = PreviewTagPersonal,
                priority = TaskPriority.LOW,
                deadlineEpochMs = PREVIEW_FUTURE_DEADLINE_MS
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 4. Overdue + chưa focus (0m)
        TaskCard(
            model = previewTaskModel(
                id = 4L,
                title = "Nộp bài tập cấu trúc dữ liệu (Overdue 0m)",
                tag = PreviewTagUrgent,
                priority = TaskPriority.HIGH,
                deadlineEpochMs = PREVIEW_PAST_DEADLINE_MS,
                isOverdue = true
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Active · Focused (>0m)")
@Composable
fun TaskCardActiveFocusedPreview() {
    TaskPreviewSection(title = "ACTIVE · ĐÃ FOCUS (> 0M)") {
        // 5. In progress (< 25m)
        TaskCard(
            model = previewTaskModel(
                id = 5L,
                title = "Ôn tập Jetpack Compose State (10/25m)",
                tag = PreviewTagStudy,
                priority = TaskPriority.MEDIUM,
                totalFocusedMinutes = 10,
                isFocusReady = false
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 6. Bonus ready (>= 25m, eligible)
        TaskCard(
            model = previewTaskModel(
                id = 6L,
                title = "Viết unit test cho ViewModel (Bonus ready)",
                tag = PreviewTagWork,
                priority = TaskPriority.HIGH,
                totalFocusedMinutes = 25,
                isFocusReady = true
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 7. Daily cap reached (>= 25m, not eligible)
        TaskCard(
            model = previewTaskModel(
                id = 7L,
                title = "Review pull request giao diện (Cap reached)",
                tag = PreviewTagWork,
                priority = TaskPriority.LOW,
                totalFocusedMinutes = 30,
                isFocusReady = false,
                completionBonusClaimed = false
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 8. Previously claimed then unchecked
        TaskCard(
            model = previewTaskModel(
                id = 8L,
                title = "Cập nhật tài liệu spec (Đã claim bonus)",
                tag = PreviewTagStudy,
                priority = TaskPriority.MEDIUM,
                totalFocusedMinutes = 25,
                completionBonusClaimed = true,
                isFocusReady = false
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 9. Overdue + đã focus (< 25m)
        TaskCard(
            model = previewTaskModel(
                id = 9L,
                title = "Trả lời email khách hàng (Overdue 10m)",
                tag = PreviewTagUrgent,
                priority = TaskPriority.HIGH,
                deadlineEpochMs = PREVIEW_PAST_DEADLINE_MS,
                totalFocusedMinutes = 10,
                isOverdue = true
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 10. Overdue + đã focus (>= 25m)
        TaskCard(
            model = previewTaskModel(
                id = 10L,
                title = "Sửa lỗi layout tablet (Overdue 30m)",
                tag = PreviewTagWork,
                priority = TaskPriority.MEDIUM,
                deadlineEpochMs = PREVIEW_PAST_DEADLINE_MS,
                totalFocusedMinutes = 30,
                isOverdue = true
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Active · Linked Timer")
@Composable
fun TaskCardActiveLinkedTimerPreview() {
    TaskPreviewSection(title = "ACTIVE · ĐANG GẮN TIMER") {
        // 11. Timer RUNNING
        TaskCard(
            model = previewTaskModel(
                id = 11L,
                title = "Thiết kế pixel art cho mèo mới (Running)",
                tag = PreviewTagPersonal,
                priority = TaskPriority.HIGH,
                totalFocusedMinutes = 10,
                isLockedByActiveTimer = true
            ),
            linkedTimer = ActiveTimerBannerState(
                status = ActiveTimerStatus.RUNNING,
                sessionMode = SessionMode.FOCUS,
                formattedRemaining = "18:42",
                linkedTaskId = 11L
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {},
            onOpenActiveFocus = {}
        )
        // 12. Timer PAUSED
        TaskCard(
            model = previewTaskModel(
                id = 12L,
                title = "Tổng hợp ghi chú họp tuần (Paused)",
                tag = PreviewTagWork,
                priority = TaskPriority.MEDIUM,
                totalFocusedMinutes = 25,
                isFocusReady = true,
                isLockedByActiveTimer = true
            ),
            linkedTimer = ActiveTimerBannerState(
                status = ActiveTimerStatus.PAUSED,
                sessionMode = SessionMode.FOCUS,
                formattedRemaining = "09:15",
                linkedTaskId = 12L
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {},
            onOpenActiveFocus = {}
        )
        // 13. Timer expired pending claim
        TaskCard(
            model = previewTaskModel(
                id = 13L,
                title = "Học từ vựng tiếng Anh (Pending claim)",
                tag = PreviewTagStudy,
                priority = TaskPriority.LOW,
                totalFocusedMinutes = 25,
                isFocusReady = true,
                isLockedByActiveTimer = true
            ),
            linkedTimer = ActiveTimerBannerState(
                status = ActiveTimerStatus.RUNNING,
                sessionMode = SessionMode.FOCUS,
                formattedRemaining = "00:00",
                isExpiredPendingClaim = true,
                linkedTaskId = 13L
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {},
            onOpenActiveFocus = {}
        )
        // 14. Locked by active timer without banner (overdue overridden by FOCUSING, button OPEN)
        TaskCard(
            model = previewTaskModel(
                id = 14L,
                title = "Gỡ lỗi build Gradle (Locked · OPEN)",
                tag = PreviewTagUrgent,
                priority = TaskPriority.HIGH,
                deadlineEpochMs = PREVIEW_PAST_DEADLINE_MS,
                totalFocusedMinutes = 15,
                isOverdue = true,
                isLockedByActiveTimer = true
            ),
            linkedTimer = null,
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {},
            onOpenActiveFocus = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 390, name = "Completed")
@Composable
fun TaskCardCompletedPreview() {
    TaskPreviewSection(title = "COMPLETED") {
        // 15. Completed, chưa focus (0m)
        TaskCard(
            model = previewTaskModel(
                id = 15L,
                title = "Đặt lịch khám sức khỏe (0m)",
                tag = PreviewTagPersonal,
                priority = TaskPriority.LOW,
                status = TaskStatus.COMPLETED,
                totalFocusedMinutes = 0,
                completionBonusClaimed = false
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 16. Completed, đã focus nhưng không nhận bonus
        TaskCard(
            model = previewTaskModel(
                id = 16L,
                title = "Dọn dẹp thư mục dự án (25m · không bonus)",
                tag = PreviewTagWork,
                priority = TaskPriority.MEDIUM,
                status = TaskStatus.COMPLETED,
                totalFocusedMinutes = 25,
                completionBonusClaimed = false
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
        // 17. Completed, đã nhận bonus
        TaskCard(
            model = previewTaskModel(
                id = 17L,
                title = "Luyện thuật toán đồ thị (Bonus claimed)",
                tag = PreviewTagStudy,
                priority = TaskPriority.HIGH,
                status = TaskStatus.COMPLETED,
                totalFocusedMinutes = 30,
                completionBonusClaimed = true
            ),
            onToggleCompletion = {},
            onEdit = {},
            onFocus = {}
        )
    }
}
