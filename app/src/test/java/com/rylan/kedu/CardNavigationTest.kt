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
        ui.onNodeWithText("编辑").performClick()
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
}
