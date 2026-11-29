package org.rhythmeta.maimaid.ui.constanttable

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.rhythmeta.maimaid.core.data.ConstantTableEntry
import org.rhythmeta.maimaid.core.data.ConstantTableSection
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings

/** Exercises encoded native images, including geometry that depends on score distribution. */
@RunWith(AndroidJUnit4::class)
class ConstantTableImageExporterTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun rendersBothModesAndThemesUsingRealCovers() = runBlocking {
        val sections = fixtureEntries().filter { it.level >= 12.0 }.groupBy { "%.1f".format(java.util.Locale.ROOT, it.level) }
            .map { (level, entries) -> ConstantTableSection(level, entries) }
            .sortedByDescending { it.levelLabel.toDouble() }
        listOf(false, true).forEach { scores ->
            listOf(false, true).forEach { dark ->
                render("${if (scores) "scores" else "constants"}-${if (dark) "dark" else "light"}", sections, scores, dark) { bitmap ->
                    assertEquals(3840, bitmap.width)
                    val firstTop = 248 + 26
                    assertTrue("first cover starts at the new twelve-column grid", distance(bitmap.pixel(180, firstTop + 34), bitmap.pixel(164, firstTop + 34)) > 10)
                    assertTrue("footer is included", bitmap.height > 1800)
                }
            }
        }
    }

    @Test
    fun headerRingsContinueOutsideBothHeaderHeightsInBothThemes() = runBlocking {
        listOf(false, true).forEach { dark ->
            listOf(false, true).forEach { filtered ->
                val filters = if (filtered) CatalogFilterSettings(selectedCategories = setOf("maimai")) else CatalogFilterSettings()
                val headerBottom = if (filtered) 304 else 248
                render("rings-${if (dark) "dark" else "light"}-${if (filtered) "filtered" else "plain"}", emptyList(), true, dark, filters) { bitmap ->
                    val background = if (dark) Color.rgb(17, 19, 22) else Color.rgb(246, 246, 246)
                    // This blank right-hand band lies below the header and above the empty state.
                    // Its only non-background pixels must come from the continuing circle arcs.
                    val outsideRingPixels = (headerBottom + 2..headerBottom + 12).sumOf { y ->
                        (960..1415).count { x -> distance(bitmap.pixel(x, y), background) >= 6 }
                    }
                    assertTrue("rings continue below the ${headerBottom}-unit header in ${if (dark) "dark" else "light"} theme", outsideRingPixels >= 15)
                    assertTrue("unadorned area below the header keeps its page background",
                        distance(bitmap.pixel(850, headerBottom + 6), background) <= 3)
                }
            }
        }
    }

    @Test
    fun longRangesStayWithinWebpAndBitmapLimits() = runBlocking {
        val entries = fixtureEntries()
        val sections = entries.groupBy { "%.1f".format(java.util.Locale.ROOT, it.level) }
            .map { (level, items) -> ConstantTableSection(level, items) }
        render("long-range-bounded", sections, true, false) { bitmap ->
            assertTrue("a large table reduces width to bound its allocation", bitmap.width < 3840)
            assertTrue("WebP dimensions remain encodable", bitmap.height <= 16383)
            assertTrue("the bitmap remains within the allocation limit", bitmap.width.toLong() * bitmap.height <= 56_020_000L)
        }
    }

    @Test
    fun unplayedJacketsHaveNoRankMaskAndFiltersCollapse() = runBlocking {
        val entry = fixtureEntries().first().copy(achievement = null, rank = null, fc = null, fs = null)
        var withoutFilterHeight = 0
        var unplayedPixel = 0
        render("unplayed-no-mask", listOf(ConstantTableSection("14.5", listOf(entry))), true, false) { bitmap ->
            withoutFilterHeight = bitmap.height
            unplayedPixel = bitmap.pixel(172 + 19, 248 + 26 + 22 + 81)
        }
        render("plain-art-reference", listOf(ConstantTableSection("14.5", listOf(entry))), false, false) { bitmap ->
            assertTrue("unplayed jacket lower band matches the unobstructed constants artwork",
                distance(bitmap.pixel(172 + 19, 248 + 26 + 22 + 81), unplayedPixel) < 10)
        }
        render("filtered-single-constant", listOf(ConstantTableSection("14.5", listOf(entry))), true, false,
            CatalogFilterSettings(selectedCategories = setOf("maimai"))) { bitmap ->
            assertEquals("active filter adds exactly one summary row", (56f * SCALE).roundToInt(), bitmap.height - withoutFilterHeight)
        }
    }

    @Test
    fun verticalRanksGrowWithRowsAndLabelsStartAtSegments() = runBlocking {
        val source = fixtureEntries().first()
        val sections = (1..4).map { rows ->
            val entries = (0 until rows * 12).map { index ->
                source.copy(id = "rows-$rows-$index", achievement = if (index < rows * 6) 100.8 else null,
                    rank = if (index < rows * 6) "SSS+" else null)
            }
            ConstantTableSection("14.$rows", entries)
        }
        render("dynamic-ranks-dark", sections, true, true) { bitmap ->
            var top = 274
            sections.forEachIndexed { index, section ->
                val height = (index + 1) * 165 + 28
                val barHeight = height - 112
                assertTrue("rank bar for ${index + 1} rows reaches the section bottom", distance(bitmap.pixel(61, top + 100 + barHeight - 5), Color.rgb(17, 19, 22)) > 10)
                val secondStart = top + 100 + barHeight / 2f
                val firstInk = bitmap.firstInkY(Rect(74, secondStart.toInt(), 126, (secondStart + 12).toInt()))
                assertTrue("second label aligns its ink to its segment start", firstInk != null && abs(firstInk - secondStart) <= 2f)
                top += height
                assertEquals((index + 1) * 12, section.entries.size)
            }
        }
    }

    private suspend fun render(
        name: String,
        sections: List<ConstantTableSection>,
        scores: Boolean,
        dark: Boolean,
        filters: CatalogFilterSettings = CatalogFilterSettings(),
        inspect: (Bitmap) -> Unit,
    ) {
        val result = ConstantTableImageExporter.renderToCache(
            context, 14.0, 15.0, sections, scores, fixtureCoverStore(), dark, filters, "cn", "PRiSM PLUS",
        )
        assertNotNull("$name renders", result)
        val file = requireNotNull(result)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        assertEquals("image/webp", options.outMimeType)
        assertEquals("webp", file.extension)
        val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path))
        try {
            val directory = File(requireNotNull(context.getExternalFilesDir(null)), "constant-render-check").apply { mkdirs() }
            file.copyTo(File(directory, "$name.webp"), overwrite = true)
            inspect(bitmap)
        } finally { bitmap.recycle() }
    }

    private fun fixtureCoverStore(): CoverImageStore {
        val root = File(context.cacheDir, "constant-render-fixtures").apply { mkdirs() }
        val wrapper = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val covers = File(root, "covers").apply { mkdirs() }
        instrumentation.context.assets.list("b50/covers").orEmpty().forEach { name ->
            val destination = File(covers, name)
            if (!destination.exists()) instrumentation.context.assets.open("b50/covers/$name").use { source ->
                destination.outputStream().use { source.copyTo(it) }
            }
        }
        return CoverImageStore(wrapper)
    }

    private fun fixtureEntries(): List<ConstantTableEntry> {
        val songs = JSONArray(instrumentation.context.assets.open("b50/songs.json").bufferedReader().use { it.readText() })
        return buildList {
            for (songIndex in 0 until songs.length()) {
                val song = songs.getJSONObject(songIndex)
                val charts = song.getJSONArray("charts")
                for (chartIndex in 0 until charts.length()) {
                    val chart = charts.getJSONObject(chartIndex)
                    val achievement = listOf(100.8, 100.3, 99.8, 99.2, null)[(songIndex + chartIndex) % 5]
                    add(ConstantTableEntry(
                        id = "$songIndex-$chartIndex", songIdentifier = "fixture-$songIndex", songTitle = song.getString("title"),
                        imageName = song.getString("image"), difficulty = chart.getString("difficulty"), type = chart.getString("type"),
                        level = chart.getDouble("level"), achievement = achievement, rank = achievement?.let(ScoreRules::calculateRank),
                        fc = listOf("app", "ap", "fcp", "fc", null)[(songIndex + chartIndex) % 5],
                        fs = listOf("fsdp", "fsd", "fsp", "fs", "sync")[(songIndex + chartIndex) % 5],
                    ))
                }
            }
        }
    }

    private fun Bitmap.pixel(x: Int, y: Int): Int = getPixel((x * SCALE).roundToInt(), (y * SCALE).roundToInt())
    private fun Bitmap.firstInkY(logical: Rect): Float? {
        val top = (logical.top * SCALE).roundToInt()
        val bottom = (logical.bottom * SCALE).roundToInt()
        val left = (logical.left * SCALE).roundToInt()
        val right = (logical.right * SCALE).roundToInt()
        for (y in top until bottom) for (x in left until right) {
            val color = getPixel(x, y)
            if (Color.red(color) > 100 && Color.green(color) > 100 && Color.blue(color) > 100) return y / SCALE
        }
        return null
    }
    private fun distance(a: Int, b: Int) = maxOf(abs(Color.red(a) - Color.red(b)), abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))
    private companion object { const val SCALE = 3840f / 1460f }
}
