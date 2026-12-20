package com.rylan.kedu

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.rylan.kedu.ui.KeduViewModel
import kotlinx.coroutines.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1100dp")
class CardNavigationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun openFromListEditAndReturn() {
        val vm = KeduViewModel(ui.activity.application)
        runBlocking(Dispatchers.IO) {
            vm.repo.createCard("列表交互测试", null, null)
        }
        fun awaitCard() = ui.waitUntil(5000) {
            ui.onAllNodesWithContentDescription("关闭卡片").fetchSemanticsNodes().isNotEmpty()
        }
        ui.waitUntil(5000) { ui.onAllNodesWithText("列表交互测试").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("列表交互测试").performClick()
        awaitCard()
        ui.onNodeWithText("编辑卡片").assertDoesNotExist()
        ui.onNodeWithContentDescription("编辑").performClick()
        ui.onNodeWithText("编辑卡片").assertIsDisplayed()
        ui.onNodeWithContentDescription("返回").performClick()
        awaitCard()
        ui.onNodeWithContentDescription("关闭卡片").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("列表交互测试").assertIsDisplayed()
    }

    @Test @Config(qualifiers="w390dp-h844dp",sdk=[36])
    fun phoneActivityAndFilters() {
        ui.onNodeWithContentDescription("今日").performClick()
        ui.onNodeWithText("没有待复习卡片").assertIsDisplayed()
        ui.onNodeWithContentDescription("统计").performClick()
        ui.onNodeWithText("今日成果").assertIsDisplayed()
        ui.onNodeWithContentDescription("日历").performClick()
        ui.onNodeWithContentDescription("下个月").performClick()
        ui.onNodeWithContentDescription("过滤条件").performClick()
        ui.onNodeWithText("红色").performClick()
        ui.onNodeWithText("应用筛选").performClick()
        ui.onNodeWithText("清除").assertIsDisplayed()
        ui.onNodeWithContentDescription("搜索").performClick()
        ui.onNodeWithText("搜索卡片").assertIsDisplayed()
        ui.onNodeWithContentDescription("关闭搜索").performClick()
        ui.onNodeWithContentDescription("上个月").assertIsDisplayed()
    }

