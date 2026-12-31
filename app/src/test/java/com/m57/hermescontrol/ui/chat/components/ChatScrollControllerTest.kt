package com.m57.hermescontrol.ui.chat.components

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatScrollControllerTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun mockLazyListStateAtBottom(): LazyListState {
        val listState = mockk<LazyListState>(relaxed = true)
        val layoutInfo = mockk<LazyListLayoutInfo>(relaxed = true)
        val itemInfo = mockk<LazyListItemInfo>(relaxed = true)

        every { layoutInfo.totalItemsCount } returns 5
        every { layoutInfo.viewportEndOffset } returns 1000
        every { layoutInfo.afterContentPadding } returns 0
        every { itemInfo.index } returns 4
        every { itemInfo.offset } returns 800
        every { itemInfo.size } returns 100
        every { layoutInfo.visibleItemsInfo } returns listOf(itemInfo)
        every { listState.layoutInfo } returns layoutInfo

        return listState
    }

    @Test
    fun `layout growth does not pause follow but returning to bottom after user gesture resumes`() =
        runTest(testDispatcher) {
            var atBottom by mutableStateOf(true)
            val listState = mockLazyListStateAtBottom()
            val layoutInfo = listState.layoutInfo
            val itemInfo = layoutInfo.visibleItemsInfo.single()
            every { itemInfo.index } answers { if (atBottom) 4 else 3 }
            val controller = ChatScrollController(listState, backgroundScope)

            controller.observeUserScrollPosition()
            runCurrent()
            atBottom = false // A new row laid out below the viewport, not a user scroll.
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertTrue(controller.isFollowingBottom)

            controller.onUserScrollUp()
            assertFalse(controller.isFollowingBottom)
            atBottom = true
            Snapshot.sendApplyNotifications()
            runCurrent()
            assertTrue(controller.isFollowingBottom)
        }

    @Test
    fun `user upward gesture pauses smooth follow and counts new messages`() =
        runTest(testDispatcher) {
            val listState = mockLazyListStateAtBottom()
            val controller = ChatScrollController(listState, this)

            controller.onTailChanged(tailKey = "first", messageCount = 1)
            runCurrent()
            controller.onUserScrollUp()
            controller.onTailChanged(tailKey = "second", messageCount = 2)
            advanceUntilIdle()

            assertFalse(controller.isFollowingBottom)
            assertEquals(1, controller.pendingCount)
            // Already at the bottom (delta 0): smooth follow issues no coarse
            // scroll commands at all, and while paused it must not scroll.
            coVerify(exactly = 0) { listState.scrollToItem(any(), any()) }
        }

    @Test
    fun `historical jump leaves follow paused and scrolls to start`() =
        runTest(testDispatcher) {
            val listState = mockLazyListStateAtBottom()
            val controller = ChatScrollController(listState, this)

            controller.onTailChanged(tailKey = "tail", messageCount = 1)
            runCurrent()
            controller.jumpToHistoryStart()
            advanceUntilIdle()

            assertFalse(controller.isFollowingBottom)
            coVerify(exactly = 1) { listState.scrollToItem(0, any()) }
        }

    @Test
    fun `rapid tails while at bottom issue no coarse jumps`() =
        runTest(testDispatcher) {
            val listState = mockLazyListStateAtBottom()
            val controller = ChatScrollController(listState, this)

            controller.onTailChanged(tailKey = "one", messageCount = 1)
            controller.onTailChanged(tailKey = "two", messageCount = 2)
            advanceUntilIdle()

            assertTrue(controller.isFollowingBottom)
            coVerify(exactly = 0) { listState.scrollToItem(any(), any()) }
        }

    @Test
    fun `bottom follow delta is zero when the bottom is within the viewport`() {
        assertEquals(0, bottomFollowDeltaPx(900, 0, 1_000))
        assertEquals(0, bottomFollowDeltaPx(1_000, 0, 1_000))
        assertEquals(0, bottomFollowDeltaPx(900, 100, 1_000))
    }

    @Test
    fun `bottom follow delta is the overflow below the viewport`() {
        assertEquals(20, bottomFollowDeltaPx(1_020, 0, 1_000))
        assertEquals(50, bottomFollowDeltaPx(950, 100, 1_000))
    }
}
