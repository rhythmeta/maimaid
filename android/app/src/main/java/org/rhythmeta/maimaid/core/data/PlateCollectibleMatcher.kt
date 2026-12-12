package org.rhythmeta.maimaid.core.data

import org.rhythmeta.maimaid.core.database.Collectible

/**
 * Resolves the name-plate collectible shown by the plate progress page.
 *
 * Plate names follow the arcade convention of the version's plate prefix followed by the plate
 * type, for example "熊" + "極". Versions without a published plate simply resolve to null.
 */
object PlateCollectibleMatcher {
    private val PrefixPattern = Regex("\\(([^)]+)\\)")

    fun platePrefix(group: VersionPlateGroup): String = PrefixPattern
        .find(group.platePrefix)
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: group.platePrefix.trim()

    fun match(group: VersionPlateGroup, plateType: PlateType, items: List<Collectible>): Collectible? {
        val name = platePrefix(group) + plateType.suffix
        return items.firstOrNull { it.kind == "plate" && it.name == name }
    }

    private val PlateType.suffix: String
        get() = when (this) {
            PlateType.Kiwami -> "極"
            PlateType.Sho -> "将"
            PlateType.Shin -> "神"
            PlateType.Maimai -> "舞舞"
        }
}
