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
    /** 距离下次复习的天数，用于界面展示 */
    val intervalDays: Int,
)

/**
 * 艾宾浩斯复习调度算法。
 *
 * 计划的 intervals 是「第几天复习」的列表，例如 [1,2,4,7,15,30]。
 * currentStage 表示已经完成了第几档（0 表示还没复习过第一档）。
 *
 * 评分对 stage 的影响：
 * - GOOD：stage + 1，按计划下一档的天数安排
 * - EASY：stage + 2，跳一档
 * - HARD：stage 不变，天数额外缩短（×0.6，至少 1 天）
 * - AGAIN：stage 归 0，明天再来
 */
object Scheduler {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun schedule(
        card: Card,
        plan: Plan?,
        rating: Rating,
        now: Long = System.currentTimeMillis(),
    ): ReviewOutcome {
        val intervals = plan?.intervalList ?: DEFAULT_INTERVALS
        val lastIndex = intervals.lastIndex

        val nextStage = when (rating) {
            Rating.GOOD -> (card.currentStage + 1).coerceAtMost(lastIndex)
            Rating.EASY -> (card.currentStage + 2).coerceAtMost(lastIndex)
            Rating.HARD -> card.currentStage.coerceAtMost(lastIndex)
            Rating.AGAIN -> 0
        }

        // 该档位的目标天数
        val targetDays = intervals.getOrElse(nextStage) { intervals.last() }

        val days = when (rating) {
            // 忘记：明天必须再来
            Rating.AGAIN -> 1
            // 模糊：比目标短一些，但至少 1 天
            Rating.HARD -> maxOf(1, (targetDays * 0.6).toInt())
            else -> targetDays
        }

        // 是否已走完整个计划：走完后按最后一档的天数循环，不再推进 stage
        val finished = card.currentStage >= lastIndex &&
            (rating == Rating.GOOD || rating == Rating.EASY)

        return ReviewOutcome(
            nextStage = if (finished) lastIndex else nextStage,
            nextReviewAt = now + days * DAY_MS,
            intervalDays = days,
        )
    }

    /**
     * 新建卡片时的首次复习时间：
     * 默认按计划的第 0 档安排（通常是 1 天后）。
     */
    fun initialReviewAt(plan: Plan?, now: Long = System.currentTimeMillis()): Long {
        val intervals = plan?.intervalList ?: DEFAULT_INTERVALS
        val first = intervals.firstOrNull() ?: 1
        return now + first * DAY_MS
    }

    val DEFAULT_INTERVALS = listOf(1, 2, 4, 7, 15, 30)
}
