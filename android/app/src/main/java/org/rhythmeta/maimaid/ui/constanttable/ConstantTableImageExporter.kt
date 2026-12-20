package org.rhythmeta.maimaid.ui.constanttable

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.Log
import androidx.annotation.ColorInt
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.ConstantTableEntry
import org.rhythmeta.maimaid.core.data.ConstantTableSection
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.catalog.CatalogFilterSettings
import org.rhythmeta.maimaid.ui.constanttable.ConstantTableExportLayout.COLUMNS
import org.rhythmeta.maimaid.ui.constanttable.ConstantTableExportLayout.COLUMN_STRIDE
import org.rhythmeta.maimaid.ui.constanttable.ConstantTableExportLayout.JACKET_SIZE
import org.rhythmeta.maimaid.ui.constanttable.ConstantTableExportLayout.WIDTH

/** Native Canvas port of the approved constant-table preview, sharing Best's type and palette. */
internal object ConstantTableImageExporter {
    suspend fun renderToCache(
        context: Context,
        minLevel: Double,
        maxLevel: Double,
        sections: List<ConstantTableSection>,
        includeScores: Boolean,
        coverImageStore: CoverImageStore,
        darkTheme: Boolean,
        filterSettings: CatalogFilterSettings = CatalogFilterSettings(),
        server: String = "jp",
        version: String? = null,
    ): File? = withContext(Dispatchers.Default) {
        try {
            val isUtage = sections.any { section -> section.entries.any(ConstantTableEntry::isUtage) }
            val serverResource = when (server.lowercase(Locale.ROOT)) {
                "cn" -> R.string.server_cn
                "intl", "us", "usa" -> R.string.server_intl
                else -> R.string.server_jp
            }
            val labels = Labels(
                title = context.getString(if (isUtage) R.string.constant_table_image_utage_title else R.string.detail_constant_table),
                version = listOfNotNull(version?.takeIf(String::isNotBlank), context.getString(serverResource)).joinToString(" · "),
                charts = context.getString(R.string.constant_table_image_chart_count),
                groups = context.getString(R.string.constant_table_image_group_count),
                songs = context.getString(R.string.constant_table_image_song_count),
                generated = context.getString(R.string.constant_table_image_generation_date),
                played = context.getString(
                    R.string.constant_table_image_played,
                    sections.sumOf { section -> section.entries.count { it.achievement != null } },
                    sections.sumOf { it.entries.size },
                ),
                types = context.getString(R.string.constant_table_image_type),
                utageBadge = context.getString(R.string.constant_table_utage_badge),
                ranks = context.getString(R.string.best50_export_rank_distribution),
                combo = context.getString(R.string.constant_table_image_combo),
                sync = context.getString(R.string.constant_table_image_sync),
                filters = context.getString(R.string.constant_table_image_filters),
                favorite = context.getString(R.string.catalog_filter_favorites),
                unplayed = context.getString(R.string.constant_table_image_unplayed),
                sectionCount = { count -> context.getString(R.string.constant_table_section_count, count) },
                empty = context.getString(R.string.constant_table_empty),
            )
            val bitmap = Renderer(
                minLevel, maxLevel, sections, includeScores, coverImageStore, darkTheme, filterSettings,
                labels, ResourcesCompat.getFont(context, R.font.sora) ?: Typeface.DEFAULT,
            ).render()
            try {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else Bitmap.CompressFormat.WEBP
                    File.createTempFile("maimaid-constant-4k-", ".webp", context.cacheDir).also { destination ->
                        try {
                            destination.outputStream().use { check(bitmap.compress(format, 80, it)) }
                        } catch (error: Throwable) {
                            destination.delete()
                            throw error
                        }
                    }
                }
            } finally {
                bitmap.recycle()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: OutOfMemoryError) {
            Log.e("ConstantTableExporter", "Not enough memory to render constant table", error)
            null
        } catch (error: Exception) {
            Log.e("ConstantTableExporter", "Could not render constant table", error)
            null
        }
    }

    private data class Labels(
        val title: String,
        val version: String,
        val charts: String,
        val groups: String,
        val songs: String,
        val generated: String,
        val played: String,
        val types: String,
        val utageBadge: String,
        val ranks: String,
        val combo: String,
        val sync: String,
        val filters: String,
        val favorite: String,
        val unplayed: String,
        val sectionCount: (Int) -> String,
        val empty: String,
    )

