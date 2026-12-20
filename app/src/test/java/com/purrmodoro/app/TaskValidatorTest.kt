package com.purrmodoro.app

import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.domain.model.TaskValidationException
import com.purrmodoro.app.domain.tasks.TaskValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskValidatorTest {

    private val validator = TaskValidator()

    @Test
    fun validateTitleAcceptsTrimmedVietnameseWithinBounds() {
        val result = validator.validateTitle("  Đồ án tốt nghiệp — Tối ưu hóa SQLite  ")
        assertTrue(result.isSuccess)
        assertEquals("Đồ án tốt nghiệp — Tối ưu hóa SQLite", result.getOrNull())

        val exactMax = "ă".repeat(TaskValidator.MAX_TITLE_LENGTH)
        assertEquals(exactMax, validator.validateTitle(exactMax).getOrNull())
    }

    @Test
    fun validateTitleRejectsBlankAndTooLong() {
        val blankError = (validator.validateTitle("   ").exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.BlankTitle, blankError)

        val tooLong = "a".repeat(TaskValidator.MAX_TITLE_LENGTH + 1)
        val tooLongError = (validator.validateTitle(tooLong).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.TitleTooLong(TaskValidator.MAX_TITLE_LENGTH), tooLongError)
    }

    @Test
    fun validateDeadlineRejectsNewPastDeadlineButAllowsUnchangedOverdueOrClear() {
        val now = 10_000L

        assertNull(validator.validateDeadlineOnSave(null, previousDeadlineEpochMs = 5_000L, nowEpochMs = now).getOrThrow())
        assertEquals(10_001L, validator.validateDeadlineOnSave(10_001L, previousDeadlineEpochMs = null, nowEpochMs = now).getOrThrow())

        // Keeping an already-overdue deadline unchanged while editing other fields is valid
        assertEquals(5_000L, validator.validateDeadlineOnSave(5_000L, previousDeadlineEpochMs = 5_000L, nowEpochMs = now).getOrThrow())

        // Setting or changing deadline to <= now is rejected
        val equalNowError = (validator.validateDeadlineOnSave(now, previousDeadlineEpochMs = null, nowEpochMs = now).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.PastDeadline, equalNowError)

        val changedPastError = (validator.validateDeadlineOnSave(6_000L, previousDeadlineEpochMs = 5_000L, nowEpochMs = now).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.PastDeadline, changedPastError)
    }

    @Test
    fun validateTagInputEnforcesUniquenessBoundsAndHexFormat() {
        val existing = listOf(
            Tag(tagId = 1L, name = "Work", customColorHex = "#3E7CB1"),
            Tag(tagId = 2L, name = "Đồ án", customColorHex = "#C85A32")
        )

        val valid = validator.validateTagInput("  Học tập  ", " #5e9a7e ", existing).getOrThrow()
        assertEquals("Học tập" to "#5E9A7E", valid)

        val validArgb = validator.validateTagInput("Deep Work", "#ff3e7cb1", existing).getOrThrow()
        assertEquals("Deep Work" to "#FF3E7CB1", validArgb)

        // Updating same tag with different casing is allowed
        val selfRename = validator.validateTagInput("work", "#3E7CB1", existing, editingTagId = 1L).getOrThrow()
        assertEquals("work" to "#3E7CB1", selfRename)

        // Case-insensitive duplicate on a different tag is rejected
        val dupError = (validator.validateTagInput("  WORK ", "#C85A32", existing).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.DuplicateTagName, dupError)

        val blankError = (validator.validateTagInput("  ", "#C85A32", existing).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.BlankTagName, blankError)

        val longError = (validator.validateTagInput("a".repeat(31), "#C85A32", existing).exceptionOrNull() as? TaskValidationException)?.error
        assertEquals(TaskValidationError.TagNameTooLong(30), longError)

        listOf("C85A32", "#12345", "#GGGGGG", "#1234567", "").forEach { badHex ->
            val hexError = (validator.validateTagInput("Valid", badHex, existing).exceptionOrNull() as? TaskValidationException)?.error
            assertEquals("Expected InvalidTagColorHex for '$badHex'", TaskValidationError.InvalidTagColorHex, hexError)
        }
    }
}
