package org.rhythmeta.maimaid.ui.best

import java.text.BreakIterator
import java.util.Locale
import org.rhythmeta.maimaid.core.data.Best50ConstantMode
import org.rhythmeta.maimaid.core.data.Best50FilterSettings
import org.rhythmeta.maimaid.core.data.ScoreRules

internal data class Best50ExportFilterSummaryLabels(
    val filterTitle: String,
    val configurationTitle: String,
    val theoreticalTitle: String,
    val defaultConstant: String,
    val fittedConstant: String,
    val versionConstant: String,
    val groupLabels: Map<String, String>,
)

internal enum class Best50ExportFilterTone {
    Primary, Secondary, Basic, Advanced, Expert, Master, Remaster, Ap, Fc, Fdx, Fs,
}

internal data class Best50ExportFilterText(
    val text: String,
    val x: Float,
    val baseline: Float,
    val size: Float,
    val weight: Int = 500,
    val tone: Best50ExportFilterTone = Best50ExportFilterTone.Primary,
)

internal data class Best50ExportFilterLayout(
    val texts: List<Best50ExportFilterText>,
    val backgroundBottom: Float,
    val top: Float = 228f,
)

/** Produces paint-independent text fragments shared by every export theme. */
internal object Best50ExportFilterSummary {
    fun layout(
        configuration: Best50ExportConfiguration,
        labels: Best50ExportFilterSummaryLabels,
        measure: (String, Float, Int) -> Float,
    ): Best50ExportFilterLayout? {
        val groups = if (configuration.theoretical) emptyList() else groups(configuration.filters)
        val mode = if (configuration.theoretical) Best50ConstantMode.Version else configuration.constantMode
        if (!configuration.theoretical && groups.isEmpty() && mode == Best50ConstantMode.Server) return null

        val title = when {
            configuration.theoretical -> labels.theoreticalTitle
            groups.isNotEmpty() -> labels.filterTitle
            else -> labels.configurationTitle
        }
        val modeLabel = when (mode) {
            Best50ConstantMode.Server -> labels.defaultConstant
            Best50ConstantMode.Fitted -> labels.fittedConstant
            Best50ConstantMode.Version -> labels.versionConstant
        }
        val flow = TextFlow(measure)
        val header = flow.layout(
            listOf(
                Run(title, size = 12f, weight = 650),
                Run(modeLabel, gap = 16f, tone = Best50ExportFilterTone.Secondary),
            ),
            Left,
            251f,
        )
        val texts = header.texts.toMutableList()
        var baseline = header.baseline
        if (groups.isNotEmpty()) {
            var cursor = Left
            baseline += 25f
            val groupRuns = groups.map { group ->
                listOf(
                    Run(
                        labels.groupLabels[group.key] ?: group.key,
                        size = 9.5f,
                        tone = Best50ExportFilterTone.Secondary,
                    ),
                ) + group.values.mapIndexed { index, value ->
                    Run(
                        text = (if (index == 0) "" else " / ") + value.text,
                        gap = if (index == 0) 8f else 0f,
                        wrapInRemaining = index == 0,
                        tone = value.tone,
                    )
                }
            }
            val separateResults = groupRuns.sumOf { flow.width(it).toDouble() } +
                GroupGap * (groups.size - 1) > ContentWidth &&
                groups.any { it.key in ChartKeys } && groups.any { it.key !in ChartKeys }
            var onResultRow = false
            groups.zip(groupRuns).forEach { (group, runs) ->
                if (separateResults && group.key !in ChartKeys && !onResultRow) {
                    cursor = Left
                    baseline += LineHeight
                    onResultRow = true
                }
                val gap = if (cursor > Left) GroupGap else 0f
                if (cursor > Left && flow.width(runs) + gap > Right - cursor) {
                    cursor = Left
                    baseline += LineHeight
                } else {
                    cursor += gap
                }
                val result = flow.layout(runs, cursor, baseline)
                texts += result.texts
                cursor = result.x
                baseline = result.baseline
            }
        }
        return Best50ExportFilterLayout(texts, backgroundBottom = baseline + 16f)
    }

    private data class Value(
        val text: String,
        val tone: Best50ExportFilterTone = Best50ExportFilterTone.Primary,
    )

    private data class Group(val key: String, val values: List<Value>)

    private fun groups(filters: Best50FilterSettings): List<Group> = listOf(
        Group("difficulty", values(filters.selectedDifficulties, DifficultyOrder, ::difficulty)),
        Group("level", if (filters.hasLevelRangeFilter) {
            listOf(Value(String.format(Locale.ROOT, "%.1f – %.1f", filters.minLevel, filters.maxLevel)))
        } else emptyList()),
        Group("genre", values(filters.selectedCategories) { Value(it) }),
        Group("type", values(filters.selectedTypes, listOf("DX", "STD")) { value ->
            Value(when (value.lowercase(Locale.ROOT)) {
                "standard", "std" -> "STD"
                else -> value.uppercase(Locale.ROOT)
            })
        }),
        Group("rank", values(filters.selectedRanks, RankOrder) { Value(it.uppercase(Locale.ROOT)) }),
        Group("stars", filters.selectedDxStars.filter { it in ScoreRules.dxStarLevels }.sorted().map { Value("$it ★") }),
        Group("fc", values(filters.selectedFc, listOf("AP+", "AP", "FC+", "FC"), ::fc)),
        Group("fs", values(filters.selectedFs, listOf("FDX+", "FDX", "FS+", "FS", "SYNC"), ::fs)),
    ).filter { it.values.isNotEmpty() }

