package com.purrmodoro.app.domain.tasks

import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.domain.model.TaskValidationException

class TaskValidator {

    fun validateTitle(rawTitle: String): Result<String> {
        val trimmed = rawTitle.trim()
        return when {
            trimmed.isEmpty() ->
                Result.failure(TaskValidationException(TaskValidationError.BlankTitle))
            trimmed.length > MAX_TITLE_LENGTH ->
                Result.failure(TaskValidationException(TaskValidationError.TitleTooLong(MAX_TITLE_LENGTH)))
            else -> Result.success(trimmed)
        }
    }

    fun validateDeadlineOnSave(
        newDeadlineEpochMs: Long?,
        previousDeadlineEpochMs: Long?,
        nowEpochMs: Long
    ): Result<Long?> {
        if (newDeadlineEpochMs == null) {
            return Result.success(null)
        }
        if (previousDeadlineEpochMs != null && newDeadlineEpochMs == previousDeadlineEpochMs) {
            return Result.success(newDeadlineEpochMs)
        }
        if (newDeadlineEpochMs <= nowEpochMs) {
            return Result.failure(TaskValidationException(TaskValidationError.PastDeadline))
        }
        return Result.success(newDeadlineEpochMs)
    }

    fun validateTagInput(
        rawName: String,
        rawColorHex: String,
        existingTags: List<Tag>,
        editingTagId: Long? = null
    ): Result<Pair<String, String>> {
        val trimmedName = rawName.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(TaskValidationException(TaskValidationError.BlankTagName))
        }
        if (trimmedName.length > MAX_TAG_NAME_LENGTH) {
            return Result.failure(
                TaskValidationException(TaskValidationError.TagNameTooLong(MAX_TAG_NAME_LENGTH))
            )
        }
        val isDuplicate = existingTags.any { existing ->
            existing.tagId != editingTagId &&
                existing.name.trim().equals(trimmedName, ignoreCase = true)
        }
        if (isDuplicate) {
            return Result.failure(TaskValidationException(TaskValidationError.DuplicateTagName))
        }

        val trimmedHex = rawColorHex.trim()
        if (!HEX_COLOR_REGEX.matches(trimmedHex)) {
            return Result.failure(TaskValidationException(TaskValidationError.InvalidTagColorHex))
        }

        return Result.success(trimmedName to trimmedHex.uppercase())
    }

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_TAG_NAME_LENGTH = 30
        private val HEX_COLOR_REGEX = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
    }
}
