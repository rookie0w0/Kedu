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
        ui.onNodeWithText("全部").performClick()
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
}
