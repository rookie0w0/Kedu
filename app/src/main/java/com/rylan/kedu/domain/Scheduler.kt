package com.rylan.kedu.domain

import com.rylan.kedu.data.Card
import com.rylan.kedu.data.Plan

/** 复习自评结果 */
enum class Rating {
    /** 忘记了：重置到第一档，优先复习 */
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
        if (steps.first()==0) {
            val stage=card.currentStage.coerceIn(steps.indices)
            val target=(stage+1).coerceAtMost(steps.lastIndex)
            val good=steps[target].coerceAtLeast(3)
            val hard=(good*6/10).coerceIn(2,good-1)
            val next=when(rating) {
                Rating.AGAIN -> 0
                Rating.HARD -> stage
                Rating.GOOD -> target
                Rating.EASY -> (target+1).coerceAtMost(steps.lastIndex)
            }
            if(stage==steps.lastIndex && rating in listOf(Rating.GOOD,Rating.EASY))
                return ReviewOutcome(stage,null,0)
            val minutes=when(rating) {
                Rating.AGAIN -> hard/2
                Rating.HARD -> hard
                Rating.GOOD -> good
                Rating.EASY -> maxOf(good,steps[next])
            }
            return ReviewOutcome(next,now+minutes*60000L,minutes)
        }
        val stage = card.currentStage.coerceIn(steps.indices)
        // An early first success starts the first interval rather than skipping it.
        val early = card.reviewCount == 0 && stage == 0 && (card.nextReviewAt ?: now) > now
        val remembered = if (early) 0 else minOf(stage + 1, steps.lastIndex)
        val next = when (rating) {
            Rating.GOOD -> remembered
            Rating.EASY -> remembered + 1
            Rating.HARD -> stage
            Rating.AGAIN -> 0
        }.coerceAtMost(steps.lastIndex)
        // Whole minutes require at least three distinct positive slots.
        val good = steps[remembered].coerceAtLeast(3)
        val hard = (if (steps[stage] == 1440) 840 else steps[stage] * 3 / 5)
            .coerceIn(2, good - 1)
        val minutes = when (rating) {
            Rating.AGAIN -> minOf(hard / 2, steps.first(), 1440)
            Rating.HARD -> hard
            Rating.GOOD -> good
            Rating.EASY -> maxOf(good, steps[next])
        }
        return ReviewOutcome(next, now + minutes * 60000L, minutes)
    }

    fun initialReviewAt(plan: Plan?, now: Long = System.currentTimeMillis()) =
        now + (plan?.steps ?: defaults).first() * 60000L
}
