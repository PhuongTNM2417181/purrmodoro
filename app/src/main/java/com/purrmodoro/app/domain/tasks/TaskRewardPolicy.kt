package com.purrmodoro.app.domain.tasks

import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.TaskBonusEvaluation
import com.purrmodoro.app.domain.model.TaskBonusIneligibilityReason
import com.purrmodoro.app.domain.model.TaskItem

class TaskRewardPolicy {

    fun evaluateCompletionBonus(
        task: TaskItem,
        completedAtEpochMs: Long,
        dailyBonusClaimedCount: Int
    ): TaskBonusEvaluation {
        if (task.completionBonusClaimed) {
            return TaskBonusEvaluation(
                isEligibleForBonus = false,
                coinsToAward = 0,
                reason = TaskBonusIneligibilityReason.ALREADY_CLAIMED
            )
        }

        if (task.deadlineEpochMs != null && completedAtEpochMs > task.deadlineEpochMs) {
            return TaskBonusEvaluation(
                isEligibleForBonus = false,
                coinsToAward = 0,
                reason = TaskBonusIneligibilityReason.OVERDUE
            )
        }

        if (task.totalFocusedMinutes < EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES) {
            return TaskBonusEvaluation(
                isEligibleForBonus = false,
                coinsToAward = 0,
                reason = TaskBonusIneligibilityReason.INSUFFICIENT_FOCUS
            )
        }

        if (dailyBonusClaimedCount >= EconomyConfig.TASK_DAILY_BONUS_CAP) {
            return TaskBonusEvaluation(
                isEligibleForBonus = false,
                coinsToAward = 0,
                reason = TaskBonusIneligibilityReason.DAILY_CAP_REACHED
            )
        }

        return TaskBonusEvaluation(
            isEligibleForBonus = true,
            coinsToAward = EconomyConfig.TASK_COMPLETION_BONUS_COINS,
            reason = TaskBonusIneligibilityReason.NONE_ELIGIBLE
        )
    }
}