    private fun values(
        selection: Set<String>,
        order: List<String> = emptyList(),
        transform: (String) -> Value,
    ): List<Value> = selection.map(String::trim)
        .filter(String::isNotEmpty)
        .map(transform)
        .distinctBy(Value::text)
        .sortedWith(compareBy(
            { value -> order.indexOf(value.text).takeIf { it >= 0 } ?: Int.MAX_VALUE },
            Value::text,
        ))

    private fun difficulty(value: String): Value = when (
        value.lowercase(Locale.ROOT).replace(Regex("[\\s:_-]"), "")
    ) {
        "basic" -> Value("Basic", Best50ExportFilterTone.Basic)
        "advanced" -> Value("Advanced", Best50ExportFilterTone.Advanced)
        "expert" -> Value("Expert", Best50ExportFilterTone.Expert)
        "master" -> Value("Master", Best50ExportFilterTone.Master)
        "remaster" -> Value("Re:Master", Best50ExportFilterTone.Remaster)
        else -> Value(value)
    }

    private fun fc(value: String): Value {
        val text = when (ScoreRules.canonicalFc(value)) {
            "app" -> "AP+"
            "fcp" -> "FC+"
            else -> value.uppercase(Locale.ROOT)
        }
        val tone = when {
            text.startsWith("AP") -> Best50ExportFilterTone.Ap
            text.startsWith("FC") -> Best50ExportFilterTone.Fc
            else -> Best50ExportFilterTone.Primary
        }
        return Value(text, tone)
    }

    private fun fs(value: String): Value {
        val text = when (ScoreRules.canonicalFs(value)) {
            "fsdp" -> "FDX+"
            "fsd" -> "FDX"
            "fsp" -> "FS+"
            "sync" -> "SYNC"
            else -> value.uppercase(Locale.ROOT)
        }
        val tone = when {
            text.startsWith("FDX") -> Best50ExportFilterTone.Fdx
            text.startsWith("FS") || text == "SYNC" -> Best50ExportFilterTone.Fs
            else -> Best50ExportFilterTone.Primary
        }
        return Value(text, tone)
    }

    private data class Run(
        val text: String,
        val size: Float = 11f,
        val weight: Int = 500,
        val tone: Best50ExportFilterTone = Best50ExportFilterTone.Primary,
        val gap: Float = 0f,
        val wrapInRemaining: Boolean = false,
    )

    private data class FlowResult(val texts: List<Best50ExportFilterText>, val x: Float, val baseline: Float)

    private class TextFlow(private val measure: (String, Float, Int) -> Float) {
        private data class Measurement(val text: String, val size: Float, val weight: Int)
        private val measurements = mutableMapOf<Measurement, Float>()

        private fun width(text: String, size: Float, weight: Int): Float =
            measurements.getOrPut(Measurement(text, size, weight)) {
                val measured = measure(text, size, weight)
                if (measured.isFinite() && measured >= 0f) measured else text.codePointCount(0, text.length) * size
            }

        fun width(runs: List<Run>): Float = runs.mapIndexed { index, run ->
            width(run.text, run.size, run.weight) + if (index == 0) 0f else run.gap
        }.sum()

        fun layout(runs: List<Run>, startX: Float, startBaseline: Float): FlowResult {
            val texts = mutableListOf<Best50ExportFilterText>()
            var cursor = startX
            var baseline = startBaseline

            fun nextLine() {
                cursor = Left
                baseline += LineHeight
            }

            fun append(value: String, run: Run): Float {
                val measured = width(value, run.size, run.weight)
                // A single grapheme can itself exceed a line in an unusually wide font.
                // Scale that whole grapheme instead of clipping it or splitting its code points.
                val size = if (measured > ContentWidth) run.size * ContentWidth / measured else run.size
                texts += Best50ExportFilterText(value, cursor, baseline, size, run.weight, run.tone)
                return width(value, size, run.weight).coerceAtMost(ContentWidth)
            }

            for (run in runs) {
                val fullWidth = width(run.text, run.size, run.weight)
                var gap = if (cursor > Left) run.gap else 0f
                if (fullWidth + gap <= Right - cursor) {
                    cursor += gap
                    cursor += append(run.text, run)
                    continue
                }
                if (fullWidth <= ContentWidth && !run.wrapInRemaining) {
                    nextLine()
                    cursor += append(run.text, run)
                    continue
                }
                if (gap >= Right - cursor) {
                    nextLine()
                    gap = 0f
                }
                cursor += gap
                var chunk = ""
                for (grapheme in graphemes(run.text)) {
                    if (chunk.isNotEmpty() && width(chunk + grapheme, run.size, run.weight) > Right - cursor) {
                        cursor += append(chunk, run)
                        nextLine()
                        chunk = ""
                    }
                    if (chunk.isEmpty() && width(grapheme, run.size, run.weight) > Right - cursor && cursor > Left) {
                        nextLine()
                    }
                    if (chunk.isEmpty() && width(grapheme, run.size, run.weight) > ContentWidth) {
                        cursor += append(grapheme, run)
                    } else {
                        chunk += grapheme
                    }
                }
                if (chunk.isNotEmpty()) cursor += append(chunk, run)
            }
            return FlowResult(texts, cursor, baseline)
        }

        private fun graphemes(value: String): List<String> {
            val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
            iterator.setText(value)
            val result = mutableListOf<String>()
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                result += value.substring(start, end)
                start = end
                end = iterator.next()
            }
            return result
        }
    }

    private const val Left = 58f
    private const val Right = 1402f
    private const val ContentWidth = Right - Left
    private const val LineHeight = 22f
    private const val GroupGap = 25f
    private val ChartKeys = setOf("difficulty", "level", "genre", "type")
    private val DifficultyOrder = listOf("Basic", "Advanced", "Expert", "Master", "Re:Master")
    private val RankOrder = listOf(
        "SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D",
    )
}