    private data class Bucket(val label: String, @ColorInt val color: Int, val count: Int)

    private class Renderer(
        minLevel: Double,
        maxLevel: Double,
        sections: List<ConstantTableSection>,
        private val includeScores: Boolean,
        private val coverImageStore: CoverImageStore,
        private val darkTheme: Boolean,
        filters: CatalogFilterSettings,
        private val labels: Labels,
        private val font: Typeface,
    ) {
        // Sorting is stable, so equal achievements retain the calculator's deterministic order.
        private val sections = sections.map { section ->
            if (includeScores) section.copy(entries = section.entries.sortedByDescending { it.achievement ?: -1.0 })
            else section
        }
        private val entries = this.sections.flatMap(ConstantTableSection::entries)
        private val isUtage = entries.any(ConstantTableEntry::isUtage)
        private val palette = Palette(darkTheme, isUtage)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        private val typefaces = mutableMapOf<Int, Typeface>()
        private val rangeLabel = run {
            val lower = if (isUtage) entries.minOfOrNull(ConstantTableEntry::level) ?: minLevel else minLevel
            val upper = if (isUtage) entries.maxOfOrNull(ConstantTableEntry::level) ?: maxLevel else maxLevel
            if (lower == upper) format(lower, 1) else "${format(lower, 1)}–${format(upper, 1)}"
        }
        private val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.ROOT))
        private val filterParts = buildList {
            if (filters.showFavoritesOnly) add(labels.favorite)
            if (filters.selectedCategories.isNotEmpty()) add(filters.selectedCategories.sorted().joinToString(" / "))
            if (filters.selectedVersions.isNotEmpty()) add(filters.selectedVersions.sorted().joinToString(" / "))
        }
        private val filterLines: List<String> by lazy {
            // Wrap long selections rather than silently dropping active criteria from the export.
            val lines = mutableListOf<String>()
            var current = ""
            filterParts.forEach { part ->
                part.split(" / ").forEach { value ->
                    val candidate = if (current.isEmpty()) value else "$current  /  $value"
                    if (measure(candidate, 10f, 500) > 1230f && current.isNotEmpty()) {
                        lines += current
                        current = value
                    } else current = candidate
                }
            }
            if (current.isNotEmpty()) lines += current
            lines
        }
        private val headerHeight get() = if (filterLines.isEmpty()) 248f else 304f + (filterLines.size - 1) * 19f
        private val rowHeight get() = ConstantTableExportLayout.rowHeight(includeScores)

        fun render(): Bitmap {
            val frames = ConstantTableExportLayout.sectionFrames(sections.map { it.entries.size }, includeScores)
            val height = headerHeight + 26f + (frames.lastOrNull()?.bottom ?: 195f) + 88f
            // WebP caps each dimension at 16383. Keep usual tables at 4K and reduce only
            // very long ranges, also bounding the live ARGB allocation to about 224 MB.
            val outputScale = minOf(
                OUTPUT_SCALE,
                MAX_WEBP_EDGE / height,
                sqrt(MAX_OUTPUT_PIXELS / (WIDTH * height)),
            )
            val bitmap = createBitmap(
                (WIDTH * outputScale).roundToInt().coerceIn(1, MAX_WEBP_EDGE.toInt()),
                (height * outputScale).roundToInt().coerceIn(1, MAX_WEBP_EDGE.toInt()),
            )
            try {
                val canvas = Canvas(bitmap)
                canvas.scale(outputScale, outputScale)
                canvas.drawColor(palette.background)
                drawHeader(canvas)
                var top = headerHeight + 26f
                frames.forEachIndexed { index, frame ->
                    val rowTop = headerHeight + 26f + frame.y
                    if (frame.x == 0f) line(canvas, 44f, rowTop, 1416f, rowTop)
                    canvas.withTranslation(frame.x, 0f) {
                        drawSection(this, sections[index], rowTop, frame.height)
                    }
                    top = rowTop + frame.height
                }
                if (sections.isEmpty()) {
                    text(canvas, labels.empty, WIDTH / 2f, top + 85f, 18f, palette.secondary, align = Paint.Align.CENTER)
                    top += 195f
                }
                drawFooter(canvas, top)
                return bitmap
            } catch (error: Throwable) {
                bitmap.recycle()
                throw error
            }
        }

        private fun drawHeader(canvas: Canvas) {
            paint.shader = RadialGradient(
                1212f, 116f, 1000f,
                intArrayOf(color(if (isUtage) {
                    if (darkTheme) "#392731" else "#f2dfe7"
                } else if (darkTheme) "#252b33" else "#e8e8e8"), palette.header),
                null, Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), headerHeight, paint)
            paint.shader = null
            canvas.withClip(0f, 0f, WIDTH.toFloat(), headerHeight) {
                text(this, entries.size.toString(), 1414f, 181f, 205f, withAlpha(palette.accent, .045f), 800, Paint.Align.RIGHT, -14f)
            }
            // The rings belong to the poster background and continue beyond the header.
            // Draw them before foreground content so labels and chart artwork stay unobscured.
            drawHeaderRings(canvas)
            text(canvas, labels.title, 43f, 112f, 64f, palette.primary, 750, tracking = -2f, maxWidth = 700f)
            text(canvas, labels.version, 44f, 140f, 10f, palette.secondary)
            text(canvas, if (isUtage) "UTAGE CHART CONSTANT" else "CHART CONSTANT", 1415f, 47f, 10f, palette.accent, 600, Paint.Align.RIGHT, 2.5f)
            val rangeSize = min(94f, 600f / max(1f, measure(rangeLabel, 94f, 800)) * 94f)
            text(canvas, rangeLabel, 1415f, 135f, rangeSize, palette.primary, 800, Paint.Align.RIGHT, -3f)
            line(canvas, 44f, 165f, 1416f, 165f)
            circle(canvas, 49f, 198f, 3.5f, palette.sectionAccent)
            text(canvas, entries.size.toString(), 62f, 206f, 30f, palette.primary, 750, tracking = -1.2f)
            text(canvas, labels.charts, 62f, 226f, 9f, palette.secondary, maxWidth = 135f)
            line(canvas, 200f, 187f, 200f, 227f)
            text(canvas, sections.size.toString().padStart(2, '0'), 231f, 206f, 30f, palette.primary, 750, tracking = -1.2f)
            text(canvas, labels.groups, 231f, 226f, 9f, palette.secondary, maxWidth = 105f)
            line(canvas, 340f, 187f, 340f, 227f)
            val played = entries.count { it.achievement != null }
            val primary = if (includeScores) "${format(if (entries.isEmpty()) 0.0 else played * 100.0 / entries.size, 1)}%"
            else entries.distinctBy(ConstantTableEntry::songIdentifier).size.toString()
            text(canvas, primary, 372f, 206f, 30f, palette.primary, 750, tracking = -1.2f)
            text(canvas, if (includeScores) labels.played else labels.songs, 372f, 226f, 9f, palette.secondary, maxWidth = 195f)
            if (includeScores) {
                drawDistribution(canvas, labels.ranks, 580f, 380f, rankBuckets(entries, includeUnplayed = false))
                drawDistribution(canvas, labels.combo, 1002f, 194f, comboBuckets())
                drawDistribution(canvas, labels.sync, 1222f, 194f, syncBuckets())
            } else {
                line(canvas, 514f, 187f, 514f, 227f)
                text(canvas, date, 546f, 206f, 30f, palette.primary, 750, tracking = -.8f)
                text(canvas, labels.generated, 546f, 226f, 9f, palette.secondary)
                drawDistribution(canvas, labels.types, 900f, 516f, chartTypeBuckets())
            }
            if (filterLines.isNotEmpty()) {
                line(canvas, 44f, 248f, 1416f, 248f)
                text(canvas, labels.filters, 44f, 280f, 11f, palette.primary, 650, maxWidth = 150f)
                val left = max(127f, 44f + measure(labels.filters, 11f, 650) + 24f)
                filterLines.forEachIndexed { index, value ->
                    text(canvas, value, left, 280f + 19f * index, 10f, palette.secondary, 500, maxWidth = 1416f - left)
                }
            }
        }

        private fun chartTypeBuckets(): List<Bucket> = if (isUtage) {
            listOf(Bucket("UTAGE", palette.utage, entries.size))
        } else {
            listOf(
                Bucket("DX", color("#cb907d"), entries.count { it.type.equals("dx", true) }),
                Bucket("STANDARD", color("#75a18e"), entries.count { !it.type.equals("dx", true) }),
            )
        }

        private fun drawHeaderRings(canvas: Canvas) {
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = .8f
            listOf(230f to .15f, 271f to .1f, 315f to .06f).forEach { (radius, alpha) ->
                paint.color = withAlpha(palette.accent, alpha)
                canvas.drawCircle(1288f, 80f, radius, paint)
            }
            paint.style = Paint.Style.FILL
        }

        private fun drawDistribution(canvas: Canvas, title: String, x: Float, width: Float, buckets: List<Bucket>) {
            text(canvas, title, x, 188f, 9f, palette.secondary, 600, maxWidth = width)
            val track = RectF(x, 199f, x + width, 206f)
            roundRect(canvas, track, palette.line, 3.5f)
            var offset = 0f
            canvas.withClip(Path().apply { addRoundRect(track, 3.5f, 3.5f, Path.Direction.CW) }) {
                buckets.forEach { bucket ->
                    val part = if (entries.isEmpty()) 0f else bucket.count.toFloat() / entries.size * width
                    if (part > 0f) {
                        rect(this, x + offset, 199f, part, 7f, bucket.color)
                        line(this, x + offset, 199f, x + offset, 206f, palette.header, .7f)
                    }
                    offset += part
                }
            }
            var cursor = x
            var baseline = 222f
            buckets.forEach { bucket ->
                val label = "${bucket.label} · ${bucket.count}"
                val advance = measure(label, 8f, 500) + 19f
                if (cursor > x && cursor + advance > x + width) {
                    cursor = x
                    baseline += 13f
                }
                circle(canvas, cursor + 2f, baseline - 3f, 2.2f, bucket.color)
                text(canvas, label, cursor + 9f, baseline, 8f, palette.secondary, 500)
                cursor += advance
            }
        }

        private fun comboBuckets(): List<Bucket> = listOf(
            "AP+" to "#b88f4d", "AP" to "#d0b77e", "FC+" to "#75a18e", "FC" to "#a5bfab",
        ).map { (label, hex) -> Bucket(label, color(hex), entries.count { it.achievement != null && ScoreRules.displayFc(it.fc) == label }) }

        private fun syncBuckets(): List<Bucket> = listOf(
            "FDX+" to "#cb936e", "FDX" to "#c4a465", "FS+" to "#829fc0", "FS" to "#a8bace", "SYNC" to "#8a909b",
        ).map { (label, hex) -> Bucket(label, color(hex), entries.count { it.achievement != null && syncLabel(it.fs) == label }) }

        private fun rankBuckets(items: List<ConstantTableEntry>, includeUnplayed: Boolean): List<Bucket> = buildList {
            RankThresholds.forEach { (_, label, hex) ->
                add(Bucket(label, color(hex), items.count { entry ->
                    entry.achievement?.let { achievement -> rankLabel(achievement) == label } == true
                }))
            }
            if (includeUnplayed) add(Bucket(labels.unplayed, palette.subtle, items.count { it.achievement == null }))
        }.filter { it.count > 0 }

        private fun drawSection(canvas: Canvas, section: ConstantTableSection, top: Float, height: Float) {
            roundRect(canvas, RectF(44f, top + 23f, 47f, top + 59f), palette.sectionAccent, 1.5f)
            text(canvas, section.levelLabel, 57f, top + 53f, 35f, palette.primary, 750, tracking = -1.4f)
            text(canvas, labels.sectionCount(section.entries.size), 58f, top + 76f, 10f, palette.secondary, maxWidth = 100f)
            if (includeScores) drawVerticalRanks(canvas, section.entries, top, height)
            section.entries.forEachIndexed { index, entry ->
                drawCell(canvas, entry, 172f + index % COLUMNS * COLUMN_STRIDE, top + 22f + index / COLUMNS * rowHeight)
            }
        }

        private fun drawVerticalRanks(canvas: Canvas, items: List<ConstantTableEntry>, top: Float, height: Float) {
            val buckets = rankBuckets(items, includeUnplayed = true)
            val barY = top + 100f
            val barHeight = height - 112f
            val lineHeight = barHeight / max(1, buckets.size)
            val alignToSegments = buckets.all { it.count.toFloat() / items.size * barHeight >= 10f }
            text(canvas, "RANK", 58f, top + 92f, 6.5f, palette.secondary, 600, tracking = 1f)
            val track = RectF(58f, barY, 64f, barY + barHeight)
            roundRect(canvas, track, palette.line, 3f)
            var offset = 0f
            buckets.forEachIndexed { index, bucket ->
                val part = if (items.isEmpty()) 0f else bucket.count.toFloat() / items.size * barHeight
                canvas.withClip(Path().apply { addRoundRect(track, 3f, 3f, Path.Direction.CW) }) {
                    rect(this, 58f, barY + offset, 6f, part, bucket.color)
                    line(this, 58f, barY + offset, 64f, barY + offset, palette.background, .6f)
                }
                val fontSize = min(8f, lineHeight * .78f)
                val baseline = if (alignToSegments) {
                    val labelAscent = inkAscent(bucket.label, fontSize, 500)
                    val countAscent = inkAscent(bucket.count.toString(), fontSize, 650)
                    barY + offset + max(labelAscent, countAscent)
                } else barY + (index + .5f) * lineHeight + 2.7f
                text(canvas, bucket.label, 74f, baseline, fontSize, palette.secondary, 500, maxWidth = 59f)
                text(canvas, bucket.count.toString(), 146f, baseline, fontSize, palette.primary, 650, Paint.Align.RIGHT)
                offset += part
            }
        }

        private fun drawCell(canvas: Canvas, entry: ConstantTableEntry, x: Float, y: Float) {
            val played = entry.achievement != null
            val destination = RectF(x, y, x + JACKET_SIZE, y + JACKET_SIZE)
            val jacket = coverImageStore.fileFor(entry.imageName)?.let(::decodeSampledBitmap)
            try {
                canvas.withClip(Path().apply { addRoundRect(destination, 6f, 6f, Path.Direction.CW) }) {
                    rect(this, x, y, JACKET_SIZE, JACKET_SIZE, palette.wash)
                    if (jacket != null) {
                        paint.color = Color.WHITE
                        paint.isFilterBitmap = true
                        drawBitmap(jacket, centerCropSource(jacket.width, jacket.height), destination, paint)
                    } else {
                        text(this, "♪", x + JACKET_SIZE / 2, y + 58f, 25f, palette.subtle, align = Paint.Align.CENTER)
                    }
                    // Unplayed covers remain entirely visible: only real scores receive the rank strip.
                    if (includeScores && played) {
                        rect(this, x, y + 75f, JACKET_SIZE, 19f, withAlpha(color("#17191d"), .84f))
                        text(this, ScoreRules.calculateRank(requireNotNull(entry.achievement)), x + 47f, y + 88.5f, 12f, color("#f3ddb0"), 800, Paint.Align.CENTER, .5f)
                    }
                }
            } finally {
                jacket?.recycle()
            }
            if (entry.isUtage) {
                paint.style = Paint.Style.STROKE
                paint.color = palette.utage
                paint.strokeWidth = 1.5f
                canvas.drawRoundRect(destination, 6f, 6f, paint)
                paint.style = Paint.Style.FILL
                val kind = entry.utageKind?.trim()?.takeIf(String::isNotEmpty)
                val label = kind ?: labels.utageBadge
                drawChartBadge(canvas, label, x, y, withAlpha(color("#351f2b"), .91f), color("#f7c0dc"))
            } else {
                val isDx = entry.type.equals("dx", true)
                drawChartBadge(canvas, if (isDx) "DX" else "STD", x, y, withAlpha(color("#17191d"), .86f),
                    color(if (isDx) "#f3d298" else "#b6d3e1"))
            }
            text(canvas, entry.songTitle, x, y + 110f, 10.2f, palette.primary, 600, maxWidth = JACKET_SIZE)
            if (!includeScores) return
            if (played) {
                val value = format(requireNotNull(entry.achievement), 4)
                text(canvas, value, x, y + 129f, 13.3f, palette.primary, 750, tracking = -.35f)
                val advance = measure(value, 13.3f, 750) - .35f * (value.length - 1)
                text(canvas, "%", x + advance, y + 129f, 8.5f, palette.secondary, 500)
            } else text(canvas, labels.unplayed, x, y + 129f, 11f, palette.subtle, 500, maxWidth = JACKET_SIZE)
            if (!played) return
            var badgeX = x
            ScoreRules.displayFc(entry.fc)?.takeIf(String::isNotBlank)?.let { label ->
                badgeX += badge(canvas, label, badgeX, y + 145f, if (label.startsWith("AP")) color("#bf9b58") else palette.green) + 4f
            }
            syncLabel(entry.fs)?.takeIf(String::isNotBlank)?.let { label ->
                badge(canvas, label, badgeX, y + 145f, color(if (label.startsWith("FDX")) {
                    if (darkTheme) "#e8a957" else "#c6802e"
                } else "#879fbd"))
            }
        }

        private fun drawChartBadge(
            canvas: Canvas,
            label: String,
            x: Float,
            y: Float,
            @ColorInt background: Int,
            @ColorInt foreground: Int,
        ) {
            setText(7.4f, foreground, 800)
            val ink = Rect().also { paint.getTextBounds(label, 0, label.length, it) }
            val content = if (ink.width() > 75) ellipsized(label, 75f) else label
            paint.getTextBounds(content, 0, content.length, ink)
            val right = x + JACKET_SIZE - 4f
            val top = y + 4f
            val left = right - ink.width() - 10f
            roundRect(canvas, RectF(left, top, right, top + ink.height() + 6f), background, 3f)
            setText(7.4f, foreground, 800)
            canvas.drawText(content, left + 5f - ink.left, top + 3f - ink.top, paint)
        }

        private fun badge(canvas: Canvas, label: String, x: Float, baseline: Float, @ColorInt foreground: Int): Float {
            val width = measure(label, 8f, 700) + 9f
            roundRect(canvas, RectF(x, baseline - 10f, x + width, baseline + 4f), withAlpha(foreground, .10f), 3f)
            text(canvas, label, x + 4.5f, baseline, 8f, foreground, 700)
            return width
        }

        private fun drawFooter(canvas: Canvas, top: Float) {
            line(canvas, 44f, top + 5f, 1416f, top + 5f)
            text(canvas, "made with maimaid", 44f, top + 41f, 12f, palette.accent, 650, tracking = .2f)
            text(canvas, "DESIGNED BY SHIKOCHIN", 44f, top + 59f, 7.5f, palette.secondary, 500, tracking = 2f)
            text(canvas, labels.version, 1416f, top + 40f, 9f, palette.secondary, 500, Paint.Align.RIGHT)
            text(canvas, date, 1416f, top + 58f, 8f, palette.subtle, 500, Paint.Align.RIGHT, .8f)
        }


        private fun text(
            canvas: Canvas, value: String, x: Float, baseline: Float, size: Float, @ColorInt color: Int,
            weight: Int = 500, align: Paint.Align = Paint.Align.LEFT, tracking: Float = 0f, maxWidth: Float? = null,
        ) {
            setText(size, color, weight)
            val content = if (maxWidth != null && paint.measureText(value) > maxWidth) ellipsized(value, maxWidth) else value
            val width = paint.measureText(content) + tracking * (content.length - 1).coerceAtLeast(0)
            var cursor = when (align) {
                Paint.Align.RIGHT -> x - width
                Paint.Align.CENTER -> x - width / 2
                else -> x
            }
            if (tracking == 0f) canvas.drawText(content, cursor, baseline, paint)
            else {
                var index = 0
                while (index < content.length) {
                    val next = index + Character.charCount(content.codePointAt(index))
                    canvas.drawText(content, index, next, cursor, baseline, paint)
                    cursor += paint.measureText(content, index, next) + tracking
                    index = next
                }
            }
        }

        private fun setText(size: Float, @ColorInt color: Int, weight: Int) {
            paint.style = Paint.Style.FILL
            paint.shader = null
            paint.color = color
            paint.textSize = size
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = typefaces.getOrPut(weight) { Typeface.create(font, weight, false) }
        }

        private fun measure(value: String, size: Float, weight: Int): Float {
            setText(size, palette.primary, weight)
            return paint.measureText(value)
        }

        private fun inkAscent(value: String, size: Float, weight: Int): Float {
            setText(size, palette.primary, weight)
            return -Rect().also { paint.getTextBounds(value, 0, value.length, it) }.top.toFloat()
        }

        private fun ellipsized(value: String, maxWidth: Float): String {
            val ellipsisWidth = paint.measureText("…")
            if (maxWidth < ellipsisWidth) return ""
            var count = paint.breakText(value, true, maxWidth - ellipsisWidth, null)
            if (count > 0 && count < value.length && Character.isHighSurrogate(value[count - 1])) count--
            return value.take(count) + "…"
        }

        private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, @ColorInt color: Int = palette.line, width: Float = .8f) {
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = color
            paint.strokeWidth = width
            canvas.drawLine(x1, y1, x2, y2, paint)
            paint.style = Paint.Style.FILL
        }

        private fun rect(canvas: Canvas, x: Float, y: Float, width: Float, height: Float, @ColorInt color: Int) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawRect(x, y, x + width, y + height, paint)
        }

        private fun roundRect(canvas: Canvas, bounds: RectF, @ColorInt color: Int, radius: Float) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawRoundRect(bounds, radius, radius, paint)
        }

        private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, @ColorInt color: Int) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawCircle(x, y, radius, paint)
        }
    }

    private class Palette(dark: Boolean, isUtage: Boolean) {
        val background = color(if (dark) "#111316" else "#f6f6f6")
        val header = color(if (dark) "#181b20" else "#f1f1f1")
        val primary = color(if (dark) "#eef0f2" else "#292929")
        val secondary = color(if (dark) "#9a9fa9" else "#898989")
        val subtle = color(if (dark) "#5d646f" else "#b6b6b6")
        val line = color(if (dark) "#2c3139" else "#e0e0e0")
        val accent = color(if (isUtage) {
            if (dark) "#dba9bf" else "#ab6c87"
        } else if (dark) "#b0bbc6" else "#777777")
        val wash = color(if (dark) "#242931" else "#e9e9e9")
        val green = color(if (dark) "#91b39f" else "#75a18e")
        val utage = color(if (dark) "#e295ba" else "#be658f")
        val sectionAccent = if (isUtage) utage else green
    }

    private fun decodeSampledBitmap(file: File): Bitmap? {
        val target = JACKET_SIZE * OUTPUT_SCALE
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= target && bounds.outHeight / (sampleSize * 2) >= target) sampleSize *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
    }

    private fun centerCropSource(width: Int, height: Int): Rect = if (width > height) {
        val offset = (width - height) / 2
        Rect(offset, 0, offset + height, height)
    } else {
        val offset = (height - width) / 2
        Rect(0, offset, width, offset + width)
    }

    private fun syncLabel(value: String?): String? = ScoreRules.displayFs(value)?.let { if (it == "S") "SYNC" else it }
    private fun rankLabel(achievement: Double): String = RankThresholds.first { achievement >= it.first }.second
    private fun format(value: Double, decimals: Int): String = String.format(Locale.ROOT, "%.${decimals}f", value)
    @ColorInt private fun color(value: String): Int = Color.parseColor(value)
    @ColorInt private fun withAlpha(@ColorInt value: Int, alpha: Float): Int = Color.argb((alpha * 255).roundToInt(), Color.red(value), Color.green(value), Color.blue(value))

    private const val OUTPUT_WIDTH = 3840
    private const val OUTPUT_SCALE = OUTPUT_WIDTH * 1f / WIDTH
    private const val MAX_WEBP_EDGE = 16383f
    private const val MAX_OUTPUT_PIXELS = 56_000_000f
    private val RankThresholds = listOf(
        Triple(100.5, "SSS+", "#c28a9e"), Triple(100.0, "SSS", "#c3a164"),
        Triple(99.5, "SS+", "#a08abb"), Triple(99.0, "SS", "#829fc0"),
        Triple(98.0, "S+", "#74a79d"), Triple(97.0, "S", "#94a57b"),
        Triple(94.0, "AAA", "#b39c83"), Triple(90.0, "AA", "#9d99ad"),
        Triple(80.0, "A", "#879aa8"), Triple(75.0, "BBB", "#a3978f"),
        Triple(70.0, "BB", "#99929e"), Triple(60.0, "B", "#878592"),
        Triple(50.0, "C", "#7d8087"), Triple(Double.NEGATIVE_INFINITY, "D", "#686c74"),
    )
}
