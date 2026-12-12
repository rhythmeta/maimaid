package org.rhythmeta.maimaid.core.chart

import kotlinx.serialization.json.Json

/** Unit-circle arrows from the reference slideBars.ts. r is the tangent angle in radians. */
object SlideBars {
    val shapes: Map<String, List<SlideBar>> = requireNotNull(
        SlideBars::class.java.getResourceAsStream("/slide-bars.json"),
    ).bufferedReader().use { Json.decodeFromString(it.readText()) }

    operator fun get(shape: String): List<SlideBar>? = shapes[shape]
}
