package org.rhythmeta.maimaid.ui.best

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.rhythmeta.maimaid.core.data.Best50State
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.RatingUtils
import org.rhythmeta.maimaid.R

/** Exercises the real Android bitmap/font path and writes images for visual inspection. */
@RunWith(AndroidJUnit4::class)
class Best50ImageExporterTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext

    @Test
    fun rendersBest50InBothThemes() = runBlocking {
        val entries = fixtureEntries()
        assertEquals(15, entries.count(RatingUtils.Entry::isNew))
        assertEquals(35, entries.count { !it.isNew })
        listOf(false, true).forEach { dark ->
            renderAndInspect(
                name = if (dark) "best50-dark" else "best50-light",
                entries = entries,
                dark = dark,
                expectedHeight = 4524,
            ) { bitmap ->
                val scale = bitmap.width / 1460f
                val background = if (dark) Color.rgb(17, 19, 22) else Color.rgb(246, 246, 246)
                val y = (230f * scale).roundToInt()
                val ringPixels = ((960f * scale).roundToInt()..(1090f * scale).roundToInt())
                    .count { x -> colorDistance(bitmap.getPixel(x, y), background) >= 6 }
                assertTrue("decorative rings extend below the header in both themes", ringPixels >= 3)
            }
        }
    }

    @Test
    fun rendersEmptyAndMissingData() = runBlocking {
        renderAndInspect("empty-light", emptyList(), dark = false)
        renderAndInspect("empty-dark", emptyList(), dark = true)
        val missing = fixtureEntries().first().copy(
            title = "長い曲名と絵文字 🎵 Long title with an absent jacket and no DX score",
            imageName = "not-installed-b50-validation.jpg",
            dxScore = 0,
            maxDxScore = 0,
            fc = null,
            fs = null,
        )
        renderAndInspect("missing-data", listOf(missing), dark = false)
    }

    @Test
    fun rendersDenseDistributionAndWideBadges() = runBlocking {
        val achievements = listOf(100.5, 100.0, 99.5, 99.0, 98.0, 97.0, 94.0, 90.0, 80.0, 75.0, 70.0, 60.0, 50.0, 0.0)
        val entries = fixtureEntries().mapIndexed { index, entry ->
            val achievement = achievements[index % achievements.size]
            entry.copy(
                achievement = achievement,
                rating = RatingUtils.calculate(entry.level, achievement),
                dxScore = if (index % 7 == 6) 0 else listOf(8000, 8500, 9000, 9300, 9500, 10000)[index % 7],
                maxDxScore = 10000,
                fc = "app",
                fs = "fsdp",
            )
        }
        renderAndInspect("dense-distribution-dark", entries, dark = true, expectedHeight = 4524)
    }

    @Test
    fun rendersAllSupportedLanguages() = runBlocking {
        val entries = fixtureEntries()
        listOf(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE, Locale.TRADITIONAL_CHINESE, Locale.JAPANESE).forEach { locale ->
            val configuration = Configuration(targetContext.resources.configuration).apply { setLocale(locale) }
            val context = targetContext.createConfigurationContext(configuration)
            renderAndInspect("locale-${locale.toLanguageTag()}", entries, dark = false, expectedHeight = 4524, context = context)
        }
    }

    @Test
    fun rendersProfileAvatarWithCenterCropAndFallback() = runBlocking {
        val directory = File(targetContext.cacheDir, "b50-avatar-fixtures").apply { mkdirs() }
        val avatar = File(directory, "wide-avatar.png")
        val source = Bitmap.createBitmap(192, 96, Bitmap.Config.ARGB_8888)
        try {
            source.eraseColor(Color.BLUE)
            Canvas(source).drawRect(48f, 0f, 144f, 96f, Paint().apply { color = Color.MAGENTA })
            avatar.outputStream().use { output ->
                check(source.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
        } finally {
            source.recycle()
        }
        val entries = fixtureEntries()
        renderAndInspect("profile-avatar", entries, dark = false, expectedHeight = 4524, avatarModel = avatar) { bitmap ->
            assertColorNear("avatar center", Color.MAGENTA, bitmap.pixelAtLogical(76, 86), 4)
            assertColorNear("avatar uses the center crop", Color.MAGENTA, bitmap.pixelAtLogical(50, 86), 4)
            assertTrue("avatar rounded corner", colorDistance(Color.MAGENTA, bitmap.pixelAtLogical(44, 54)) > 64)
        }
        renderAndInspect(
            "profile-avatar-fallback",
            entries,
            dark = false,
            expectedHeight = 4524,
            avatarModel = File(directory, "does-not-exist.png"),
        ) { bitmap ->
            assertTrue("missing avatar uses the fallback", colorDistance(Color.MAGENTA, bitmap.pixelAtLogical(76, 86)) > 64)
        }
    }

    /** Visible Rating glyphs stay centered on the badge and unclipped throughout both grids. */
    @Test
    fun rendersRatingWithoutClippingInFirstAndLastGridRows() = runBlocking {
        val entries = fixtureEntries().map { it.copy(level = 14.5, achievement = 100.5, rating = 326) }
        val sora = requireNotNull(ResourcesCompat.getFont(targetContext, R.font.sora))
        val referencePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.create(sora, 750, false)
            textSize = 14f
            color = Color.rgb(238, 240, 242)
        }
        val levelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = Typeface.create(sora, 700, false)
            textSize = 8f
        }
        val left = 146f + levelPaint.measureText("14.5") + 10f + 24f
        val glyph = Rect().also { referencePaint.getTextBounds("326", 0, 3, it) }
        val background = Color.rgb(29, 32, 38)
        renderAndInspect("rating-grid-boundaries", entries, dark = true, expectedHeight = 4524) { bitmap ->
            val scale = bitmap.width / 1460f
            listOf(320f, 440f, 560f, 768f, 888f, 1008f, 1128f, 1248f, 1368f, 1488f).forEach { top ->
                val badgeCenter = top + 67f
                val baseline = badgeCenter - glyph.exactCenterY()
                val region = Rect(
                    floor((left - 2f) * scale).toInt(),
                    floor((baseline + glyph.top - 2f) * scale).toInt(),
                    ceil((left + referencePaint.measureText("326") + 2f) * scale).toInt(),
                    ceil((baseline + glyph.bottom + 2f) * scale).toInt(),
                )
                val reference = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
                try {
                    Canvas(reference).apply {
                        drawColor(background)
                        // Integer device-space translation preserves the poster's fractional phase.
                        translate(-region.left.toFloat(), -region.top.toFloat())
                        scale(scale, scale)
                        drawText("326", left, baseline, referencePaint)
                    }
                    val expected = IntArray(region.width() * region.height())
                    val actual = IntArray(expected.size)
                    reference.getPixels(expected, 0, region.width(), 0, 0, region.width(), region.height())
                    bitmap.getPixels(actual, 0, region.width(), region.left, region.top, region.width(), region.height())
                    // Compare visible glyph geometry, allowing small edge/color changes from WebP90.
                    val expectedInk = expected.map(::isRatingInk)
                    val actualInk = actual.map(::isRatingInk)
                    val expectedInkCount = expectedInk.count { it }
                    assertTrue("row $top has visible Rating glyphs", expectedInkCount > 0)
                    val changedInk = expectedInk.indices.count { expectedInk[it] != actualInk[it] }
                    assertTrue(
                        "row $top preserves the unclipped glyph shape after compression ($changedInk pixels changed)",
                        changedInk <= (expectedInkCount * .03f).roundToInt().coerceAtLeast(5),
                    )
                    val inkRows = actualInk.indices.filter { actualInk[it] }.map { it / region.width() }
                    assertTrue("row $top retains visible Rating glyphs", inkRows.isNotEmpty())
                    val referenceRows = expectedInk.indices.filter { expectedInk[it] }.map { it / region.width() }
                    assertTrue("row $top preserves the top of the glyphs", abs(referenceRows.min() - inkRows.min()) <= 1)
                    assertTrue("row $top preserves the bottom of the glyphs", abs(referenceRows.max() - inkRows.max()) <= 1)
                    val inkCenter = region.top + (inkRows.min() + inkRows.max() + 1) / 2f
                    assertEquals("row $top centers visible Rating on the difficulty badge", badgeCenter * scale, inkCenter, 1f)
                } finally {
                    reference.recycle()
                }
            }
        }
    }

    private suspend fun renderAndInspect(
        name: String,
        entries: List<RatingUtils.Entry>,
        dark: Boolean,
        expectedHeight: Int? = null,
        context: Context = targetContext,
        avatarModel: Any? = null,
        inspectBitmap: ((Bitmap) -> Unit)? = null,
    ) {
        val state = Best50State(
            total = entries.sumOf(RatingUtils.Entry::rating),
            b15 = entries.filter(RatingUtils.Entry::isNew),
            b35 = entries.filter { !it.isNew },
            latestVersion = "PRiSM PLUS",
            isEmpty = entries.isEmpty(),
        )
        val result = Best50ImageExporter.renderToCache(
            context = context,
            state = state,
            userName = "maimai player",
            version = "PRiSM PLUS",
            coverImageStore = fixtureCoverStore(),
            darkTheme = dark,
            server = "cn",
            avatarModel = avatarModel,
        )
        assertNotNull("$name did not produce an image", result)
        val file = requireNotNull(result)
        assertEquals("$name extension matches its WebP encoding", "webp", file.extension)
        assertTrue("$name WebP is empty", file.length() > 1000)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        assertEquals("$name encoded MIME type", "image/webp", bounds.outMimeType)
        val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path))
        try {
            assertEquals("$name width", 3840, bitmap.width)
            expectedHeight?.let {
                assertEquals("$name height", it, bitmap.height)
                assertEquals(
                    "$name preserves the 1460:1720 design aspect ratio",
                    1460f / 1720f,
                    bitmap.width.toFloat() / bitmap.height,
                    1f / bitmap.height,
                )
            }
            val scale = bitmap.width / 1460f
            assertTrue("$name content height", bitmap.height > (220f * scale).roundToInt())
            assertColorNear(
                "$name neutral background",
                if (dark) Color.rgb(17, 19, 22) else Color.rgb(246, 246, 246),
                bitmap.getPixel(bitmap.width - 1, bitmap.height - 1),
                3,
            )
            inspectBitmap?.invoke(bitmap)
            val outputDirectory = File(requireNotNull(targetContext.getExternalFilesDir(null)), "b50-render-check").apply { mkdirs() }
            file.copyTo(File(outputDirectory, "$name.webp"), overwrite = true)
        } finally {
            bitmap.recycle()
        }
    }

    private fun isRatingInk(color: Int): Boolean = Color.red(color) + Color.green(color) + Color.blue(color) >= 384

    private fun colorDistance(first: Int, second: Int): Int = maxOf(
        abs(Color.red(first) - Color.red(second)),
        abs(Color.green(first) - Color.green(second)),
        abs(Color.blue(first) - Color.blue(second)),
    )

    private fun assertColorNear(message: String, expected: Int, actual: Int, tolerance: Int) {
        assertTrue("$message remains within $tolerance RGB levels", colorDistance(expected, actual) <= tolerance)
    }

    private fun Bitmap.pixelAtLogical(x: Int, y: Int): Int {
        val scale = width / 1460f
        return getPixel((x * scale).roundToInt(), (y * scale).roundToInt())
    }

    private fun fixtureCoverStore(): CoverImageStore {
        // A separate files directory keeps both test covers and the user's catalog untouched.
        val fixtureRoot = File(targetContext.cacheDir, "b50-render-fixtures").apply { mkdirs() }
        val context = object : ContextWrapper(targetContext) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = fixtureRoot
        }
        val coversDirectory = File(fixtureRoot, "covers").apply { mkdirs() }
        instrumentation.context.assets.list("b50/covers").orEmpty().forEach { name ->
            instrumentation.context.assets.open("b50/covers/$name").use { source ->
                File(coversDirectory, name).outputStream().use { output -> source.copyTo(output) }
            }
        }
        return CoverImageStore(context)
    }

    private fun fixtureEntries(): List<RatingUtils.Entry> {
        val json = instrumentation.context.assets.open("b50/songs.json").bufferedReader().use { it.readText() }
        val songs = JSONArray(json)
        return buildList {
            for (songIndex in 0 until songs.length()) {
                val song = songs.getJSONObject(songIndex)
                val charts = song.getJSONArray("charts")
                for (chartIndex in 0 until 5) {
                    val chart = charts.getJSONObject(chartIndex)
                    val index = songIndex * 5 + chartIndex
                    val achievement = listOf(100.8, 100.25, 99.8, 99.2, 98.7)[index % 5]
                    val level = chart.getDouble("level")
                    val maxDxScore = chart.getInt("notes") * 3
                    add(
                        RatingUtils.Entry(
                            sheetKey = "validation-$songIndex-$chartIndex",
                            songIdentifier = "validation-$songIndex",
                            songId = chart.getInt("id"),
                            title = song.getString("title"),
                            imageName = song.getString("image"),
                            achievement = achievement,
                            rating = RatingUtils.calculate(level, achievement),
                            level = level,
                            difficulty = chart.getString("difficulty"),
                            type = chart.getString("type"),
                            dxScore = (maxDxScore * listOf(0.88, 0.91, 0.94, 0.96, 0.99)[index % 5]).toInt(),
                            maxDxScore = maxDxScore,
                            fc = listOf("fc", "fcp", "ap", "app", null)[index % 5],
                            fs = listOf("fs", "fsp", "fsd", "fsdp", null)[index % 5],
                            isNew = song.getBoolean("isNew"),
                        ),
                    )
                }
            }
        }
    }
}
