package org.rhythmeta.maimaid

import android.view.KeyEvent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.rhythmeta.maimaid.core.data.ProfileRepository
import org.rhythmeta.maimaid.core.database.MaimaidDatabase
import org.rhythmeta.maimaid.core.database.UserProfileEntity
import org.rhythmeta.maimaid.ui.MainUiState
import org.rhythmeta.maimaid.ui.home.HomeScreen
import org.rhythmeta.maimaid.ui.home.ProfileRatingBadgeTag
import org.rhythmeta.maimaid.ui.theme.AppThemeSettings
import org.rhythmeta.maimaid.ui.theme.MaimaidTheme
import top.yukonga.miuix.kmp.basic.Scaffold

class HomeProfileSwitcherTest {
    @get:Rule val compose = createComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as MaimaidApplication
    private val database = Room.inMemoryDatabaseBuilder(app, MaimaidDatabase::class.java).build()
    private val repository = ProfileRepository(database.profileDao(), "Default")
    private val first = UserProfileEntity(
        "one", "A long home profile name that must keep its layout", "jp",
        isActive = true, createdAt = 1, plate = "Profile title",
    )
    private val second = UserProfileEntity("two", "Other profile", "cn", isActive = false, createdAt = 2)
    private var edits = 0

    @After fun closeDatabase() = database.close()

