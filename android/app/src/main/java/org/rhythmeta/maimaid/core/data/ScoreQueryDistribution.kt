package org.rhythmeta.maimaid.core.data

/**
 * 成绩查询顶部汇总卡的分布维度。各维度的分档数与游戏内的档位一致：
 * 评级 5 档、星数 7 档、连击 5 档、同步 6 档。
 */
enum class ScoreQueryDistributionDimension(val bucketCount: Int) {
    Rank(5),
    DxStar(ScoreRules.dxStarLevels.count()),
    Combo(5),
    Sync(6),
}

/**
 * 一次成绩查询结果的分档分布，供汇总卡的色块条和统计项使用。
 * 每个维度按 [ScoreQueryDistributionDimension.bucketCount] 给出计数，顺序见
 * [ScoreQueryDistributionCalculator] 的分档规则。
 */
data class ScoreQueryDistribution(
    val total: Int = 0,
    val buckets: Map<ScoreQueryDistributionDimension, List<Int>> = emptyMap(),
) {
    fun counts(dimension: ScoreQueryDistributionDimension): List<Int> =
        buckets[dimension] ?: List(dimension.bucketCount) { 0 }
}

object ScoreQueryDistributionCalculator {
    /**
     * 分档规则：
     * - 评级：SSS+ / SSS / SS+ / SS / S+ 及以下
     * - 星数：6★ / 5★ / 4★ / 3★ / 2★ / 1★ / 0★
     * - 连击：AP+ / AP / FC+ / FC / 无
     * - 同步：FDX+ / FDX / FS+ / FS / SYNC / 无
     */
    fun build(entries: List<ScoreQueryEntry>): ScoreQueryDistribution {
        if (entries.isEmpty()) return ScoreQueryDistribution()
        val rank = IntArray(ScoreQueryDistributionDimension.Rank.bucketCount)
        val dxStar = IntArray(ScoreQueryDistributionDimension.DxStar.bucketCount)
        val combo = IntArray(ScoreQueryDistributionDimension.Combo.bucketCount)
        val sync = IntArray(ScoreQueryDistributionDimension.Sync.bucketCount)
        entries.forEach { entry ->
            rank[rankBucket(entry.rank)]++
            dxStar[dxStarBucket(ScoreRules.dxStars(entry.dxScore, entry.maxDxScore))]++
            combo[comboBucket(ScoreRules.canonicalFc(entry.fc))]++
            sync[syncBucket(ScoreRules.canonicalFs(entry.fs))]++
        }
        return ScoreQueryDistribution(
            total = entries.size,
            buckets = mapOf(
                ScoreQueryDistributionDimension.Rank to rank.toList(),
                ScoreQueryDistributionDimension.DxStar to dxStar.toList(),
                ScoreQueryDistributionDimension.Combo to combo.toList(),
                ScoreQueryDistributionDimension.Sync to sync.toList(),
            ),
        )
    }

    private fun rankBucket(rank: String): Int = when (rank.trim().uppercase()) {
        "SSS+" -> 0
        "SSS" -> 1
        "SS+" -> 2
        "SS" -> 3
        else -> 4
    }

    /** 6★ 排在最前，0★ 落到最后一档。 */
    private fun dxStarBucket(stars: Int): Int = ScoreRules.dxStarLevels.last - stars

    private fun comboBucket(canonicalFc: String?): Int = when (canonicalFc) {
        "app" -> 0
        "ap" -> 1
        "fcp" -> 2
        "fc" -> 3
        else -> 4
    }

    private fun syncBucket(canonicalFs: String?): Int = when (canonicalFs) {
        "fsdp" -> 0
        "fsd" -> 1
        "fsp" -> 2
        "fs" -> 3
        "sync" -> 4
        else -> 5
    }
}
