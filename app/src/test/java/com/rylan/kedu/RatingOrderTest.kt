package com.rylan.kedu

import com.rylan.kedu.data.*
import com.rylan.kedu.domain.*
import org.junit.Assert.*
import org.junit.Test

class RatingOrderTest {
    @Test fun orderedAtEveryStage() {
        for (spec in listOf("1m","2m,1m","30m","1,2,4,7,15,30","3,3,1","5256000m")) {
            val plan=Plan(name="计划",intervals=spec)
            for (stage in -1..plan.steps.size) {
                val answers=listOf(Rating.AGAIN,Rating.HARD,Rating.GOOD).map {
                    Scheduler.schedule(Card(title="题",currentStage=stage),plan,it,123L)
                }
                answers.forEach { assertEquals(123L+it.intervalMinutes*60000L,it.nextReviewAt) }
                assertTrue(answers.first().intervalMinutes>0)
                assertTrue(answers.zipWithNext().all { (a,b)->a.nextReviewAt!! < b.nextReviewAt!! })
                if(spec=="30m") assertEquals(listOf(9,18,30),answers.map { it.intervalMinutes })
            }
        }
    }
}
