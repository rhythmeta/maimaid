package org.rhythmeta.maimaid.ui.best

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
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
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.withClip
import coil.imageLoader
import coil.request.ImageRequest
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.Best50State
import org.rhythmeta.maimaid.core.data.Best50StatsCalculator
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.RatingUtils
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors

/** Native Canvas implementation of the approved Best Studio export design. */
internal object Best50ImageExporter {
    suspend fun renderToCache(
        context: Context,
        state: Best50State,
        userName: String?,
        version: String?,
        coverImageStore: CoverImageStore,
        darkTheme: Boolean,
        server: String = "jp",
        avatarModel: Any? = null,
        exportConfiguration: Best50ExportConfiguration = Best50ExportConfiguration(),
    ): File? = withContext(Dispatchers.Default) {
        try {
            val serverNameResource = when (server.lowercase(Locale.ROOT)) {
                "cn" -> R.string.server_cn
                "intl", "us", "usa" -> R.string.server_intl
                else -> R.string.server_jp
            }
            val serverLabel = context.getString(serverNameResource)
            val labels = Labels(
                player = userName?.trim()?.takeIf(String::isNotEmpty)
                    ?: context.getString(R.string.default_profile_name),
                version = listOfNotNull(version?.takeIf(String::isNotBlank), serverLabel).joinToString(" · "),
                newSection = context.getString(R.string.best50_export_new_title),
                oldSection = context.getString(R.string.best50_export_old_title),
                ranks = context.getString(R.string.best50_export_rank_distribution),
                stars = context.getString(R.string.best50_export_dx_star_distribution),
                noData = context.getString(R.string.best50_empty),
                noScores = context.getString(R.string.best50_export_no_scores),
                emptyDescription = context.getString(R.string.best50_export_empty_description),
                filterSummary = Best50ExportFilterSummaryLabels(
                    filterTitle = context.getString(R.string.best50_export_filter_title),
                    configurationTitle = context.getString(R.string.best50_export_configuration_title),
                    theoreticalTitle = context.getString(R.string.best50_theoretical),
                    defaultConstant = context.getString(R.string.best50_export_constant_default),
                    fittedConstant = context.getString(R.string.best50_export_constant_fitted),
                    versionConstant = context.getString(R.string.best50_export_constant_version),
                    groupLabels = mapOf(
                        "difficulty" to context.getString(R.string.best50_export_filter_difficulty),
                        "level" to context.getString(R.string.best50_export_filter_level),
                        "genre" to context.getString(R.string.best50_export_filter_category),
                        "type" to context.getString(R.string.best50_export_filter_type),
                        "rank" to context.getString(R.string.best50_export_filter_rank),
                        "stars" to context.getString(R.string.best50_export_filter_dx_stars),
                        "fc" to context.getString(R.string.best50_export_filter_fc),
                        "fs" to context.getString(R.string.best50_export_filter_fs),
                    ),
                ),
            )
            val avatar = loadAvatar(context, avatarModel)
            try {
                val bitmap = Renderer(
                    state,
                    coverImageStore,
                    darkTheme,
                    labels,
                    ResourcesCompat.getFont(context, R.font.sora) ?: Typeface.DEFAULT,
                    avatar,
                    exportConfiguration,
                ).render()
                try {
                    withContext(Dispatchers.IO) {
                        // Keep the 4K render while reducing storage and transfer size with lossy WebP.
                        @Suppress("DEPRECATION")
                        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            // The legacy encoder is lossy at quality 90 on the minimum API 29.
                            Bitmap.CompressFormat.WEBP
                        }
                        // A distinct URI per export also prevents stale system thumbnail caches.
                        File.createTempFile("maimaid-best50-4k-", ".webp", context.cacheDir).also { destination ->
                            destination.outputStream().use { output ->
                                check(bitmap.compress(format, 90, output))
                            }
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
            } finally {
                avatar?.recycle()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: OutOfMemoryError) {
            Log.e("Best50ImageExporter", "Not enough memory to render Best image", error)
            null
        } catch (error: Exception) {
            Log.e("Best50ImageExporter", "Could not render Best image", error)
            null
        }
    }

    private suspend fun loadAvatar(context: Context, model: Any?): Bitmap? {
        if (model == null) return null
        return try {
            val request = ImageRequest.Builder(context)
                .data(model)
                .size(ceil(64f * OUTPUT_SCALE).toInt())
                .allowHardware(false)
                .build()
            // Coil owns its cached bitmap; recycle only our independent export copy.
            context.imageLoader.execute(request).drawable
                ?.toBitmap(config = Bitmap.Config.ARGB_8888)
                ?.copy(Bitmap.Config.ARGB_8888, false)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.w("Best50ImageExporter", "Could not load profile avatar", error)
            null
        }
    }

    private data class Labels(
        val player: String,
        val version: String,
        val newSection: String,
        val oldSection: String,
        val ranks: String,
        val stars: String,
        val noData: String,
        val noScores: String,
        val emptyDescription: String,
        val filterSummary: Best50ExportFilterSummaryLabels,
    )

    private class Renderer(
        private val state: Best50State,
        private val covers: CoverImageStore,
        private val darkTheme: Boolean,
        private val labels: Labels,
        private val font: Typeface,
        private val avatar: Bitmap?,
        private val exportConfiguration: Best50ExportConfiguration,
    ) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        private val palette = Palette(darkTheme)
        private val typefaces = mutableMapOf<Int, Typeface>()
        private val entries = state.b15 + state.b35
        private val distributions = Best50ExportDistributionCalculator.calculate(entries)
        private val filterSummary = Best50ExportFilterSummary.layout(
            exportConfiguration,
            labels.filterSummary,
            ::measure,
        )

        fun render(): Bitmap {
            val sections = listOf(
                ExportSection(labels.newSection, NewAccent, state.b15, true),
                ExportSection(labels.oldSection, OldAccent, state.b35, false),
            ).filter { it.entries.isNotEmpty() }
            val leadIn = if (entries.isEmpty()) 0 else 24
            val emptyHeight = if (entries.isEmpty()) 240 else 0
            val sectionTop = filterSummary?.let { it.backgroundBottom + 24f } ?: (HEADER_HEIGHT + leadIn).toFloat()
            val height = sectionTop + sections.sumOf { sectionHeight(it.entries.size) } + emptyHeight + FOOTER_HEIGHT
            val bitmap = createBitmap(OUTPUT_WIDTH, (height * OUTPUT_SCALE).roundToInt())
            try {
                val canvas = Canvas(bitmap)
                canvas.scale(OUTPUT_SCALE, OUTPUT_SCALE)
                canvas.drawColor(palette.background)
                val rowCenter = (165f + (filterSummary?.top ?: HEADER_HEIGHT.toFloat())) / 2f
                drawHeader(canvas, filterSummary?.backgroundBottom ?: HEADER_HEIGHT.toFloat(), rowCenter)
                drawFilterSummary(canvas)
                drawHeaderRings(canvas)
                var top = sectionTop
                sections.forEach { section ->
                    drawSection(canvas, section, top)
                    top += sectionHeight(section.entries.size)
                }
                if (entries.isEmpty()) {
                    text(
                        canvas,
                        labels.noScores,
                        CANVAS_WIDTH / 2f,
                        sectionTop + 90f,
                        25f,
                        palette.secondary,
                        600,
                        Paint.Align.CENTER
                    )
                    text(
                        canvas,
                        labels.emptyDescription,
                        CANVAS_WIDTH / 2f,
                        sectionTop + 128f,
                        14f,
                        palette.secondary,
                        align = Paint.Align.CENTER,
                        maxWidth = CANVAS_WIDTH - 88f
                    )
                }
                drawFooter(canvas, height - 78f)
                return bitmap
            } catch (error: Throwable) {
                bitmap.recycle()
                throw error
            }
        }

        private fun drawHeader(canvas: Canvas, backgroundBottom: Float, rowCenter: Float) {
            paint.shader = RadialGradient(
                CANVAS_WIDTH * .83f,
                HEADER_HEIGHT * .55f,
                CANVAS_WIDTH * .7f,
                intArrayOf(color(if (darkTheme) "#252b33" else "#e8e8e8"), palette.header),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, CANVAS_WIDTH.toFloat(), backgroundBottom, paint)
            paint.shader = null
            canvas.withClip(0f, 0f, CANVAS_WIDTH.toFloat(), HEADER_HEIGHT.toFloat()) {
                text(
                    this,
                    entries.size.toString().padStart(2, '0'),
                    CANVAS_WIDTH - 73f,
                    198f,
                    218f,
                    withAlpha(palette.accent, .055f),
                    800,
                    Paint.Align.RIGHT,
                    tracking = -18f
                )
            }
            text(
                canvas,
                "DX RATING",
                CANVAS_WIDTH - 49f,
                58f,
                12f,
                palette.accent,
                600,
                Paint.Align.RIGHT,
                tracking = 2.5f
            )
            roundRect(canvas, 44f, 54f, 64f, 64f, withAlpha(palette.accent, .094f), 20f)
            if (avatar != null) {
                val destination = RectF(44f, 54f, 108f, 118f)
                val clip = Path().apply { addRoundRect(destination, 20f, 20f, Path.Direction.CW) }
                canvas.withClip(clip) {
                    paint.color = Color.WHITE
                    paint.isFilterBitmap = true
                    drawBitmap(avatar, centerCropSource(avatar.width, avatar.height), destination, paint)
                }
            } else {
                circle(canvas, 76f, 78f, 7f, palette.accent)
                canvas.drawArc(RectF(60f, 90f, 92f, 114f), 180f, 180f, true, paint)
            }
            text(canvas, labels.player, 126f, 86f, 29f, palette.primary, 700, maxWidth = 430f)
            text(canvas, labels.version, 126f, 108f, 11f, palette.secondary, 500, maxWidth = 540f)
            val total = state.total.toString()
            setText(94f, Color.WHITE, 800)
            val totalWidth = trackedWidth(total, -5f)
            val totalLeft = CANVAS_WIDTH - 42f - totalWidth
            paint.shader = ratingShader(state.total, totalLeft, totalLeft + totalWidth)
            drawTrackedText(canvas, total, totalLeft, 145f, -5f)
            paint.shader = null
            line(canvas, 44f, 165f, CANVAS_WIDTH - 44f, 165f, withAlpha(palette.accent, .17f))
            val newRating = state.b15.sumOf(RatingUtils.Entry::rating).toString()
            val oldRating = state.b35.sumOf(RatingUtils.Entry::rating).toString()
            val summary = "B${state.b15.size} $newRating B${state.b35.size} $oldRating"
            val summaryBaseline = rowCenter - inkBounds(summary, 20f, 700).exactCenterY()
            circle(canvas, 49f, rowCenter, 3.5f, NewAccent)
            text(canvas, "B${state.b15.size}", 62f, summaryBaseline, 20f, NewAccent, 700)
            text(canvas, newRating, 120f, summaryBaseline, 20f, palette.primary, 700, tracking = -.5f)
            line(canvas, 234f, rowCenter - 10.5f, 234f, rowCenter + 10.5f, withAlpha(palette.accent, .17f))
            circle(canvas, 263f, rowCenter, 3.5f, OldAccent)
            text(canvas, "B${state.b35.size}", 276f, summaryBaseline, 20f, OldAccent, 700)
            text(canvas, oldRating, 336f, summaryBaseline, 20f, palette.primary, 700, tracking = -.5f)
            drawDistribution(canvas, distributions.ranks, labels.ranks, 558f, stars = false, centerY = rowCenter)
            drawDistribution(canvas, distributions.dxStars, labels.stars, 1001f, stars = true, centerY = rowCenter)
        }

        private fun drawFilterSummary(canvas: Canvas) {
            val summary = filterSummary ?: return
            line(canvas, 44f, summary.top, CANVAS_WIDTH - 44f, summary.top, withAlpha(palette.accent, .17f))
            summary.texts.forEach { run ->
                val foreground = when (run.tone) {
                    Best50ExportFilterTone.Primary -> palette.primary
                    Best50ExportFilterTone.Secondary -> palette.secondary
                    Best50ExportFilterTone.Basic -> color("#4eae79")
                    Best50ExportFilterTone.Advanced -> color("#b58b3c")
                    Best50ExportFilterTone.Expert -> color("#d67580")
                    Best50ExportFilterTone.Master -> color("#9d7bcc")
                    Best50ExportFilterTone.Remaster -> color("#ad91c5")
                    Best50ExportFilterTone.Ap -> color("#b49a5c")
                    Best50ExportFilterTone.Fc -> color("#79a57b")
                    Best50ExportFilterTone.Fdx -> color("#c68e49")
                    Best50ExportFilterTone.Fs -> color("#879fbd")
                }
                var value = run.text
                var left = run.x
                // Keep the separator and value in one layout run so they wrap together.
                val separator = " / "
                if (value.startsWith(separator)) {
                    text(canvas, separator, left, run.baseline, run.size, palette.primary, run.weight)
                    left += measure(separator, run.size, run.weight)
                    value = value.removePrefix(separator)
                }
                text(canvas, value, left, run.baseline, run.size, foreground, run.weight)
            }
        }

        private fun drawHeaderRings(canvas: Canvas) {
            // Above the transparent annotation, beneath score cards, continuing past the header.
            listOf(259f to .25f, 298f to .16f, 344f to .1f).forEach { (radius, alpha) ->
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = .8f
                paint.color = withAlpha(palette.accent, alpha)
                canvas.drawCircle(CANVAS_WIDTH - 165f, 105f, radius, paint)
            }
            paint.style = Paint.Style.FILL
        }

        private fun drawDistribution(
            canvas: Canvas,
            distribution: Best50ExportDistribution,
            title: String,
            x: Float,
            stars: Boolean,
            centerY: Float,
        ) {
            val width = 415f
            fun legend(size: Float): List<LegendItem> {
                var row = 0
                var cursor = 0f
                return distribution.buckets.map { bucket ->
                    val label = if (stars) "${bucket.key} ★" else bucket.key
                    val value = "$label · ${bucket.count}"
                    val itemWidth = 10f + measure(value, size, 500)
                    if (cursor > 0 && cursor + itemWidth > width) {
                        row++
                        cursor = 0f
                    }
                    LegendItem(value, bucketColor(bucket.key, stars), cursor, row).also {
                        cursor += itemWidth + 13f
                    }
                }
            }
            var size = 9f
            var items = legend(size)
            if ((items.lastOrNull()?.row ?: 0) > 1) {
                size = 8f
                items = legend(size)
            }
            fun baseline(item: LegendItem): Float = if (items.last().row == 0) 210f else 204f + item.row * 12f
            var inkTop = minOf(187f, 180f + inkBounds(title, 9f, 600).top)
            var inkBottom = 195f
            val emptyLabel = if (stars) labels.noData else labels.noScores
            if (items.isEmpty()) {
                val bounds = inkBounds(emptyLabel, 9f, 400)
                inkTop = minOf(inkTop, 210f + bounds.top)
                inkBottom = maxOf(inkBottom, 210f + bounds.bottom)
            } else {
                items.forEach { item ->
                    val bounds = inkBounds(item.text, size, 500)
                    inkTop = minOf(inkTop, baseline(item) + bounds.top, baseline(item) - 5.5f)
                    inkBottom = maxOf(inkBottom, baseline(item) + bounds.bottom, baseline(item) - .5f)
                }
            }
            canvas.save()
            try {
                canvas.translate(0f, centerY - (inkTop + inkBottom) / 2f)
                text(canvas, title, x, 180f, 9f, palette.secondary, 600)
                roundRect(canvas, x, 187f, width, 8f, palette.line, 4f)
                val clip = Path().apply {
                    addRoundRect(RectF(x, 187f, x + width, 195f), 4f, 4f, Path.Direction.CW)
                }
                canvas.withClip(clip) {
                    var offset = 0f
                    distribution.buckets.forEachIndexed { index, bucket ->
                        val segmentWidth = if (index == distribution.buckets.lastIndex) width - offset else width * bucket.proportion
                        roundRect(this, x + offset, 187f, segmentWidth, 8f, bucketColor(bucket.key, stars))
                        if (index > 0) line(this, x + offset, 187f, x + offset, 195f, palette.header)
                        offset += segmentWidth
                    }
                }
                if (items.isEmpty()) {
                    text(canvas, emptyLabel, x, 210f, 9f, palette.subtle)
                } else {
                    items.forEach { item ->
                        circle(canvas, x + item.x + 2.5f, baseline(item) - 3f, 2.5f, item.color)
                        text(canvas, item.text, x + item.x + 10f, baseline(item), size, palette.secondary, 500)
                    }
                }
            } finally {
                canvas.restore()
            }
        }

        private fun bucketColor(key: String, stars: Boolean): Int = if (stars) {
            StarColors[key.toInt()]
        } else {
            RankColors[Best50ExportDistributionCalculator.rankOrder.indexOf(key)]
        }

        private fun drawSection(canvas: Canvas, section: ExportSection, top: Float) {
            val baseline = top + 35f
            val captionBaseline = top + 48f
            setText(27f, palette.primary, 700)
            val ratingBounds = Rect().also {
                paint.getTextBounds("0123456789", 0, 10, it)
            }
            setText(8f, palette.secondary, 500)
            val caption = "NEW RATING OLD RATING"
            val captionBounds = Rect().also {
                paint.getTextBounds(caption, 0, caption.length, it)
            }
            val groupTop = baseline + ratingBounds.top
            val groupBottom = captionBaseline + captionBounds.bottom
            val groupHeight = groupBottom - groupTop
            roundRect(canvas, 44f, groupTop, 4f, groupHeight, section.accent, 2f)
            val titleWidth = measure(section.title, 30f, 700)
            val titleBounds = Rect().also {
                paint.getTextBounds(section.title, 0, section.title.length, it)
            }
            val titleBaseline = (groupTop + groupBottom) / 2 - titleBounds.exactCenterY()
            text(canvas, section.title, 60f, titleBaseline, 30f, palette.primary, 700)
            val count = "B${section.entries.size}"
            val countWidth = maxOf(54f, measure(count, 16f, 700) + 20f)
            val countLeft = 60f + titleWidth + 15f
            roundRect(
                canvas,
                countLeft,
                groupTop,
                countWidth,
                groupHeight,
                withAlpha(section.accent, .086f),
                7f
            )
            setText(16f, section.accent, 700)
            val countBounds = Rect().also {
                paint.getTextBounds(count, 0, count.length, it)
            }
            text(
                canvas,
                count,
                countLeft + countWidth / 2,
                (groupTop + groupBottom) / 2 - countBounds.exactCenterY(),
                16f,
                section.accent,
                700,
                Paint.Align.CENTER
            )
            text(
                canvas,
                section.entries.sumOf(RatingUtils.Entry::rating).toString(),
                CANVAS_WIDTH - 44f,
                baseline,
                27f,
                palette.primary,
                700,
                Paint.Align.RIGHT,
                tracking = -.5f
            )
            text(
                canvas,
                if (section.isNew) "NEW RATING" else "OLD RATING",
                CANVAS_WIDTH - 45f,
                captionBaseline,
                8f,
                palette.secondary,
                500,
                Paint.Align.RIGHT,
                tracking = 1.4f
            )
            val stats = requireNotNull(Best50StatsCalculator.calculate(section.entries))
            val averages = listOf(
                Triple(
                    CANVAS_WIDTH - 776f,
                    format(stats.averageConstant, 2),
                    "AVG. CONSTANT"
                ),
                Triple(CANVAS_WIDTH - 628f, format(stats.averageAchievement, 4) + "%", "AVG. ACHIEVEMENT"),
                Triple(
                    CANVAS_WIDTH - 480f,
                    if (stats.hasDxData) format(stats.dxAchievement, 2) + "%" else "—",
                    "AVG. DX SCORE"
                ),
                Triple(
                    CANVAS_WIDTH - 340f,
                    if (stats.hasDxData) "${stats.dxStars} ★" else "—",
                    "AVG. DX STARS"
                ),
                Triple(
                    CANVAS_WIDTH - 188f,
                    format(
                        section.entries.sumOf(RatingUtils.Entry::rating).toDouble() / section.entries.size,
                        1
                    ),
                    "AVG. RATING"
                ),
            )
            averages.forEach { (right, value, label) ->
                text(canvas, value, right, baseline, 15f, palette.secondary, 600, Paint.Align.RIGHT)
                text(
                    canvas,
                    label,
                    right,
                    captionBaseline,
                    7.5f,
                    palette.secondary,
                    align = Paint.Align.RIGHT,
                    tracking = .8f
                )
            }
            section.entries.forEachIndexed { index, entry ->
                drawSongCard(
                    canvas,
                    entry,
                    SECTION_PADDING + (index % COLUMNS) * (CARD_WIDTH + CARD_SPACING),
                    top + SECTION_HEADER_HEIGHT + (index / COLUMNS) * (CARD_HEIGHT + CARD_SPACING)
                )
            }
        }

        private fun drawSongCard(canvas: Canvas, entry: RatingUtils.Entry, left: Float, top: Float) {
            val difficulty = difficultyColor(entry.difficulty)
            roundRect(canvas, left, top, CARD_WIDTH, CARD_HEIGHT, palette.card, 12f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = .8f
            paint.color = palette.line
            canvas.drawRoundRect(RectF(left, top, left + CARD_WIDTH, top + CARD_HEIGHT), 12f, 12f, paint)
            paint.style = Paint.Style.FILL
            roundRect(canvas, left, top + 14f, 3f, JACKET_SIZE.toFloat(), difficulty, 1.5f)
            drawJacket(canvas, entry, left + 11f, top + 14f)
            val textLeft = left + 102f
            text(
                canvas,
                entry.title,
                textLeft,
                top + 24f,
                12f,
                palette.primary,
                650,
                maxWidth = CARD_WIDTH - 112f
            )
            text(
                canvas,
                format(entry.achievement, 4) + "%",
                textLeft,
                top + 49f,
                20f,
                palette.primary,
                750,
                tracking = -.65f
            )
            val levelWidth = badge(
                canvas,
                format(entry.level, 1),
                textLeft,
                top + 70f,
                difficulty,
                withAlpha(difficulty, .106f)
            )
            text(canvas, "→", textLeft + levelWidth + 7f, top + 70f, 13f, palette.primary, 800)
            val ratingText = entry.rating.toString()
            setText(14f, palette.primary, 750)
            val ratingBounds = Rect().also { paint.getTextBounds(ratingText, 0, ratingText.length, it) }
            // Center the visible digits on the difficulty badge, rather than sharing a baseline.
            val ratingBaseline = top + 67f - ratingBounds.exactCenterY()
            text(
                canvas,
                ratingText,
                textLeft + levelWidth + 24f,
                ratingBaseline,
                14f,
                palette.primary,
                750
            )
            var badgeLeft = textLeft
            entry.fc?.takeIf(String::isNotBlank)?.let { fc ->
                val isAp = ScoreRules.canonicalFc(fc) in listOf("ap", "app")
                badgeLeft += badge(
                    canvas,
                    ScoreRules.displayFc(fc) ?: fc.uppercase(Locale.ROOT),
                    badgeLeft,
                    top + 90f,
                    color(if (isAp) "#bf9b58" else "#79a57b"),
                    withAlpha(color(if (isAp) "#c3a366" else "#7caa7e"), .094f)
                ) + 4f
            }
            entry.fs?.takeIf(String::isNotBlank)?.let { fs ->
                val isFdx = ScoreRules.canonicalFs(fs) in listOf("fsd", "fsdp")
                val display = ScoreRules.displayFs(fs)?.let {
                    if (it == "S") "SYNC" else it
                } ?: fs.uppercase(Locale.ROOT)
                badgeLeft += badge(
                    canvas,
                    display,
                    badgeLeft,
                    top + 90f,
                    color(
                        if (isFdx) {
                            if (darkTheme) "#e8a957" else "#c6802e"
                        } else "#879fbd"
                    ),
                    withAlpha(color(if (isFdx) "#d99236" else "#8ba7c3"), if (isFdx) .122f else .102f)
                ) + 4f
            }
            if (entry.dxScore > 0 && entry.maxDxScore > 0) {
                val stars = ScoreRules.dxStars(entry.dxScore, entry.maxDxScore)
                if (stars > 0) {
                    val tint = ScoreStatusColors.dxStar(stars, highContrastOnLight = !darkTheme).toArgb()
                    badgeLeft += badge(
                        canvas,
                        "$stars ★",
                        badgeLeft,
                        top + 90f,
                        tint,
                        withAlpha(tint, .11f)
                    ) + 7f
                }
            }
            val dxText =
                if (entry.dxScore > 0 && entry.maxDxScore > 0) "${entry.dxScore} / ${entry.maxDxScore}"
                else "— / ${entry.maxDxScore.takeIf { it > 0 } ?: "—"}"
            val dxWidth = measure(dxText, 8f)
            val remaining = left + CARD_WIDTH - 10f - badgeLeft
            val dxSize = if (dxWidth > remaining) (8f * remaining / dxWidth).coerceAtLeast(6f) else 8f
            text(canvas, dxText, badgeLeft, top + 90f, dxSize, palette.secondary, maxWidth = remaining)
        }

        private fun drawJacket(canvas: Canvas, entry: RatingUtils.Entry, left: Float, top: Float) {
            val destination = RectF(left, top, left + JACKET_SIZE, top + JACKET_SIZE)
            val jacket = covers.fileFor(entry.imageName)?.let(::decodeSampledBitmap)
            try {
                canvas.withClip(
                    Path().apply {
                        addRoundRect(destination, 7f, 7f, Path.Direction.CW)
                    }
                ) {
                    if (jacket == null) {
                        roundRect(this, left, top, JACKET_SIZE.toFloat(), JACKET_SIZE.toFloat(), palette.wash)
                        text(
                            this,
                            "♪",
                            left + JACKET_SIZE / 2f,
                            top + 49f,
                            26f,
                            palette.subtle,
                            align = Paint.Align.CENTER
                        )
                    } else {
                        paint.shader = null
                        paint.color = Color.WHITE
                        paint.isFilterBitmap = true
                        drawBitmap(jacket, centerCropSource(jacket.width, jacket.height), destination, paint)
                    }
                    roundRect(
                        this,
                        left,
                        top + JACKET_SIZE - 20f,
                        JACKET_SIZE.toFloat(),
                        20f,
                        color("#d4222222")
                    )
                    text(
                        this,
                        RatingUtils.rank(entry.achievement),
                        left + JACKET_SIZE / 2f,
                        top + JACKET_SIZE - 6f,
                        12f,
                        color(if (entry.achievement >= 100) "#f3ddb0" else "#f3e8cf"),
                        800,
                        Paint.Align.CENTER,
                        tracking = .7f
                    )
                }
            } finally {
                jacket?.recycle()
            }
            if (entry.songId > 0) {
                val id = entry.songId.toString()
                val idWidth = measure(id, 8f, 650) + 9f
                roundRect(canvas, left + 4f, top + 4f, idWidth, 16f, color("#e6222222"), 4f)
                text(canvas, id, left + 4f + idWidth / 2, top + 15f, 8f, Color.WHITE, 650, Paint.Align.CENTER)
            }
            val type = if (entry.type.equals("dx", ignoreCase = true)) "DX" else "STD"
            val typeWidth = if (type == "DX") 20f else 24f
            roundRect(
                canvas,
                left + JACKET_SIZE - typeWidth - 4f,
                top + 4f,
                typeWidth,
                16f,
                color("#e6222222"),
                4f
            )
            text(
                canvas,
                type,
                left + JACKET_SIZE - typeWidth / 2 - 4f,
                top + 15f,
                7.5f,
                color(if (type == "DX") "#f3d298" else "#b6d3e1"),
                800,
                Paint.Align.CENTER
            )
        }

        private fun badge(
            canvas: Canvas,
            value: String,
            x: Float,
            baseline: Float,
            @ColorInt foreground: Int,
            @ColorInt background: Int
        ): Float {
            val width = measure(value, 8f, 700) + 10f
            roundRect(canvas, x, baseline - 10f, width, 14f, background, 3f)
            text(canvas, value, x + 5f, baseline, 8f, foreground, 700)
            return width
        }

        private fun drawFooter(canvas: Canvas, top: Float) {
            line(canvas, 44f, top, CANVAS_WIDTH - 44f, top, palette.line)
            text(canvas, "made with maimaid", 44f, top + 35f, 12f, palette.accent, 600, tracking = .3f)
            text(canvas, "DESIGNED BY SHIKOCHIN", 44f, top + 53f, 7.5f, palette.secondary, 500, tracking = 2f)
            text(
                canvas,
                labels.version,
                CANVAS_WIDTH - 44f,
                top + 34f,
                9f,
                palette.secondary,
                align = Paint.Align.RIGHT
            )
            text(
                canvas,
                LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.ROOT)),
                CANVAS_WIDTH - 44f,
                top + 52f,
                8f,
                palette.subtle,
                align = Paint.Align.RIGHT,
                tracking = .8f
            )
        }

        private fun text(
            canvas: Canvas,
            value: String,
            x: Float,
            baseline: Float,
            size: Float,
            @ColorInt color: Int,
            weight: Int = 400,
            align: Paint.Align = Paint.Align.LEFT,
            tracking: Float = 0f,
            maxWidth: Float? = null
        ) {
            setText(size, color, weight)
            val content =
                if (maxWidth != null && paint.measureText(value) > maxWidth) ellipsized(value, maxWidth) else value
            val width = trackedWidth(content, tracking)
            val left = when (align) {
                Paint.Align.RIGHT -> x - width
                Paint.Align.CENTER -> x - width / 2
                else -> x
            }
            if (tracking == 0f)
                canvas.drawText(content, left, baseline, paint)
            else drawTrackedText(canvas, content, left, baseline, tracking)
        }

        private fun ellipsized(value: String, maxWidth: Float): String {
            val ellipsisWidth = paint.measureText("…")
            if (maxWidth < ellipsisWidth) return ""
            var count = paint.breakText(value, true, maxWidth - ellipsisWidth, null)
            if (count > 0 && count < value.length && Character.isHighSurrogate(value[count - 1])) count--
            return value.take(count) + "…"
        }

        private fun inkBounds(value: String, size: Float, weight: Int): Rect {
            setText(size, palette.primary, weight)
            return Rect().also { paint.getTextBounds(value, 0, value.length, it) }
        }

        private fun measure(value: String, size: Float, weight: Int = 400): Float {
            setText(size, palette.primary, weight)
            return paint.measureText(value)
        }

        private fun setText(size: Float, @ColorInt color: Int, weight: Int = 400) {
            paint.style = Paint.Style.FILL
            paint.shader = null
            paint.color = color
            paint.textSize = size
            paint.textAlign = Paint.Align.LEFT
            paint.typeface = typefaces.getOrPut(weight) { Typeface.create(font, weight, false) }
        }

        private fun trackedWidth(value: String, tracking: Float): Float =
            paint.measureText(value) + tracking * (value.length - 1).coerceAtLeast(0)

        private fun drawTrackedText(
            canvas: Canvas,
            value: String,
            x: Float,
            baseline: Float,
            tracking: Float
        ) {
            var cursor = x
            value.indices.forEach { index ->
                canvas.drawText(value, index, index + 1, cursor, baseline, paint)
                cursor += paint.measureText(value, index, index + 1) + tracking
            }
        }

        private fun roundRect(
            canvas: Canvas,
            x: Float,
            y: Float,
            width: Float,
            height: Float,
            @ColorInt color: Int,
            radius: Float = 0f
        ) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawRoundRect(RectF(x, y, x + width, y + height), radius, radius, paint)
        }

        private fun circle(
            canvas: Canvas,
            x: Float,
            y: Float,
            radius: Float,
            @ColorInt color: Int
        ) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawCircle(x, y, radius, paint)
        }

