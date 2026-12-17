package com.purrmodoro.app.domain.model

enum class TaskPriority {
    HIGH,
    MEDIUM,
    LOW
}

enum class TaskStatus {
    ACTIVE,
    COMPLETED
}

enum class TaskFilter {
    ALL,
    ACTIVE,
    COMPLETED
}

enum class TaskBonusIneligibilityReason {
    NONE_ELIGIBLE,
    ALREADY_CLAIMED,
    OVERDUE,
    INSUFFICIENT_FOCUS,
    DAILY_CAP_REACHED
}

data class Tag(
    val tagId: Long,
    val name: String,
    val customColorHex: String
)

data class TaskItem(
    val taskId: Long,
    val title: String,
    val tag: Tag?,
    val priority: TaskPriority,
    val deadlineEpochMs: Long?,
    val status: TaskStatus,
    val totalFocusedMinutes: Int,
    val completionBonusClaimed: Boolean,
    val bonusClaimedDate: String?,
    val createdTimeEpochMs: Long,
    val completedTimeEpochMs: Long?
) {
    fun isOverdueAt(nowEpochMs: Long): Boolean =
        status == TaskStatus.ACTIVE && deadlineEpochMs != null && nowEpochMs > deadlineEpochMs
}

data class TaskBonusEvaluation(
    val isEligibleForBonus: Boolean,
    val coinsToAward: Int,
    val reason: TaskBonusIneligibilityReason
)

data class TaskCompletionResult(
    val task: TaskItem,
    val coinsAwarded: Int,
    val ineligibilityReason: TaskBonusIneligibilityReason?,
    val updatedDailyBonusCount: Int
)

data class ActiveTimerLinkState(
    val isTimerActive: Boolean,
    val linkedTaskId: Long?
)

sealed interface TaskValidationError {
    data object BlankTitle : TaskValidationError
    data class TitleTooLong(val max: Int = 120) : TaskValidationError
    data object PastDeadline : TaskValidationError
    data object BlankTagName : TaskValidationError
    data class TagNameTooLong(val max: Int = 30) : TaskValidationError
    data object DuplicateTagName : TaskValidationError
    data object InvalidTagColorHex : TaskValidationError
}

class TaskValidationException(
    val error: TaskValidationError
) : IllegalArgumentException("Task validation failed: $error")

object TagColorPalette {
    val swatches: List<String> = listOf(
        "#C85A32", // Terracotta
        "#5E9A7E", // Sage
        "#E6A119", // Honey
        "#7B61B8", // Lavender
        "#3E7CB1", // Slate Blue
        "#B85D7A", // Berry
        "#6B8E4E", // Olive
        "#7A6A5F"  // Mocha
    )
    const val DEFAULT_HEX = "#C85A32"
}
