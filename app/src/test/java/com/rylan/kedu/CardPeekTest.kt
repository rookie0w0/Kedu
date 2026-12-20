package com.rylan.kedu

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.rylan.kedu.ui.KeduViewModel
import com.rylan.kedu.ui.screens.CardPeek
import kotlinx.coroutines.*
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1100dp")
class CardPeekTest {
    @get:Rule val ui = createComposeRule()

    @Test fun interactWithoutEnteringEditor() {
        val vm = KeduViewModel(RuntimeEnvironment.getApplication())
        val id = runBlocking(Dispatchers.IO) {
            val id = vm.repo.createCard("天文问答", null, null)
            val block = vm.repo.loadDetail(id)!!.blocks.first()
            vm.repo.updateBlock(block.copy(content = "地球绕太阳"))
            vm.repo.addCloze(block.id, 3, 5)
            id
        }
        var closed = false
        ui.setContent { CardPeek(vm, id, { closed = true }) }
        ui.waitUntil(5000) { ui.onAllNodesWithContentDescription("更多").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("天文问答").assertIsDisplayed()
        ui.onNodeWithText("地球绕太阳").assertDoesNotExist()
        ui.onNodeWithContentDescription("更多").performClick()
        ui.onNodeWithText("揭示答案").performClick()
        ui.onNodeWithText("地球绕太阳").assertIsDisplayed()
        ui.onNodeWithContentDescription("更多").performClick()
        ui.onNodeWithText("全部盖回").performClick()
        ui.onNodeWithText("地球绕太阳").assertDoesNotExist()
        ui.onNodeWithContentDescription("更多").performClick()
        ui.onNodeWithText("草稿").performClick()
        ui.onNodeWithContentDescription("草稿纸").assertIsDisplayed()
        ui.onNodeWithContentDescription("关闭卡片").performClick()
        ui.waitForIdle()
        Assert.assertTrue(closed)
    }
}