        private fun line(
            canvas: Canvas,
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
            @ColorInt color: Int
        ) {
            paint.shader = null
            paint.color = color
            paint.strokeWidth = 1f
            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        private fun ratingShader(rating: Int, left: Float, right: Float): Shader {
            val values = when {
                rating >= 15_000 -> listOf("#d4808d", "#c5a76b", "#91af70", "#71aaa0", "#7f9db9", "#ab8eae")
                rating >= 14_500 ->
                    if (darkTheme) listOf("#d8e3dc", "#f6fbf5", "#9eafa6")
                    else listOf("#7b958e", "#abbfb0", "#6f8d82")
                rating >= 14_000 -> listOf("#b7944c", "#d2b478", "#ae8b41")
                else -> listOf(ratingColor(rating), ratingColor(rating))
            }
            return LinearGradient(
                left,
                60f,
                maxOf(left + 1, right),
                145f,
                values.map(::color).toIntArray(),
                null,
                Shader.TileMode.CLAMP
            )
        }
    }

    private data class ExportSection(
        val title: String,
        @ColorInt val accent: Int,
        val entries: List<RatingUtils.Entry>,
        val isNew: Boolean
    )

    private data class LegendItem(
        val text: String,
        @ColorInt val color: Int,
        val x: Float,
        val row: Int
    )

