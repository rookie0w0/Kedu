package com.rylan.kedu

import com.rylan.kedu.data.*
import com.rylan.kedu.domain.TagTree
import com.rylan.kedu.ui.screens.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LibraryTest {
    @Test fun masksNeverExposeHiddenText() {
        val block=Block(cardId=1,content="甲乙丙丁")
        assertEquals("甲＿＿丁",excerpt(block,listOf(Cloze(blockId=1,startIndex=1,endIndex=3))))
        assertEquals("甲",excerpt(block.copy(type=BlockType.FLIP,content="甲\n乙"),emptyList()))
    }

    @Test fun subtreeAndMixedConditions() {
        val tree=TagTree(listOf(Tag(1,"医学"),Tag(2,"生理",parentId=1)))
        val c=Card(title="心脏",tagId=2,folder="期末",mark=5)
        val f=Criteria(5,"期末",1,"无计划")
        assertTrue(f.accepts(c,tree,emptyMap()))
        assertFalse(f.accepts(c.copy(completed=true),tree,emptyMap()))
        assertTrue(f.copy(any=true).accepts(c.copy(completed=true),tree,emptyMap()))
        assertEquals("暂停复习",c.copy(planId=4).status(mapOf(4L to Plan(4,"计划",paused=true))))
    }

    @Test fun weekStart() {
        val sunday=LocalDate.of(2026,12,13)
        assertEquals(0,calendarOffset(sunday,false))
        assertEquals(6,calendarOffset(sunday,true))
        assertEquals(0,calendarOffset(sunday.plusDays(1),true))
    }
}
