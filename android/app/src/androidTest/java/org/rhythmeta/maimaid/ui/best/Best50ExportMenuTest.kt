package org.rhythmeta.maimaid.ui.best

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.theme.AppThemeSettings
import org.rhythmeta.maimaid.ui.theme.ColorMode
import org.rhythmeta.maimaid.ui.theme.MaimaidTheme
import top.yukonga.miuix.kmp.basic.Scaffold

/** Window popup interactions require an actual Compose host rather than a JVM-only test. */
class Best50ExportMenuTest {
    @get:Rule val compose = createComposeRule()

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun exportButtonShowsBothChoicesWithoutStartingAnExport() {
        val actions = mutableListOf<Best50ExportAction>()
        setMenuContent { actions += it }

        assertMenuClosed()
        compose.onNodeWithContentDescription(context.getString(R.string.best50_export))
            .assertIsDisplayed()
            .performClick()

        compose.onNodeWithText(context.getString(R.string.best50_save_to_gallery)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.collections_share)).assertIsDisplayed()
        compose.runOnIdle { assertTrue(actions.isEmpty()) }
    }

    @Test
    fun saveChoiceEmitsOnlySaveToGalleryAndClosesTheMenu() {
        val actions = mutableListOf<Best50ExportAction>()
        setMenuContent { actions += it }

        compose.onNodeWithContentDescription(context.getString(R.string.best50_export)).performClick()
        compose.onNodeWithText(context.getString(R.string.best50_save_to_gallery)).performClick()

        compose.runOnIdle { assertEquals(listOf(Best50ExportAction.SaveToGallery), actions) }
        assertMenuClosed()
    }

    @Test
    fun shareChoiceEmitsOnlyShareAndClosesTheMenu() {
        val actions = mutableListOf<Best50ExportAction>()
        setMenuContent { actions += it }

        compose.onNodeWithContentDescription(context.getString(R.string.best50_export)).performClick()
        compose.onNodeWithText(context.getString(R.string.collections_share)).performClick()

        compose.runOnIdle { assertEquals(listOf(Best50ExportAction.Share), actions) }
        assertMenuClosed()
    }

    @Test
    fun exportingDisablesTheButtonAndDoesNotOpenTheMenu() {
        val actions = mutableListOf<Best50ExportAction>()
        setMenuContent(exporting = true) { actions += it }

        compose.onNodeWithContentDescription(context.getString(R.string.best50_export))
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .performTouchInput { click() }

        assertMenuClosed()
        compose.runOnIdle { assertTrue(actions.isEmpty()) }
    }

    private fun setMenuContent(
        exporting: Boolean = false,
        onActionSelected: (Best50ExportAction) -> Unit,
    ) {
        compose.setContent {
            MaimaidTheme(settings = AppThemeSettings(colorMode = ColorMode.LIGHT)) {
                Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                        Best50ExportMenu(
                            exporting = exporting,
                            onActionSelected = onActionSelected,
                        )
                    }
                }
            }
        }
    }

    private fun assertMenuClosed() {
        val save = context.getString(R.string.best50_save_to_gallery)
        val share = context.getString(R.string.collections_share)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(save).fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText(share).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(save).assertDoesNotExist()
        compose.onNodeWithText(share).assertDoesNotExist()
    }
}
