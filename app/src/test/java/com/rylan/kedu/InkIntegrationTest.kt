package com.rylan.kedu

import android.os.SystemClock
import android.view.*
import android.view.MotionEvent.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.rylan.kedu.data.*
import com.rylan.kedu.domain.*
import com.rylan.kedu.ui.screens.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="w800dp-h1100dp")
class InkIntegrationTest {
    @get:Rule val ui=createComposeRule()

    @Test fun stylusTapWithFivePixelDrift() {
        lateinit var view: View
        var taps=0
        ui.setContent {
            view=LocalView.current
            Box(Modifier.fillMaxSize().inkInput("复习",tap={_,_-> taps++},draw={_,_,_->},erase={_,_->}))
        }
        ui.runOnIdle {
            val now=SystemClock.uptimeMillis()
            listOf(ACTION_DOWN,ACTION_MOVE,ACTION_UP).forEachIndexed { i,action ->
                val prop=PointerProperties().apply { id=0; toolType=TOOL_TYPE_STYLUS }
                val coords=PointerCoords().apply { x=120f+i*2.5f; y=120f; pressure=.6f }
                val e=obtain(now,now+i*12,action,1,arrayOf(prop),arrayOf(coords),0,0,1f,1f,1,0,InputDevice.SOURCE_STYLUS,0)
                try {view.dispatchTouchEvent(e)} finally {e.recycle()}
            }
        }
        assertEquals(1,taps)
    }

    @Test fun writeOverCard() {
        ui.setContent { CardPaper(Modifier.fillMaxSize(),true) { androidx.compose.material3.Text("题目") } }
        val paper=ui.onNodeWithContentDescription("卡面笔迹")
        paper.performTouchInput { swipe(centerLeft,centerRight) }
        paper.assert(hasStateDescription("1 笔"))
        ui.onNodeWithText("撤销").performClick()
        paper.assert(hasStateDescription("0 笔"))
    }

    @Test fun drawingToPng() {
        val session=ScratchSession()
        ui.setContent { ScratchPad(true,true,session,board=true) }
        ui.onNodeWithContentDescription("草稿纸").performTouchInput { swipe(centerLeft,centerRight) }
        val file=File.createTempFile("board",".png")
        try {
            renderBoard(session,file)
            val image=android.graphics.BitmapFactory.decodeFile(file.path)
            assertEquals(2048,maxOf(image.width,image.height))
            assertNotEquals(android.graphics.Color.WHITE,image.getPixel(image.width/2,image.height/2))
        } finally {file.delete()}
    }

    @Test fun photoNoteSurvivesTapeClear() {
        var block=Block(cardId=1,type=BlockType.IMAGE,content="photo")
        val image=ImageBitmap(500,300)
        ui.setContent { Column { TapePhoto(image,block,{block=it},false) } }
        ui.onNodeWithText("标注").performClick()
        ui.onNodeWithContentDescription("卡片图片").performTouchInput {swipe(centerLeft,centerRight)}
        assertTrue(block.content.contains("标注"))
        ui.onNodeWithText("矩形").performClick()
        ui.onNodeWithContentDescription("卡片图片").performTouchInput {swipe(topLeft,bottomRight)}
        assertTrue(block.content.contains("矩形"))
        ui.onNodeWithText("清空胶带").performClick()
        assertTrue(block.content.contains("标注"))
        assertFalse(block.content.contains("矩形"))
    }

    @Test fun fourteenHours() {
        val outcome=Scheduler.schedule(Card(title="复习"),Plan(name="计划"),Rating.HARD,0)
        assertEquals(840,outcome.intervalMinutes)
        assertEquals(50400000L,outcome.nextReviewAt)
    }

    @Test fun calendarStacksById() {
        val date=java.time.LocalDate.now()
        val key=date.year*10000+date.monthValue*100+date.dayOfMonth
        val card=Card(id=3,title="同一张卡",planId=2,nextReviewAt=System.currentTimeMillis())
        val logs=List(3) { ReviewLog(cardId=3,rating="GOOD",dayKey=key) }
        ui.setContent { StudyMonth(listOf(card),logs,mapOf(2L to Plan(2,"计划")),false,false,{}) }
        ui.onNodeWithText("同一张卡").assertExists()
        ui.onNodeWithText("已复习 3 次").assertExists()
        ui.onNodeWithText("待复习").assertExists()
    }

    @Test fun mixedDropOnlyAcceptsProviderUris() {
        val uri=android.net.Uri.parse("content://photos/screenshot")
        val clip=android.content.ClipData.newRawUri("截图",uri)
        clip.addItem(android.content.ClipData.Item(android.net.Uri.parse("file:///data/private")))
        clip.addItem(android.content.ClipData.Item("text"))
        assertEquals(listOf(uri),clip.imageUris())
    }
}
