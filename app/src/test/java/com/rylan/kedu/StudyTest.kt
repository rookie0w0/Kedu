package com.rylan.kedu

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import com.rylan.kedu.data.*
import com.rylan.kedu.domain.*
import com.rylan.kedu.ui.screens.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1100dp")
class StudyTest {
    @get:Rule val ui = createComposeRule()
    private val context get() = RuntimeEnvironment.getApplication()
    private fun database(test: suspend (KeduDatabase, KeduRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(context, KeduDatabase::class.java).build()
        try {
            runBlocking(Dispatchers.IO) { test(db, KeduRepository(db, context.filesDir)) }
        } finally { db.close() }
    }

    @Test fun defaultsAreTemplates() = runBlocking {
        val plans = KeduDatabase.get(context).planDao().getAllOnce()
        assertEquals(4, plans.count { it.isTemplate })
        assertEquals(MEMORY_NAME,plans.single {it.isDefault}.name)
        assertEquals(0, plans.count { !it.isTemplate })
        assertEquals(1, plans.count { it.isDefault })
    }

    @Test fun migrationPreservesCustomPlan() = database { db, _ ->
        val sql = db.openHelper.writableDatabase
        sql.execSQL("ALTER TABLE plans RENAME TO old_plans")
        sql.execSQL("CREATE TABLE plans(id INTEGER PRIMARY KEY, name TEXT, intervals TEXT, isDefault INTEGER, createdAt INTEGER)")
        sql.execSQL("INSERT INTO plans VALUES(1,'标准曲线','1,2,4,7,15,30',1,0),(4,'期末','1,2',0,0)")
        KeduDatabase.MIGRATION_2_3.migrate(sql)
        val plans = db.planDao().getAllOnce()
        assertTrue(plans.single { it.id == 1L }.isTemplate)
        assertFalse(plans.single { it.id == 4L }.isTemplate)
    }

    @Test fun pauseRemovesDueAndReminder() = database { db, repo ->
        val plan = repo.createPlan("期末", "30分钟,12小时,1")
        val id = repo.createCard("生物", null, plan)
        val p = repo.getPlan(plan)!!
        assertEquals(1800000L, Scheduler.initialReviewAt(p, 0))
        val newCard=repo.getCard(id)!!
        val due=requireNotNull(newCard.nextReviewAt)
        assertEquals(30,Scheduler.schedule(newCard,p,Rating.GOOD,due-1).intervalMinutes)
        assertEquals(720,Scheduler.schedule(newCard,p,Rating.GOOD,due).intervalMinutes)
        assertEquals(720,Scheduler.schedule(newCard,p,Rating.GOOD,due+1).intervalMinutes)
        repo.recordReview(id, 1, 10, "GOOD")
        assertEquals(1, db.cardDao().countDueOnce(11))
        repo.updatePlan(p.copy(paused = true))
        assertEquals(0, db.cardDao().countDueOnce(11))
        assertTrue(repo.observeDueCards(11).first().isEmpty())
        repo.updatePlan(p)
        assertEquals(1, repo.observeDueCount(11).first())
        assertEquals(1, repo.daily().first().single().times)
        repo.deletePlan(plan)
        assertEquals(0, db.cardDao().countDueOnce(11))
        assertTrue(repo.observeDueCards(11).first().isEmpty())
    }

    @Test fun removeFilesOnlyAfterLastReference() = database { _, repo ->
        val file = File(context.filesDir, "pictures/${UUID.randomUUID()}")
        file.parentFile!!.mkdirs()
        file.writeText("picture")
        val card = repo.createCard("题目", null, null)
        val id = repo.addBlock(card, BlockType.IMAGE, file.name)
        repo.addBlock(card, BlockType.IMAGE, file.name)
        repo.deleteBlock(id)
        assertTrue(file.exists())
        repo.softDeleteCard(card)
        assertTrue(file.exists())
        repo.hardDeleteCard(card)
        assertFalse(file.exists())
    }

    @Test fun backupAndFailedRestore() = database { db, repo ->
        val plan = repo.createPlan("复习", "1,2")
        repo.updatePlan(repo.getPlan(plan)!!.copy(paused = true))
        val card = repo.createCard("细胞", null, plan)
        repo.recordReview(card, 1, 400, "GOOD")
        val file = File(context.cacheDir, "study-test.json")
        val uri = Uri.fromFile(file)
        BackupManager.export(context, uri, repo).getOrThrow()
        BackupManager.import(context, uri, db).getOrThrow()
        assertEquals(1, repo.logs().size)
        assertTrue(repo.getPlan(plan)!!.paused)
        file.writeText("""{"version":2,"plans":[],"cards":[{}],"tags":[]}""")
        assertTrue(BackupManager.import(context, uri, db).isFailure)
        assertEquals("细胞", repo.getCard(card)?.title)
        assertEquals(1, repo.logs().size)
    }

    @Test fun flipTwice() {
        ui.setContent { Flip(Block(cardId = 1, type = BlockType.FLIP, content = "问题一\n答案一"), false) }
        ui.onNodeWithText("答案一").assertDoesNotExist()
        ui.onNodeWithText("问题一").performClick()
        ui.onNodeWithText("答案一").assertIsDisplayed().performClick()
        ui.onNodeWithText("答案一").assertDoesNotExist()
    }

    @Test fun wordSelection() {
        var chosen = listOf<IntRange>()
        ui.setContent { WordSheet("apple pear orange", emptyList(), {}, { chosen = it }) }
        ui.onNodeWithText("apple").performClick()
        ui.onNodeWithText("orange").performClick()
        ui.onNodeWithText("设为挖空 · 2 处").performClick()
        assertEquals(listOf(0..4, 11..16), chosen)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun resizeAndMoveTape() {
        val bitmap = androidx.compose.ui.graphics.ImageBitmap(400, 300)
        var saved = Block(id = 1, cardId = 1, type = BlockType.IMAGE, content = "photo")
        ui.setContent { androidx.compose.foundation.layout.Column { TapePhoto(bitmap, saved, { saved = it }, false) } }
        val photo = ui.onNodeWithContentDescription("卡片图片")
        fun drag(x: Float, y: Float, u: Float, v: Float) = photo.performTouchInput {
            swipe(androidx.compose.ui.geometry.Offset(width*x,height*y),
                androidx.compose.ui.geometry.Offset(width*u,height*v), 250L)
        }
        fun rect() = org.json.JSONArray(saved.content.substringAfter('\n')).getJSONArray(0)
        ui.onNodeWithText("矩形").performClick()
        ui.waitForIdle()
        drag(.1f,.1f,.5f,.5f)
        ui.waitForIdle()
        assertEquals(.5, rect().getDouble(5), .015)
        ui.onNodeWithText("调整").performClick()
        ui.waitForIdle()
        drag(.5f,.5f,.7f,.7f)
        ui.waitForIdle()
        assertEquals(.7, rect().getDouble(5), .015)
        ui.waitForIdle()
        drag(.3f,.3f,.4f,.4f)
        ui.waitForIdle()
        assertEquals(.2, rect().getDouble(3), .015)
        assertEquals(.8, rect().getDouble(6), .015)
    }

    @Test fun favoriteMigrationAndViewSeparation() = database { db, repo ->
        val sql=db.openHelper.writableDatabase
        sql.execSQL("ALTER TABLE cards RENAME TO old_cards")
        sql.execSQL("CREATE TABLE cards(id INTEGER PRIMARY KEY,isFavorite INTEGER)")
        sql.execSQL("INSERT INTO cards VALUES(1,1),(2,0)")
        sql.execSQL("ALTER TABLE review_logs RENAME TO old_logs")
        sql.execSQL("CREATE TABLE review_logs(id INTEGER PRIMARY KEY,cardId INTEGER,rating TEXT,dayKey INTEGER,reviewedAt INTEGER)")
        sql.execSQL("INSERT INTO review_logs VALUES(1,1,'GOOD',20261210,1)")
        KeduDatabase.MIGRATION_4_5.migrate(sql)
        sql.query("SELECT mark,folder,completed FROM cards ORDER BY id").use {
            assertTrue(it.moveToFirst())
            assertEquals(5,it.getInt(0))
            assertEquals("",it.getString(1))
            assertEquals(0,it.getInt(2))
            assertTrue(it.moveToNext())
            assertEquals(0,it.getInt(0))
        }
        repo.logReview(1,"VIEW")
        assertEquals(2,repo.history().first().size)
        assertEquals(1,repo.daily().first().single().times)
    }

    @Test fun migrationAddsOnePracticeGuideAndKeepsOldSchedules() = database { db,repo ->
        val old=db.planDao().insert(Plan(name="标准曲线", isTemplate=true,isDefault=true))
        val id=repo.createCard("旧卡",null,old)
        val before=repo.getCard(id)
        KeduDatabase.MIGRATION_5_6.migrate(db.openHelper.writableDatabase)
        assertEquals(before,repo.getCard(id))
        assertEquals(MEMORY_NAME,db.planDao().getDefault()!!.name)
        val guide=repo.allCardsOnce().single {it.title==GUIDE_TITLE}
        assertNull(guide.planId)
        assertNull(guide.nextReviewAt)
        val detail=repo.loadDetail(guide.id)!!
        val hole=detail.clozes.single()
        assertEquals("100 ℃",detail.blocks.single {it.id==hole.blockId}.content.substring(hole.startIndex,hole.endIndex))
        assertTrue(detail.blocks.any {it.type==BlockType.FLIP})
        assertTrue(repo.observeDueCards(Long.MAX_VALUE).first().none {it.id==guide.id})
    }

    @Test fun memoryPlanFinishesAfterFourteenSuccesses() = database { db,repo ->
        KeduDatabase.MIGRATION_5_6.migrate(db.openHelper.writableDatabase)
        val plan=db.planDao().getDefault()!!
        assertEquals(listOf(0,30,720,1440,2880,4320,7200,11520),plan.steps.take(8))
        val id=repo.createCard("新卡",null,null)
        val first=repo.getCard(id)!!
        assertEquals(first.createdAt,first.nextReviewAt)
        fun delays(c:Card)=listOf(Rating.GOOD,Rating.HARD,Rating.AGAIN).map {Scheduler.schedule(c,plan,it).intervalMinutes}
        assertEquals(listOf(30,18,9),delays(first))
        assertEquals(listOf(43200,25920,12960),delays(first.copy(currentStage=9)))
        repeat(14) { i ->
            val card=repo.getCard(id)!!
            assertFalse(card.completed)
            val due=card.nextReviewAt!!
            val result=Scheduler.schedule(card,plan,Rating.GOOD,due)
            if(i<13) assertEquals(due+plan.steps[i+1]*60000L,result.nextReviewAt)
            repo.recordReview(id,result.nextStage,result.nextReviewAt,"GOOD")
        }
        assertTrue(repo.getCard(id)!!.completed)
        assertNull(repo.getCard(id)!!.nextReviewAt)
        assertTrue(repo.observeDueCards(Long.MAX_VALUE).first().isEmpty())
    }

    @Test fun customDefaultSurvivesGuideUpgrade() = database { db,repo ->
        val custom=repo.createPlan("英语","30m,1")
        repo.setDefaultPlan(custom)
        KeduDatabase.MIGRATION_5_6.migrate(db.openHelper.writableDatabase)
        assertEquals(custom,db.planDao().getDefault()!!.id)
    }
}
