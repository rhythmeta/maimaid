package org.rhythmeta.maimaid.core.data

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.json.*
import org.rhythmeta.maimaid.core.database.ScoreEntity

enum class ScoreImportProvider { DivingFish, Lxns, Sgwcmaid }

data class ImportedScore(
    val songId: Int,
    val title: String,
    val type: String,
    val levelIndex: Int,
    val input: ScoreInput,
    val playedAt: Long?,
    /**
     * Cabinet-only chart play count. Only the SGWCMAID `GetUserMusicApi` path reports it;
     * the rival quick import and the prober APIs leave it null.
     */
    val playCount: Int? = null,
) {
    fun recordId(profileId: String): String? {
        val time = playedAt ?: return null
        val key = listOf("lxns", profileId.lowercase(), songId, type, levelIndex, time,
            kotlin.math.round(input.achievement * 10000).toLong(), input.dxScore,
            input.fc.orEmpty(), input.fs.orEmpty()).joinToString("|")
        val bytes = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        bytes[6] = ((bytes[6].toInt() and 15) or 80).toByte()
        bytes[8] = ((bytes[8].toInt() and 63) or 128).toByte()
        val buffer = ByteBuffer.wrap(bytes)
        return UUID(buffer.long, buffer.long).toString()
    }
}

data class ScoreImportPayload(
    val scores: List<ImportedScore>, val fetchedCount: Int,
    val name: String? = null, val rating: Int? = null, val plate: String? = null,
    /**
     * True when the provider could not see the combo/sync badges (the userId-only quick
     * import). Existing badges are then kept instead of being cleared with a null.
     */
    val keepUnknownJudgements: Boolean = false,
)

object ThirdPartyImportPolicy {
    fun decode(root: JsonElement, provider: ScoreImportProvider): ScoreImportPayload {
        if (provider == ScoreImportProvider.Sgwcmaid) return decodeSgwcmaid(root)
        val root = root.jsonObject
        val lxns = provider == ScoreImportProvider.Lxns
        check(!lxns || root["success"]?.jsonPrimitive?.booleanOrNull == true) { "Invalid score response" }
        val rows = root[if (lxns) "data" else "records"] as? JsonArray ?: error("Invalid score response")
        val scores = rows.mapNotNull { element ->
            val row = element as? JsonObject ?: return@mapNotNull null
            val achievement = row["achievements"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val type = chartType(row.text("type").orEmpty())
            val level = row["level_index"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            if (type !in listOf("standard", "dx", "utage") || (type != "utage" && level !in 0..4)) return@mapNotNull null
            val rawId = row[if (lxns) "id" else "song_id"]?.jsonPrimitive?.intOrNull ?: 0
            val id = if (lxns && type == "dx" && rawId in 1..9999) rawId + 10000 else rawId
            val input = ScoreInput(achievement,
                row["dx_score"]?.jsonPrimitive?.intOrNull ?: row["dxScore"]?.jsonPrimitive?.intOrNull ?: 0,
                ScoreRules.canonicalFc(row.text("fc")), ScoreRules.canonicalFs(row.text("fs")))
            if (ScoreRules.validate(input, 0) != null) return@mapNotNull null
            val date = if (lxns) row.text("play_time")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
                ?.takeIf { it > 0 } else null
            ImportedScore(id, row.text(if (lxns) "song_name" else "title").orEmpty(), type, level, input, date)
        }
        return ScoreImportPayload(scores, rows.size, root.text("nickname"),
            root["rating"]?.jsonPrimitive?.intOrNull, root.text("plate"))
    }

    fun decodeSgwcmaid(root: JsonElement, keepUnknownJudgements: Boolean = false): ScoreImportPayload {
        val rows = root as? JsonArray ?: error("Invalid music.json response")
        val scores = rows.flatMap { element ->
            val details = (element as? JsonObject)?.get("userMusicDetailList") as? JsonArray ?: return@flatMap emptyList()
            details.mapNotNull { detailElement ->
                val detail = detailElement as? JsonObject ?: return@mapNotNull null
                val songId = detail["musicId"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val level = detail["level"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                if (level !in 0..4) return@mapNotNull null
                val achievement = detail["achievement"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                if (!achievement.isFinite() || achievement !in 0.0..1010000.0) return@mapNotNull null
                val dxScore = detail["deluxscoreMax"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                if (dxScore < 0) return@mapNotNull null
                val type = if (songId < 10_000) "standard" else "dx"
                // The rival quick import omits the play count, so it decodes to null and the
                // stored value is kept instead of being cleared.
                ImportedScore(songId, "", type, level,
                    ScoreInput(achievement / 10000.0, dxScore,
                        sgwcmaidFc(detail["comboStatus"]?.jsonPrimitive?.intOrNull),
                        sgwcmaidFs(detail["syncStatus"]?.jsonPrimitive?.intOrNull)), null,
                    playCount(detail))
            }
        }
        return ScoreImportPayload(scores, rows.sumOf {
            ((it as? JsonObject)?.get("userMusicDetailList") as? JsonArray)?.size ?: 0
        }, keepUnknownJudgements = keepUnknownJudgements)
    }

    /** The cabinet's per-chart play count. Zero and negative values mean "not reported". */
    private fun playCount(detail: JsonObject): Int? =
        detail["playCount"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }

    private fun sgwcmaidFc(value: Int?): String? = when (value) {
        1 -> "fc"
        2 -> "fcp"
        3 -> "ap"
        4 -> "app"
        else -> null
    }

    private fun sgwcmaidFs(value: Int?): String? = when (value) {
        1 -> "sync"
        2 -> "fsp"
        3 -> "fsd"
        4 -> "fsdp"
        5 -> "sync"
        else -> null
    }

    fun chartType(value: String): String = when (val type = value.lowercase()) {
        "sd", "std" -> "standard"
        else -> type
    }

	private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}

/**
 * The play count an import may write for the active profile.
 *
 * Only the China cabinet reports a per-chart play count, so only a China profile imported
 * through SGWCMAID writes it. Diving Fish, LXNS, and other servers leave it unknown.
 */
internal fun importPlayCount(
    provider: ScoreImportProvider,
    profileServer: String?,
    item: ImportedScore,
): Int? = item.playCount.takeIf {
    provider == ScoreImportProvider.Sgwcmaid && profileServer.equals("cn", ignoreCase = true)
}

/**
 * The stored score for one imported row.
 *
 * SGWCMAID overwrites the local sheet with whatever the game reports, while Diving Fish and
 * LXNS keep the best of the two values. A null [playCount] means the source did not report
 * the count, so an existing value is kept instead of being cleared by the rival quick import.
 */
internal fun storedImportedScore(
    profileId: String,
    sheetKey: String,
    previous: ScoreEntity?,
    input: ScoreInput,
    now: Long,
    provider: ScoreImportProvider,
    playCount: Int?,
): ScoreEntity = if (provider == ScoreImportProvider.Sgwcmaid) {
    ScoreRules.replaceScore(profileId, sheetKey, previous, input, now, playCount)
} else {
    ScoreRules.mergeScore(profileId, sheetKey, previous, input, now)
}