    @Test fun markThenFilter() {
        val vm = KeduViewModel(ui.activity.application)
        runBlocking(Dispatchers.IO) {
            vm.repo.createCard("基础卡", null, 0)
            vm.repo.createCard("重点卡", null, 0)
        }
        ui.waitUntil(5000) { ui.onAllNodesWithText("重点卡").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("重点卡").performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription("卡片信息").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription("卡片信息").performClick()
        ui.onNodeWithText("蓝色").performClick()
        ui.onNodeWithText("保存").performClick()
        ui.onNodeWithContentDescription("关闭卡片").performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription("蓝色").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription("过滤条件").performClick()
        ui.onNodeWithText("蓝色").performClick()
        ui.onNodeWithText("应用筛选").performClick()
        ui.onNodeWithText("重点卡").assertIsDisplayed()
        ui.onNodeWithText("基础卡").assertDoesNotExist()
    }

    @Test @Config(qualifiers="w1280dp-h800dp-land",sdk=[36])
    fun tabletEditorPreviewAndScratch() {
        val vm = KeduViewModel(ui.activity.application)
        runBlocking(Dispatchers.IO) { vm.repo.createCard("平板编辑", null, 0) }
        ui.waitUntil(5000) { ui.onAllNodesWithText("平板编辑").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("平板编辑").performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription("编辑").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription("编辑").performClick()
        ui.onNodeWithText("实时预览").assertIsDisplayed()
        ui.waitUntil(5000) { ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size == 2 }
        val body = ui.onAllNodes(hasSetTextAction())[1]
        body.performClick().performTextInput("春天到了")
        ui.waitUntil(5000) { ui.onAllNodesWithText("春天到了").fetchSemanticsNodes().size >= 2 }
        body.performTextInputSelection(androidx.compose.ui.text.TextRange(0,2))
        ui.onNodeWithText("挖空").performClick()
        ui.waitUntil(5000) { ui.onAllNodesWithText("揭示答案").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("揭示答案").performClick()
        ui.onNodeWithText("全部盖回").assertIsDisplayed()
        ui.onNodeWithText("手写草稿").performClick()
        val paper=ui.onNodeWithContentDescription("草稿纸")
        val before = paper.fetchSemanticsNode().boundsInRoot.width
        ui.onNodeWithContentDescription("调整分栏宽度").performTouchInput {
            swipe(center,center.copy(x=center.x - 120f))
        }
        Assert.assertTrue(paper.fetchSemanticsNode().boundsInRoot.width > before)
        paper.assertIsDisplayed().performTouchInput { swipe(centerLeft,centerRight) }
        paper.assert(hasStateDescription("1 笔"))
        ui.onNodeWithText("收起").performClick()
        paper.assertDoesNotExist()
        ui.onNodeWithText("打开侧栏").performClick()
        paper.assert(hasStateDescription("1 笔"))
        ui.onNodeWithText("实时预览").performClick()
        ui.onNodeWithContentDescription("添加块").performClick()
        ui.onNodeWithText("公式").assertExists()
    }

    @Test @Config(qualifiers="w390dp-h844dp",sdk=[36])
    fun todayReturnsToSameTabAndPersistsRating() {
        val vm=KeduViewModel(ui.activity.application)
        val id=runBlocking(Dispatchers.IO) {
            val plan=vm.repo.createPlan("短时","30分钟")
            val id=vm.repo.createCard("今日卡片",null,plan)
            vm.repo.updateCard(vm.repo.getCard(id)!!.copy(nextReviewAt=1L))
            val body=vm.repo.loadDetail(id)!!.blocks.first()
            vm.repo.updateBlock(body.copy(content="只读内容"))
            id
        }
        ui.onNodeWithContentDescription("今日").performClick()
        try {
            fun open() {
                ui.waitUntil(5000){ui.onAllNodesWithText("今日卡片").fetchSemanticsNodes().size==1}
                ui.onNodeWithText("今日卡片").performClick()
                ui.waitUntil(5000){ui.onAllNodesWithContentDescription("关闭卡片").fetchSemanticsNodes().isNotEmpty()}
                ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            }
            open()
            ui.onNodeWithContentDescription("计时器").performClick()
            ui.onNodeWithText("查看用时").assertIsDisplayed()
            ui.onNodeWithText("关闭计时").performClick()
            ui.onNodeWithContentDescription("计时器").performClick()
            ui.onNodeWithText("开启计时").performClick()
            ui.onNodeWithContentDescription("标记").performClick()
            ui.onNodeWithText("红色").performClick()
            ui.onNodeWithContentDescription("关闭卡片").performClick()
            ui.waitForIdle()
            ui.onNodeWithText("今日").assertIsDisplayed()
            open()
            ui.onNodeWithContentDescription("编辑").performClick()
            ui.onNodeWithContentDescription("完成编辑").performClick()
            ui.onNodeWithContentDescription("关闭卡片").assertIsDisplayed()
            val start=System.currentTimeMillis()
            ui.onNodeWithText("模糊").performClick()
            ui.waitUntil(5000) {runBlocking(Dispatchers.IO){vm.repo.getCard(id)!!.reviewCount==1}}
            val saved=runBlocking(Dispatchers.IO){vm.repo.getCard(id)!!}
            Assert.assertEquals(1,saved.mark)
            Assert.assertTrue(saved.nextReviewAt!! in (start+1080000)..(System.currentTimeMillis()+1080000))
        } finally {
            runBlocking(Dispatchers.IO) {
                val plan=vm.repo.getCard(id)?.planId
                vm.repo.hardDeleteCard(id)
                if(plan!=null) vm.repo.deletePlan(plan)
            }
        }
    }

    @Test @Config(qualifiers="w390dp-h844dp",sdk=[36])
    fun plusStartsFocusedEditorAndEmptyExitDoesNotCreateCard() {
        val vm=KeduViewModel(ui.activity.application)
        fun ids()=runBlocking(Dispatchers.IO){ vm.repo.allCardsOnce().map {it.id}.toSet() }
        val initial=ids()
        fun start() {
            ui.onNodeWithContentDescription("新建卡片").performClick()
            ui.waitUntil(5000){ui.onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().size==1}
            ui.onAllNodes(hasSetTextAction()).assertCountEquals(1)
            ui.onNodeWithText("创建").assertDoesNotExist()
        }
        start()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitUntil(5000){ids()==initial && ui.onAllNodesWithContentDescription("完成编辑").fetchSemanticsNodes().isEmpty()}
        start()
        val draft=runBlocking(Dispatchers.IO){vm.repo.allCardsOnce().single {it.id !in initial}}
        Assert.assertNull(draft.nextReviewAt)
        ui.onNode(hasSetTextAction() and isFocused()).performTextInput("直接新建测试")
        val savedAt=System.currentTimeMillis()
        ui.onNodeWithContentDescription("完成编辑").performClick()
        ui.waitUntil(5000){ui.onAllNodesWithContentDescription("完成编辑").fetchSemanticsNodes().isEmpty()}
        ui.onNodeWithText("直接新建测试").assertIsDisplayed()
        runBlocking(Dispatchers.IO) {
            val saved=vm.repo.getCard(draft.id)!!
            val plan=vm.repo.getPlan(saved.planId!!)!!
            Assert.assertTrue(saved.nextReviewAt!! >= com.rylan.kedu.domain.Scheduler.initialReviewAt(plan,savedAt))
            vm.repo.hardDeleteCard(draft.id)
        }
    }
}