    private class Palette(dark: Boolean) {
        val background = color(if (dark) "#111316" else "#f6f6f6")
        val header = color(if (dark) "#181b20" else "#f1f1f1")
        val card = color(if (dark) "#1d2026" else "#ffffff")
        val primary = color(if (dark) "#eef0f2" else "#292929")
        val secondary = color(if (dark) "#9a9fa9" else "#898989")
        val subtle = color(if (dark) "#5d646f" else "#b6b6b6")
        val line = color(if (dark) "#2c3139" else "#e0e0e0")
        val accent = color(if (dark) "#b0bbc6" else "#777777")
        val wash = color(if (dark) "#242931" else "#e9e9e9")
    }

    private fun decodeSampledBitmap(file: File): Bitmap? {
        val target = JACKET_SIZE * OUTPUT_SCALE
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (
            bounds.outWidth / (sampleSize * 2) >= target &&
            bounds.outHeight / (sampleSize * 2) >= target
        ) sampleSize *= 2
        return BitmapFactory.decodeFile(
            file.path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    }

    private fun centerCropSource(width: Int, height: Int): Rect = if (width > height) {
        val offset = (width - height) / 2
        Rect(offset, 0, offset + height, height)
    } else {
        val offset = (height - width) / 2
        Rect(0, offset, width, offset + width)
    }

    private fun sectionHeight(count: Int): Int =
        SECTION_HEADER_HEIGHT +
            ((count + COLUMNS - 1) / COLUMNS) * (CARD_HEIGHT.toInt() + CARD_SPACING.toInt()) + 12

    private fun format(value: Double, decimals: Int): String = String.format(
        Locale.ROOT,
        "%.${decimals}f",
        value
    )

    @ColorInt
    private fun color(value: String): Int = Color.parseColor(value)

    @ColorInt
    private fun withAlpha(@ColorInt value: Int, alpha: Float): Int = Color.argb(
        (alpha * 255).toInt(),
        Color.red(value),
        Color.green(value),
        Color.blue(value)
    )

    @ColorInt
    private fun difficultyColor(difficulty: String): Int = color(
        when {
            difficulty.contains("remaster", ignoreCase = true) ||
                difficulty.contains("re:master", ignoreCase = true) -> "#b09acb"
            difficulty.contains("master", ignoreCase = true) -> "#9d7bcc"
            difficulty.contains("expert", ignoreCase = true) -> "#e27782"
            difficulty.contains("advanced", ignoreCase = true) -> "#e2a142"
            else -> "#4eae79"
        }
    )

    private fun ratingColor(rating: Int): String = when {
        rating >= 13_000 -> "#9aa9b2"
        rating >= 12_000 -> "#bc8f70"
        rating >= 10_000 -> "#a08ac4"
        rating >= 7_000 -> "#d48c86"
        rating >= 4_000 -> "#c1ab5e"
        rating >= 2_000 -> "#76a98d"
        rating >= 1_000 -> "#7da1c1"
        else -> "#9fa9a4"
    }

    private const val COLUMNS = 5
    private const val CANVAS_WIDTH = 1460
    private const val OUTPUT_WIDTH = 3840
    private const val OUTPUT_SCALE = OUTPUT_WIDTH * 1f / CANVAS_WIDTH
    private const val SECTION_PADDING = 44f
    private const val CARD_SPACING = 12f
    private const val CARD_WIDTH =
        (CANVAS_WIDTH - SECTION_PADDING * 2 - CARD_SPACING * (COLUMNS - 1)) / COLUMNS
    private const val CARD_HEIGHT = 108f
    private const val JACKET_SIZE = 80
    private const val HEADER_HEIGHT = 220
    private const val SECTION_HEADER_HEIGHT = 76
    private const val FOOTER_HEIGHT = 100
    private val NewAccent = color("#cb907d")
    private val OldAccent = color("#75a18e")
    private val RankColors = listOf(
        "#c28a9e",
        "#c3a164",
        "#a08abb",
        "#829fc0",
        "#74a79d",
        "#94a57b",
        "#b39c83",
        "#9d99ad",
        "#879aa8",
        "#a3978f",
        "#99929e",
        "#878592",
        "#7d8087",
        "#686c74"
    ).map(::color)
    private val StarColors = listOf(
        "#8a909b",
        "#829eb9",
        "#77a8ac",
        "#a1ad7c",
        "#c4a465",
        "#cb936e",
        "#cb936e"
    ).map(::color)
}
