package org.rhythmeta.maimaid.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageContentScrollStateTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun followsTheVisibleListAfterJumpsAndPageChanges() {
        val pageScroll = PageContentScrollState()
        val firstList = LazyListState()
        val secondList = LazyListState()
        val visibleList = mutableStateOf<LazyListState?>(firstList)

        compose.setContent {
            CompositionLocalProvider(LocalPageContentScrollState provides pageScroll) {
                visibleList.value?.let { state ->
                    TrackTopBarContentScroll(state)
                    LazyColumn(state = state, modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        items(20) { Spacer(Modifier.height(40.dp)) }
                    }
                }
            }
        }

        compose.runOnIdle { assertFalse(pageScroll.canScrollBackward) }
        runBlocking { withContext(Dispatchers.Main) { firstList.scrollToItem(10) } }
        compose.runOnIdle {
            assertTrue(pageScroll.canScrollBackward)
            visibleList.value = secondList
        }
        compose.runOnIdle {
            assertFalse(pageScroll.canScrollBackward)
            visibleList.value = firstList
        }
        compose.runOnIdle { assertTrue(pageScroll.canScrollBackward) }
        runBlocking { withContext(Dispatchers.Main) { firstList.scrollToItem(0) } }
        compose.runOnIdle { assertFalse(pageScroll.canScrollBackward) }

        runBlocking { withContext(Dispatchers.Main) { firstList.scrollToItem(10) } }
        compose.runOnIdle { visibleList.value = null }
        compose.runOnIdle { assertFalse(pageScroll.canScrollBackward) }
    }
}
