package com.rylan.kedu.domain

import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Plan

/** 复习自评结果 */
enum class Rating {
    /** 忘记了：重置到第一档，明天再来 */
    AGAIN,

    /** 模糊：间隔缩短，不推进档位 */
    HARD,

    /** 记得：正常推进到下一档 */
    GOOD,

    /** 太简单：跳过一档 */
    EASY,
}

/** 一次复习后计算出的新状态 */
data class ReviewOutcome(
    val nextStage: Int,
    val nextReviewAt: Long?,
    /** 距离下次复习的分钟数，用于界面展示 */
    val intervalMinutes: Int,
)

object Scheduler {
    private val defaults = listOf(1, 2, 4, 7, 15, 30).map { it * 1440 }

    fun schedule(card: Card, plan: Plan?, rating: Rating, now: Long = System.currentTimeMillis()): ReviewOutcome {
        val steps = plan?.steps ?: defaults
        val stage = card.currentStage.coerceIn(steps.indices)
        val next = when (rating) {
            Rating.GOOD -> stage + 1
            Rating.EASY -> stage + 2
            Rating.HARD -> stage
            Rating.AGAIN -> 0
        }.coerceAtMost(steps.lastIndex)
        val minutes = when (rating) {
            Rating.AGAIN -> minOf(1440, steps.first())
            Rating.HARD -> if (steps[stage] == 1440) 14 * 60 else maxOf(1, steps[stage] * 3 / 5)
            else -> steps[next]
        }
        return ReviewOutcome(next, now + minutes * 60000L, minutes)
    }

    fun initialReviewAt(plan: Plan?, now: Long = System.currentTimeMillis()) =
        now + (plan?.steps ?: defaults).first() * 60000L
}
