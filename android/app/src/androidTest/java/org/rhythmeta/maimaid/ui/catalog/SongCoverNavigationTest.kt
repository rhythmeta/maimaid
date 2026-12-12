package org.rhythmeta.maimaid.ui.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SongCoverNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun reopeningAfterChartPreviewUsesTheRecreatedCardsLoadedCover() {
        val showCard = mutableStateOf(true)
        val active = mutableStateOf<CatalogCoverTransition?>(null)
        lateinit var card: SongCoverNavigation
        var opened: SongCoverSource? = null
        compose.setContent {
            val host = SongNavigationHost(active.value) { opened = it }
            CompositionLocalProvider(LocalSongNavigationHost provides host) {
                if (showCard.value) {
                    val navigation = rememberSongCoverNavigation("song", onClick = {}, cornerRadius = 12.dp)
                    Box(Modifier.size(52.dp).then(navigation.modifier))
                    SideEffect { card = navigation }
                }
            }
        }

        // Pushing the preview removes the catalog from composition while the song remains on the stack.
        compose.runOnIdle {
            val source = card.source
            val painter = ColorPainter(Color.Red)
            card.onPainter(painter)
            active.value = CatalogCoverTransition(
                songId = source.songId,
                source = checkNotNull(source.bounds),
                coverPainter = painter,
                deviceCornerRadius = 0.dp,
                isReturning = { true },
                navigationOrigin = { Offset.Zero },
            ).also { it.genericSource = source }
            showCard.value = false
        }
        compose.runOnIdle { showCard.value = true }
        val reloaded = ColorPainter(Color.Blue)
        compose.runOnIdle {
            assertSame(active.value?.genericSource, card.source)
            card.onPainter(reloaded)
            active.value = null
        }
        // The already displayed image won't deliver a second success callback after the pop.
        compose.runOnIdle {
            card.open()
            assertSame(reloaded, opened?.painter)
        }
    }
}
