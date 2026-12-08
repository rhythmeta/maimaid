package org.rhythmeta.maimaid.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.util.Locale
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.RatingUtils
import org.rhythmeta.maimaid.core.data.ScoreRules
import org.rhythmeta.maimaid.core.data.StaticAssetUrls
import org.rhythmeta.maimaid.ui.catalog.SongCardTransitionContent
import org.rhythmeta.maimaid.ui.catalog.SongCoverNavigation
import org.rhythmeta.maimaid.ui.catalog.rememberSongCoverNavigation
import org.rhythmeta.maimaid.ui.util.ScoreStatusColors
import org.rhythmeta.maimaid.ui.util.SongVisualUtils
import org.rhythmeta.maimaid.ui.util.ratingBrush
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class ScoreEntryCardData(
    val sheetKey: String,
    val songIdentifier: String,
    val title: String,
    val imageName: String,
    val achievement: Double?,
    val rating: Int,
    val level: Double,
    val difficulty: String,
    val type: String,
    val dxScore: Int,
    val maxDxScore: Int,
    val fc: String?,
    val fs: String?,
    /** Cabinet-reported chart play count; null hides the badge instead of showing "PC: 0". */
    val playCount: Int? = null,
)

internal data class ScoreEntryCardTarget(val rank: String, val ratingGain: Int)

@Composable
internal fun ScoreEntryCard(
    entry: ScoreEntryCardData,
    coverImageStore: CoverImageStore,
    modifier: Modifier = Modifier,
    target: ScoreEntryCardTarget? = null,
    preferredChartType: String? = null,
    onClick: () -> Unit,
) {
    val coverNavigation = rememberSongCoverNavigation(
        songId = entry.songIdentifier,
        onClick = onClick,
        cornerRadius = 10.dp,
        key = entry.sheetKey,
        cardColor = MiuixTheme.colorScheme.surfaceContainer,
        cardCornerRadius = 16.dp,
        preferredChartType = preferredChartType,
    )
    SongCardTransitionContent(coverNavigation) { showCover ->
        Card(
            modifier = modifier
                .fillMaxWidth()
                .then(if (showCover) coverNavigation.cardModifier else Modifier)
                .clip(squircleShape(16.dp))
                .then(
                    if (showCover) {
                        Modifier.clickable(role = Role.Button, onClick = coverNavigation::open)
                    } else {
                        Modifier
                    },
                ),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(start = 8.dp),
            colors = CardDefaults.defaultColors(
                color = if (showCover) MiuixTheme.colorScheme.surfaceContainer else Color.Transparent,
            ),
        ) {
            ScoreEntryRow(
                entry = entry,
                target = target,
                coverImageStore = coverImageStore,
                coverNavigation = coverNavigation,
                showCover = showCover,
            )
        }
    }
}

@Composable
private fun ScoreEntryRow(
    entry: ScoreEntryCardData,
    target: ScoreEntryCardTarget?,
    coverImageStore: CoverImageStore,
    coverNavigation: SongCoverNavigation,
    showCover: Boolean,
) {
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    val difficultyColor = SongVisualUtils.difficultyColor(
        difficulty = entry.difficulty,
        type = entry.type,
        darkTheme = darkTheme,
        brightenDark = true,
    )
    val typeColor = SongVisualUtils.chartTypeColor(entry.type, darkTheme, difficultyColor)
    val achievement = entry.achievement
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .height(52.dp)
                .width(4.dp)
                .squircleSurface(
                    color = difficultyColor,
                    cornerRadius = 2.dp,
                    extension = SquircleExtension,
                ),
        )
        Spacer(Modifier.width(10.dp))
        if (showCover) {
            ScoreEntryJacket(entry.imageName, coverImageStore, coverNavigation)
        } else {
            Spacer(Modifier.size(56.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .fadingMarquee(),
            )
            Row(
                modifier = Modifier.padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = achievement?.let { String.format(Locale.ROOT, "%.4f%%", it) }
                        ?: stringResource(R.string.recommendation_not_played),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (achievement != null) {
                    ScoreRankBadge(RatingUtils.rank(achievement))
                }
            }
            FlowRow(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ScoreEntryBadge(entry.type.uppercase(), typeColor)
                val dxStars = ScoreRules.dxStars(entry.dxScore, entry.maxDxScore)
                if (dxStars > 0) {
                    ScoreEntryBadge("$dxStars ★", ScoreStatusColors.dxStar(dxStars, highContrastOnLight = !darkTheme))
                }
                entry.fc?.takeIf(String::isNotBlank)?.let {
                    ScoreEntryBadge(ScoreRules.displayFc(it) ?: it.uppercase(), ScoreStatusColors.combo(it))
                }
                entry.fs?.takeIf(String::isNotBlank)?.let {
                    val sync = ScoreRules.displayFs(it)?.let { display ->
                        if (display == "S") "SYNC" else display
                    } ?: it.uppercase()
                    ScoreEntryBadge(sync, ScoreStatusColors.sync(it))
                }
                entry.playCount?.let {
                    ScoreEntryBadge("PC: $it", ScoreStatusColors.PlayCount)
                }
                if (target != null) {
                    ScoreRankBadge(target.rank, label = stringResource(R.string.recommendation_target, target.rank))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(
            modifier = Modifier.padding(end = 14.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = target?.let { "+${it.ratingGain}" } ?: entry.rating.toString(),
                style = MiuixTheme.textStyles.title3.copy(
                    fontWeight = FontWeight.Black,
                    brush = ratingBrush(entry.rating * 50, dimOnLightSurface = !darkTheme),
                ),
                color = Color.Unspecified,
            )
            Text(
                text = stringResource(R.string.best50_base, entry.level),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ScoreEntryJacket(
    imageName: String,
    coverImageStore: CoverImageStore,
    coverNavigation: SongCoverNavigation,
) {
    val model = remember(imageName) {
        coverImageStore.fileFor(imageName)
            ?: StaticAssetUrls.coverUrl(imageName)
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .then(coverNavigation.modifier)
            .squircleSurface(
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                cornerRadius = 10.dp,
                extension = SquircleExtension,
            ),
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { result -> coverNavigation.onPainter(result.painter) },
        )
    }
}

@Composable
internal fun ScoreRankBadge(rank: String, label: String = rank) {
    val darkTheme = SongVisualUtils.isDarkTheme(MiuixTheme.colorScheme.background)
    ScoreEntryBadge(
        text = label,
        color = ScoreStatusColors.rank(rank) ?: MiuixTheme.colorScheme.onSurfaceVariantSummary,
        textColor = ScoreStatusColors.rank(rank, highContrastOnLight = !darkTheme),
    )
}

@Composable
private fun ScoreEntryBadge(text: String, color: Color?, textColor: Color? = null) {
    val resolved = color ?: MiuixTheme.colorScheme.onSurfaceVariantActions
    Box(
        modifier = Modifier
            .height(with(LocalDensity.current) { 16.sp.toDp() })
            .squircleSurface(
                color = resolved.copy(alpha = 0.13f),
                cornerRadius = 4.dp,
                extension = SquircleExtension,
            )
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        ScoreBadgeLabel(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontSize = 9.sp),
            color = textColor ?: resolved,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