    @Test fun longPressAndButtonOpenTheSameSwitcherAndSelectionPersists() {
        showHome(first, second)
        val labels = listOf(first.name, requireNotNull(first.plate), app.getString(R.string.server_jp))
        val initialBounds = labels.map { label ->
            compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        }

        compose.onNodeWithText(first.name).performTouchInput { longClick() }
        compose.onNodeWithContentDescription(app.getString(R.string.profile_active)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.profile_active)).assertDoesNotExist()
        val switcher = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, app.getString(R.string.home_profile_switch))
        val expandedBounds = labels.map { label ->
            compose.onNode(hasText(label) and hasAnyAncestor(switcher), useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
        }
        assertEquals(initialBounds, expandedBounds)
        compose.onNodeWithText(second.name).assertIsDisplayed()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.onNodeWithText(second.name).assertDoesNotExist()
        compose.onNodeWithText(first.name).assertIsDisplayed()

        compose.onNodeWithContentDescription(app.getString(R.string.home_profile_switch)).performTouchInput { click() }
        compose.onNodeWithText(second.name).assertIsDisplayed()
        compose.onRoot().performTouchInput { click(percentOffset(0.5f, 0.85f)) }
        compose.onNodeWithText(second.name).assertDoesNotExist()

        compose.onNodeWithText(first.name).performTouchInput { longClick() }
        val switchButton = hasContentDescription(app.getString(R.string.home_profile_switch))
        val option = compose.onNodeWithText(second.name)
        val compact = option.fetchSemanticsNode().boundsInRoot
        val flyingCard = compose.onNode(hasText(second.name) and switchButton and hasAnyAncestor(switcher))
        val flyingStart: androidx.compose.ui.geometry.Rect
        val flyingMiddle: androidx.compose.ui.geometry.Rect
        val flyingNearEnd: androidx.compose.ui.geometry.Rect
        compose.mainClock.autoAdvance = false
        try {
            option.performTouchInput { click() }
            compose.waitUntil(5_000) {
                compose.mainClock.advanceTimeByFrame()
                compose.onAllNodes(hasText(second.name) and switchButton and hasAnyAncestor(switcher))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            flyingStart = flyingCard.fetchSemanticsNode().boundsInRoot
            compose.onNodeWithText(first.name).assertExists()
            assertEquals(second.id, runBlocking { database.profileDao().activeProfile()?.id })
            compose.mainClock.advanceTimeBy(64)
            flyingMiddle = flyingCard.fetchSemanticsNode().boundsInRoot
            compose.mainClock.advanceTimeBy(80)
            flyingNearEnd = flyingCard.fetchSemanticsNode().boundsInRoot
            compose.mainClock.advanceTimeBy(700)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithText(first.name).assertDoesNotExist()
        val settled = compose.onNodeWithText(second.name).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(compact.height, flyingStart.height, 1f)
        assertTrue(flyingMiddle.height > flyingStart.height && flyingMiddle.height < settled.height)
        assertTrue(flyingNearEnd.top < flyingMiddle.top && flyingNearEnd.top >= settled.top)
        compose.onNode(switchButton).assertIsDisplayed()
        assertEquals(0, edits)
    }

    @Test fun oneProfileKeepsTapToEdit() {
        showHome(first)
        compose.onNodeWithContentDescription(app.getString(R.string.home_profile_switch)).assertDoesNotExist()
        compose.onNodeWithText(first.name).performTouchInput { click() }
        assertEquals(1, edits)
    }

    @Test fun holdingTheSourceAndReleasingOverAProfileSwitchesWithoutAnotherTap() {
        showHome(first, second)
        val root = compose.onRoot()
        val rootOrigin = root.fetchSemanticsNode().boundsInRoot.topLeft
        val source = compose.onNodeWithText(first.name).fetchSemanticsNode().boundsInRoot.center - rootOrigin

        root.performTouchInput {
            down(source)
            moveTo(source, delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
        }
        val option = compose.onNodeWithText(second.name).assertIsDisplayed()
        val target = option.fetchSemanticsNode().boundsInRoot.center - rootOrigin
        root.performTouchInput { moveTo(target) }
        assertEquals(first.id, runBlocking { database.profileDao().activeProfile()?.id })

        root.performTouchInput { up() }
        compose.waitUntil(5_000) { runBlocking { database.profileDao().activeProfile()?.id == second.id } }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(first.name)).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(second.name).assertIsDisplayed()
        assertEquals(0, edits)
    }

    @Test fun releasingADragOutsideTheSwitcherDismissesWithoutChangingProfile() {
        showHome(first, second)
        val root = compose.onRoot()
        val rootOrigin = root.fetchSemanticsNode().boundsInRoot.topLeft
        val source = compose.onNodeWithText(first.name).fetchSemanticsNode().boundsInRoot.center - rootOrigin

        root.performTouchInput {
            down(source)
            moveTo(source, delayMillis = viewConfiguration.longPressTimeoutMillis + 100)
        }
        compose.onNodeWithText(second.name).assertIsDisplayed()
        root.performTouchInput {
            moveTo(percentOffset(0.5f, 0.85f))
            up()
        }
        compose.onNodeWithText(second.name).assertDoesNotExist()
        compose.onNodeWithText(first.name).assertIsDisplayed()
        assertEquals(first.id, runBlocking { database.profileDao().activeProfile()?.id })
        assertEquals(0, edits)
    }

    @Test fun tappingAProfileRevealsItsRatingFromADotBeforeActivationFinishes() {
        val target = second.copy(playerRating = 14_900)
        val allowActivation = CompletableDeferred<Unit>()
        showHome(first, target, activate = { id ->
            allowActivation.await()
            repository.activate(id)
        })
        compose.onNodeWithText(first.name).performTouchInput { longClick() }
        val badge = compose.onNodeWithTag(ProfileRatingBadgeTag, useUnmergedTree = true)
        badge.assertDoesNotExist()

        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText(target.name).performTouchInput { click() }
            compose.mainClock.advanceTimeByFrame()
            val dot = badge.fetchSemanticsNode().boundsInRoot
            assertEquals(dot.width, dot.height, 1f)
            compose.mainClock.advanceTimeBy(64)
            val expanding = badge.fetchSemanticsNode().boundsInRoot
            compose.mainClock.advanceTimeBy(160)
            val expanded = badge.fetchSemanticsNode().boundsInRoot
            assertTrue(expanding.width > dot.width && expanding.width < expanded.width)
            assertTrue(expanded.width > expanded.height)
            assertEquals(first.id, runBlocking { database.profileDao().activeProfile()?.id })
        } finally {
            allowActivation.complete(Unit)
            compose.mainClock.autoAdvance = true
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(first.name)).fetchSemanticsNodes().isEmpty()
        }
        badge.assertIsDisplayed()
        compose.onNodeWithText(target.playerRating.toString(), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun dismissSlidesCardsBackBeforeRemovingTheOverlay() {
        showHome(first, second)
        compose.onNodeWithText(first.name).performTouchInput { longClick() }
        val option = compose.onNodeWithText(second.name)
        val expandedBottom = option.fetchSemanticsNode().boundsInRoot.bottom

        compose.mainClock.autoAdvance = false
        try {
            compose.onRoot().performTouchInput { click(percentOffset(0.5f, 0.85f)) }
            compose.mainClock.advanceTimeBy(112)
            val retracting = option.fetchSemanticsNode().boundsInRoot
            assertTrue("The card should still be partially visible", !retracting.isEmpty)
            assertTrue("The card should move toward the anchor", retracting.bottom < expandedBottom)
            compose.onNodeWithContentDescription(app.getString(R.string.home_profile_switch)).assertIsDisplayed()
            compose.onNodeWithContentDescription(app.getString(R.string.profile_active)).assertDoesNotExist()
            compose.mainClock.advanceTimeBy(400)
            option.assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun expandingCardsOvershootAndSettleBackIntoPlace() {
        showHome(first, second)

        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithContentDescription(app.getString(R.string.home_profile_switch)).performTouchInput { click() }
            val frames = List(20) {
                compose.mainClock.advanceTimeByFrame()
                compose.onAllNodes(hasText(second.name)).fetchSemanticsNodes()
                    .singleOrNull()?.boundsInRoot?.top
            }.filterNotNull()
            compose.mainClock.advanceTimeBy(600)
            val settled = compose.onNodeWithText(second.name).fetchSemanticsNode().boundsInRoot
            assertTrue("The card should pass its resting position before returning", frames.any { it > settled.top + 1f })
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    @Test fun longListsScrollAndAFailedSwitchCanBeRetried() {
        val options = (1..12).map { index ->
            UserProfileEntity("option-$index", "Option $index", "intl", isActive = false, createdAt = 2L + index)
        }
        val target = options.last()
        var attempts = 0
        showHome(first, *options.toTypedArray(), activate = { id ->
            attempts++
            attempts > 1 && repository.activate(id)
        })

        compose.onNodeWithText(first.name).performTouchInput { longClick() }
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(target.name))
        compose.onNodeWithContentDescription(app.getString(R.string.profile_active)).assertIsDisplayed()
        compose.onNodeWithText(target.name).performTouchInput { click() }
        compose.onNodeWithText(app.getString(R.string.home_profile_switch_failed)).assertIsDisplayed()
        assertEquals(first, runBlocking { database.profileDao().activeProfile() })

        compose.onNode(hasScrollAction()).performScrollToNode(hasText(target.name))
        compose.onNodeWithText(target.name).performTouchInput { click() }
        compose.waitUntil(5_000) { runBlocking { database.profileDao().activeProfile()?.id == target.id } }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(first.name)).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithText(target.name).assertIsDisplayed()
    }

    @Test fun aDeletedTargetLeavesTheCurrentProfileActive() = runBlocking {
        val dao = database.profileDao()
        dao.upsert(first)
        dao.upsert(second)
        dao.delete(second)

        assertFalse(repository.activate(second.id))
        assertEquals(first, dao.activeProfile())
        assertEquals(listOf(first), dao.profiles())
    }

    private fun showHome(
        vararg fixtures: UserProfileEntity,
        activate: suspend (String) -> Boolean = repository::activate,
    ) {
        runBlocking { fixtures.forEach { database.profileDao().upsert(it) } }
        compose.setContent {
            val activeProfile by repository.activeProfile.collectAsStateWithLifecycle(null)
            val profiles by repository.profiles.collectAsStateWithLifecycle(emptyList())
            MaimaidTheme(settings = AppThemeSettings()) {
                Scaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) {
                    HomeScreen(
                        state = MainUiState(activeProfile = activeProfile, isActiveProfileReady = activeProfile != null),
                        profiles = profiles,
                        presetAvatarRepository = app.container.presetAvatarRepository,
                        contentTopPadding = 100.dp,
                        gridState = rememberLazyGridState(),
                        onOpenDetail = {},
                        onEditProfile = { edits++ },
                        onActivateProfile = activate,
                    )
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(first.name)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
