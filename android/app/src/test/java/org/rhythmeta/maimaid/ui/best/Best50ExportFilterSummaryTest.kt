package org.rhythmeta.maimaid.ui.best

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.core.data.Best50ConstantMode
import org.rhythmeta.maimaid.core.data.Best50FilterSettings

class Best50ExportFilterSummaryTest {
    @Test
    fun `active constant range is shown after difficulty with one decimal place`() {
        val layout = layout(Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedDifficulties = setOf("master"), minLevel = 13.7, maxLevel = 14.0,
        )))

        assertEquals("13.7 – 14.0", valueText(layout, "level"))
        assertEquals(
            listOf(labels.groupLabels.getValue("difficulty"), labels.groupLabels.getValue("level")),
            layout.texts.filter { it.size == 9.5f }.map { it.text },
        )
        assertInsideContent(layout)
    }

    @Test
    fun `default dormant and theoretical ranges do not appear in the annotation`() {
        listOf(
            Best50ExportConfiguration(filters = Best50FilterSettings(selectedDifficulties = setOf("master"))),
            Best50ExportConfiguration(filters = Best50FilterSettings(minLevel = 13.7, maxLevel = 14.0),
                constantMode = Best50ConstantMode.Fitted),
            Best50ExportConfiguration(theoretical = true, filters = Best50FilterSettings(
                selectedDifficulties = setOf("master"), minLevel = 13.7, maxLevel = 14.0,
            )),
        ).forEach { configuration ->
            val summary = layout(configuration)
            assertFalse(summary.texts.any { it.text == labels.groupLabels.getValue("level") })
        }
        assertNull(Best50ExportFilterSummary.layout(
            Best50ExportConfiguration(filters = Best50FilterSettings(minLevel = 13.7, maxLevel = 14.0)),
            labels, ::measure,
        ))
    }

    @Test
    fun `default calculation without filters leaves the original layout unchanged`() {
        assertNull(Best50ExportFilterSummary.layout(Best50ExportConfiguration(), labels, ::measure))
    }

    @Test
    fun `a changed constant mode has a compact configuration row`() {
        val layout = layout(Best50ExportConfiguration(constantMode = Best50ConstantMode.Fitted))

        assertEquals(listOf("Calculation settings", "Fitted constants"), layout.texts.map { it.text })
        assertEquals(228f, layout.top, 0f)
        assertEquals(267f, layout.backgroundBottom, 0f)
        val title = layout.texts.first()
        val mode = layout.texts.last()
        assertEquals(58f, title.x, 0f)
        assertEquals(251f, title.baseline, 0f)
        assertEquals(12f, title.size, 0f)
        assertEquals(650, title.weight)
        assertEquals(Best50ExportFilterTone.Primary, title.tone)
        assertEquals(title.x + measure(title.text, title.size, title.weight) + 16f, mode.x, 0.001f)
        assertEquals(11f, mode.size, 0f)
        assertEquals(Best50ExportFilterTone.Secondary, mode.tone)
    }

    @Test
    fun `theoretical export locks version constants and ignores stored filters without outcome text`() {
        val layout = layout(Best50ExportConfiguration(
            theoretical = true,
            constantMode = Best50ConstantMode.Fitted,
            filters = Best50FilterSettings(
                selectedDifficulties = setOf("basic"),
                selectedCategories = setOf("POPS & ANIME"),
                selectedFc = setOf("AP+"),
                selectedFs = setOf("FDX+"),
            ),
        ))

        assertEquals(listOf("Theoretical B50", "Version constants"), layout.texts.map { it.text })
        assertEquals(267f, layout.backgroundBottom, 0f)
        assertFalse(layout.texts.any { "101" in it.text || "AP+" in it.text || "FDX+" in it.text })
    }

    @Test
    fun `all seven filter groups have consistent order spacing and labels`() {
        val layout = layout(Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedDifficulties = setOf("basic"),
            selectedCategories = setOf("GENRE"),
            selectedTypes = setOf("dx"),
            selectedRanks = setOf("SSS+"),
            selectedDxStars = setOf(5),
            selectedFc = setOf("AP+"),
            selectedFs = setOf("FDX+"),
        )))
        val groupTexts = layout.texts.filter { it.size == 9.5f }

        assertEquals(groupKeys.map { labels.groupLabels.getValue(it) }, groupTexts.map { it.text })
        assertTrue(groupTexts.all { it.baseline == 276f && it.tone == Best50ExportFilterTone.Secondary })
        assertEquals(292f, layout.backgroundBottom, 0f)
        val firstValue = layout.texts[layout.texts.indexOf(groupTexts.first()) + 1]
        assertEquals(groupTexts.first().x + measure(groupTexts.first().text, 9.5f, 500) + 8f, firstValue.x, 0.001f)
        val nextLabel = groupTexts[1]
        assertEquals(firstValue.x + measure(firstValue.text, 11f, 500) + 25f, nextLabel.x, 0.001f)
        assertInsideContent(layout)
    }

    @Test
    fun `aliases case and selection order normalize to canonical client ordering and tones`() {
        val layout = layout(Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedDifficulties = setOf("re:MASTER", " BASIC ", "advanced", "EXPERT", "MASTER", "remaster"),
            selectedCategories = setOf(" 乙 ", "甲", "乙", "", " "),
            selectedTypes = setOf("standard", "STD", " DX "),
            selectedRanks = setOf(" ss+ ", "SSS+", "sss", "S"),
            selectedDxStars = setOf(5, 0, 3),
            selectedFc = setOf("AP+", "app", "ap", "fc+", "FCP", "FC"),
            selectedFs = setOf("fsdp", "fdx+", "fsd", "fsp", "fs", "s", "sync"),
        )))

        assertEquals("Basic / Advanced / Expert / Master / Re:Master", valueText(layout, "difficulty"))
        assertEquals("乙 / 甲", valueText(layout, "genre"))
        assertEquals("DX / STD", valueText(layout, "type"))
        assertEquals("SSS+ / SSS / SS+ / S", valueText(layout, "rank"))
        assertEquals("0 ★ / 3 ★ / 5 ★", valueText(layout, "stars"))
        assertEquals("AP+ / AP / FC+ / FC", valueText(layout, "fc"))
        assertEquals("FDX+ / FDX / FS+ / FS / SYNC", valueText(layout, "fs"))
        assertEquals(
            listOf(
                Best50ExportFilterTone.Basic,
                Best50ExportFilterTone.Advanced,
                Best50ExportFilterTone.Expert,
                Best50ExportFilterTone.Master,
                Best50ExportFilterTone.Remaster,
            ),
            values(layout, "difficulty").map { it.tone },
        )
        assertEquals(
            listOf(Best50ExportFilterTone.Ap, Best50ExportFilterTone.Ap, Best50ExportFilterTone.Fc, Best50ExportFilterTone.Fc),
            values(layout, "fc").map { it.tone },
        )
        assertEquals(
            listOf(Best50ExportFilterTone.Fdx, Best50ExportFilterTone.Fdx, Best50ExportFilterTone.Fs, Best50ExportFilterTone.Fs, Best50ExportFilterTone.Fs),
            values(layout, "fs").map { it.tone },
        )
        assertInsideContent(layout)
    }

    @Test
    fun `overflow separates chart criteria from result criteria before either group is squeezed`() {
        val configuration = Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedDifficulties = setOf("basic"),
            selectedCategories = setOf("GENRE"),
            selectedTypes = setOf("dx"),
            selectedRanks = setOf("SSS+"),
            selectedDxStars = setOf(5),
            selectedFc = setOf("AP+"),
            selectedFs = setOf("FDX+"),
        ))
        val wideMeasure: (String, Float, Int) -> Float = { text, size, weight ->
            when {
                size == 9.5f -> 50f
                size == 11f && text in setOf("Basic", "GENRE", "DX") -> 200f
                size == 11f && text in setOf("SSS+", "5 ★", "AP+", "FDX+") -> 150f
                else -> measure(text, size, weight)
            }
        }
        val layout = requireNotNull(Best50ExportFilterSummary.layout(configuration, labels, wideMeasure))
        val groupTexts = layout.texts.filter { it.size == 9.5f }

        assertEquals(listOf(276f, 276f, 276f, 298f, 298f, 298f, 298f), groupTexts.map { it.baseline })
        assertEquals(58f, groupTexts[3].x, 0f)
        assertEquals(314f, layout.backgroundBottom, 0f)
        assertInsideContent(layout, wideMeasure)
    }

    @Test
    fun `long Chinese and Japanese category values wrap without dropping or ellipsizing characters`() {
        val categories = listOf("中文分类与动画音乐".repeat(35), "日本語のゲーム音楽カテゴリ".repeat(35)).sorted()
        val layout = layout(Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedCategories = categories.toSet(),
        )))
        val fragments = values(layout, "genre")

        assertEquals(categories.joinToString(" / "), fragments.joinToString("") { it.text })
        assertTrue(fragments.map { it.baseline }.distinct().size > 2)
        assertTrue(fragments.all { '…' !in it.text })
        assertEquals(layout.texts.maxOf { it.baseline } + 16f, layout.backgroundBottom, 0f)
        assertTrue(fragments.map { it.baseline }.distinct().zipWithNext().all { (first, next) -> next - first == 22f })
        assertInsideContent(layout)
    }

    @Test
    fun `grapheme wrapping preserves combining marks emoji joins and surrogate pairs`() {
        val category = "e\u0301👩‍💻".repeat(240)
        val layout = layout(Best50ExportConfiguration(filters = Best50FilterSettings(
            selectedCategories = setOf(category),
        )))
        val fragments = values(layout, "genre")

        assertEquals(category, fragments.joinToString("") { it.text })
        assertTrue(fragments.size > 1)
        for (fragment in fragments) {
            assertFalse(Character.isLowSurrogate(fragment.text.first()))
            assertFalse(Character.isHighSurrogate(fragment.text.last()))
            assertFalse(fragment.text.startsWith("\u0301") || fragment.text.startsWith("\u200d"))
            assertFalse(fragment.text.endsWith("\u200d"))
            assertTrue("an emoji join stays in one fragment", !fragment.text.contains("👩") || fragment.text.contains("👩‍💻"))
        }
        assertInsideContent(layout)
    }

    @Test
    fun `one unusually wide grapheme scales as a unit instead of crossing the content boundary`() {
        val category = "e\u0301"
        val wideMeasure: (String, Float, Int) -> Float = { text, size, weight ->
            if (text == category) size * 200f else measure(text, size, weight)
        }
        val layout = requireNotNull(Best50ExportFilterSummary.layout(
            Best50ExportConfiguration(filters = Best50FilterSettings(selectedCategories = setOf(category))),
            labels,
            wideMeasure,
        ))
        val fragments = values(layout, "genre")

        assertEquals(category, fragments.single().text)
        assertTrue(fragments.single().size < 11f)
        assertInsideContent(layout, wideMeasure)
    }

    private fun layout(configuration: Best50ExportConfiguration): Best50ExportFilterLayout =
        requireNotNull(Best50ExportFilterSummary.layout(configuration, labels, ::measure))

    private fun valueText(layout: Best50ExportFilterLayout, key: String): String =
        values(layout, key).joinToString("") { it.text }

    private fun values(layout: Best50ExportFilterLayout, key: String): List<Best50ExportFilterText> {
        val start = layout.texts.indexOfFirst { it.size == 9.5f && it.text == labels.groupLabels.getValue(key) }
        check(start >= 0) { "Missing filter group $key" }
        return layout.texts.drop(start + 1).takeWhile { it.size != 9.5f }
    }

    private fun assertInsideContent(
        layout: Best50ExportFilterLayout,
        width: (String, Float, Int) -> Float = ::measure,
    ) {
        layout.texts.forEach { text ->
            assertTrue("fragment starts within the content: $text", text.x >= 58f)
            assertTrue("fragment ends within the content: $text", text.x + width(text.text, text.size, text.weight) <= 1402.01f)
            assertTrue(text.size.isFinite() && text.size > 0f)
            assertTrue(text.baseline + 16f <= layout.backgroundBottom)
        }
    }

    private fun measure(text: String, size: Float, weight: Int): Float {
        var width = 0f
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            width += when {
                Character.getType(codePoint) == Character.NON_SPACING_MARK.toInt() || codePoint == 0x200d -> 0f
                codePoint > 0xff -> size
                else -> size * .6f
            }
            index += Character.charCount(codePoint)
        }
        return width
    }

    private val groupKeys = listOf("difficulty", "genre", "type", "rank", "stars", "fc", "fs")
    private val labels = Best50ExportFilterSummaryLabels(
        filterTitle = "Filtered scores",
        configurationTitle = "Calculation settings",
        theoreticalTitle = "Theoretical B50",
        defaultConstant = "Default constants",
        fittedConstant = "Fitted constants",
        versionConstant = "Version constants",
        groupLabels = (groupKeys + "level").associateWith { "group:$it" },
    )
}
