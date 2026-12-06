package org.rhythmeta.maimaid.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import org.rhythmeta.maimaid.core.font.AppFontRepository
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.appwidget.cornerRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import org.rhythmeta.maimaid.MainActivity
import org.rhythmeta.maimaid.MaimaidApplication
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.Best50ConstantMode
import org.rhythmeta.maimaid.core.network.ImageRequestHeaders
import org.rhythmeta.maimaid.ui.util.ratingGradientColors
import java.util.Locale
import kotlin.math.ceil
import androidx.core.graphics.scale

class MaimaidWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 110.dp),
            DpSize(250.dp, 110.dp),
            DpSize(250.dp, 180.dp),
        ),
    )

    @RequiresApi(Build.VERSION_CODES.S)
		override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.d(TAG, "provideGlance start id=$id")
        try {
            val container = (context.applicationContext as MaimaidApplication).container
            val profile = container.profileRepository.activeProfile.first()
            Log.d(TAG, "provideGlance profile=${profile?.id}")
            val best50 = container.best50Repository.observeBest50(
                b35CountOverride = 35,
                b15CountOverride = 15,
                constantMode = Best50ConstantMode.Server,
            ).first()
            Log.d(TAG, "provideGlance best50=${best50.b35.size + best50.b15.size}")
            val snapshot = WidgetSnapshotBuilder.build(profile, best50, System.currentTimeMillis())
            val accentArgb = widgetAccentArgb(context, container)
            val themedSnapshot = snapshot.copy(accentArgb = accentArgb)
            val images = loadWidgetImages(container, themedSnapshot)
            Log.d(TAG, "provideGlance images avatar=${images.avatar != null} covers=${images.covers.size}")
            val themeSettings = container.appPreferencesRepository.themeSettings.first()
            val fontRepository = AppFontRepository(context)
            val widgetTypefaces = WidgetTypefaces(
                regular = runCatching {
                    fontRepository.resolveTypeface(
                        themeSettings.westernFont, themeSettings.cjkFont, weight = 400,
                    )
                }.getOrNull(),
                bold = runCatching {
                    fontRepository.resolveTypeface(
                        themeSettings.westernFont, themeSettings.cjkFont, weight = 700,
                    )
                }.getOrNull(),
            )
            provideContent {
                CompositionLocalProvider(LocalWidgetTypefaces provides widgetTypefaces) {
                    MaimaidWidgetContent(themedSnapshot, images)
                }
            }
				} catch (throwable: Throwable) {
            Log.e(TAG, "provideGlance failed id=$id", throwable)
            throw throwable
        }
    }

    private companion object {
        const val TAG = "MaimaidWidget"
    }
}

class MaimaidWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MaimaidWidget()
}

/**
 * 小组件（RemoteViews）只能使用系统字体族，App 内选的自定义字体只能画成位图再用。
 * 这里把常规/粗体两种字面传下去，文字渲染走 [WidgetText]。
 */
private data class WidgetTypefaces(
    val regular: android.graphics.Typeface?,
    val bold: android.graphics.Typeface?,
) {
    val available: Boolean get() = regular != null || bold != null
}

private val LocalWidgetTypefaces = compositionLocalOf { WidgetTypefaces(null, null) }

private object WidgetColors {
    @SuppressLint("RestrictedApi")
    val primary = ColorProvider(R.color.widget_primary)
	  @SuppressLint("RestrictedApi")
    val secondary = ColorProvider(R.color.widget_secondary)
    @SuppressLint("RestrictedApi")
    val surface = ColorProvider(R.color.widget_surface)
}

const val WidgetDestinationExtra = "maimaid_widget_destination"
private val widgetDestinationKey = ActionParameters.Key<String>(WidgetDestinationExtra)

private data class WidgetImages(
    val avatar: Bitmap? = null,
    val covers: Map<String, Bitmap> = emptyMap(),
)

@RequiresApi(Build.VERSION_CODES.S)
private suspend fun widgetAccentArgb(
    context: Context,
    container: org.rhythmeta.maimaid.core.AppContainer,
): Int {
    val settings = container.appPreferencesRepository.themeSettings.first()
    if (settings.keyColor != 0) return settings.keyColor
    val dark = settings.colorMode.isDark || (settings.colorMode.isSystem &&
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES)
    // The generated light/dark Monet primary uses the 600/200 tonal pair.
    val resource = if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600
    return runCatching { context.getColor(resource) }.getOrDefault(context.getColor(R.color.widget_accent))
}

private suspend fun loadWidgetImages(
    container: org.rhythmeta.maimaid.core.AppContainer,
    snapshot: WidgetSnapshot,
): WidgetImages = withContext(Dispatchers.IO) {
    val avatarFile = snapshot.avatarPath
        ?.takeIf(String::isNotBlank)
        ?.let(::File)
        ?.takeIf(File::isFile)
        ?: container.presetAvatarRepository.imageFileFor(snapshot.avatarUrl)
    val avatar = avatarFile?.let(::decodeWidgetBitmap)
        ?: snapshot.avatarUrl
            ?.takeUnless(org.rhythmeta.maimaid.core.data.PresetAvatarUrl::isPreset)
            ?.let(::fetchRemoteWidgetBitmap)
            ?.also { bitmap -> cacheRemoteAvatar(container, snapshot, bitmap) }
    val covers = snapshot.topScores
        .take(16)
        .mapNotNull { score ->
            container.coverImageStore.fileFor(score.imageName)
                ?.let(::decodeWidgetBitmap)
                ?.let { score.imageName to it }
        }
        .toMap()
    WidgetImages(avatar = avatar, covers = covers)
}

private suspend fun cacheRemoteAvatar(
    container: org.rhythmeta.maimaid.core.AppContainer,
    snapshot: WidgetSnapshot,
    bitmap: Bitmap,
) {
    val profileId = snapshot.profileId ?: return
    val current = container.database.profileDao().activeProfile() ?: return
    val currentAvatarPath = current.avatarPath?.let(::File)
    if (
        current.id != profileId ||
        current.avatarUrl != snapshot.avatarUrl ||
        currentAvatarPath?.isFile == true
    ) return
    val bytes = ByteArrayOutputStream().use { output ->
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) return
        output.toByteArray()
    }
    val path = container.profileAvatarStore.saveRemote(bytes, profileId) ?: return
    container.profileRepository.save(current.copy(avatarPath = path))
}

private fun fetchRemoteWidgetBitmap(urlString: String): Bitmap? {
    val url = runCatching { URL(urlString) }.getOrNull() ?: return null
    if (url.protocol != "https" && url.protocol != "http") return null
    val connection = (url.openConnection() as? HttpURLConnection) ?: return null
    return runCatching {
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", ImageRequestHeaders.ACCEPT)
        connection.connect()
        if (connection.responseCode !in 200..299) return@runCatching null
        connection.inputStream.use { stream ->
            decodeWidgetBitmap(stream)
        }
    }.getOrNull().also {
        connection.disconnect()
    }
}

private fun decodeWidgetBitmap(stream: java.io.InputStream): Bitmap? {
    val bitmap = BitmapFactory.decodeStream(
        stream,
        null,
        BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        },
    ) ?: return null
    return normalizeWidgetBitmap(bitmap)
}

private fun decodeWidgetBitmap(file: File): Bitmap? {
    val bitmap = BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        },
    ) ?: return null
    return normalizeWidgetBitmap(bitmap)
}

private fun normalizeWidgetBitmap(bitmap: Bitmap): Bitmap? {
    val normalized = if (bitmap.config == Bitmap.Config.ARGB_8888) {
        bitmap
    } else {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)?.also { bitmap.recycle() } ?: return null
    }
    val maxDimension = maxOf(normalized.width, normalized.height)
    if (maxDimension <= 256) return normalized
    val scale = 256f / maxDimension
    return normalized.scale(
	    (normalized.width * scale).toInt().coerceAtLeast(1),
	    (normalized.height * scale).toInt().coerceAtLeast(1),
    ).also { normalized.recycle() }
}

@Composable
private fun MaimaidWidgetContent(snapshot: WidgetSnapshot, images: WidgetImages) {
    val size = LocalSize.current
    val isLarge = size.height >= 160.dp
    val isMedium = size.width >= 180.dp
    val contentPadding = if (isLarge) 16.dp else 12.dp
    val modifier = GlanceModifier
        .fillMaxSize()
        .background(WidgetColors.surface)
        .cornerRadius(20.dp)
        .padding(contentPadding)

    when {
        snapshot.status == WidgetSnapshot.Status.NoProfile -> EmptyWidget(
            modifier.clickable(actionFor(WidgetDestination.Home)),
            R.string.widget_no_profile,
        )
        snapshot.status == WidgetSnapshot.Status.NoScores -> EmptyWidget(
            modifier.clickable(actionFor(WidgetDestination.Home)),
            R.string.widget_no_scores,
					images,
        )
        isLarge -> LargeWidget(
            modifier.clickable(actionFor(WidgetDestination.Best50)),
            snapshot,
            images,
        )
        isMedium -> MediumWidget(
            modifier.clickable(actionFor(WidgetDestination.Home)),
            snapshot,
            images,
            pinStatsToBottom = true,
        )
        else -> SmallWidget(
            modifier.clickable(actionFor(WidgetDestination.Home)),
            snapshot,
            images,
        )
    }
}

private enum class WidgetDestination { Home, Best50 }

private fun actionFor(destination: WidgetDestination): Action {
    return actionStartActivity<MainActivity>(
        actionParametersOf(widgetDestinationKey to destination.name.lowercase()),
    )
}

@Composable
private fun EmptyWidget(
    modifier: GlanceModifier,
    message: Int,
    images: WidgetImages = WidgetImages(),
) {
    val context = LocalContext.current
    Column(modifier, verticalAlignment = Alignment.CenterVertically) {
        WidgetAvatar(images.avatar, 42.dp)
        WidgetText(text = "maimaid", style = titleStyle())
        Spacer(GlanceModifier.height(8.dp))
        WidgetText(text = context.getString(message), style = secondaryStyle())
    }
}

@Composable
private fun SmallWidget(modifier: GlanceModifier, snapshot: WidgetSnapshot, images: WidgetImages) {
    val context = LocalContext.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WidgetAvatar(images.avatar, 38.dp)
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(text = snapshot.profileName.orEmpty(), style = titleStyle())
                WidgetText(text = serverLabel(context, snapshot.server), style = secondaryStyle())
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        RatingText(snapshot.displayRating)
        WidgetText(text = context.getString(R.string.widget_dx_rating), style = secondaryStyle())
    }
}

@Composable
private fun MediumWidget(
    modifier: GlanceModifier,
    snapshot: WidgetSnapshot,
    images: WidgetImages,
    pinStatsToBottom: Boolean = false,
) {
    val context = LocalContext.current
    Column(modifier) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WidgetAvatar(images.avatar, 42.dp)
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(text = snapshot.profileName.orEmpty(), style = titleStyle())
                WidgetText(text = serverLabel(context, snapshot.server), style = secondaryStyle())
            }
            Column(horizontalAlignment = Alignment.End) {
                RatingText(snapshot.displayRating)
                WidgetText(text = context.getString(R.string.widget_dx_rating), style = secondaryStyle())
            }
        }
        if (pinStatsToBottom) {
            Spacer(GlanceModifier.defaultWeight())
        } else {
            Spacer(GlanceModifier.height(8.dp))
        }
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Stat(context.getString(R.string.widget_b35), snapshot.b35Rating)
            Spacer(GlanceModifier.width(12.dp))
            Stat(context.getString(R.string.widget_b15), snapshot.b15Rating)
        }
    }
}

@Composable
private fun LargeWidget(modifier: GlanceModifier, snapshot: WidgetSnapshot, images: WidgetImages) {
    val context = LocalContext.current
    Column(modifier) {
        MediumWidget(
            GlanceModifier
                .fillMaxWidth()
                .clickable(actionFor(WidgetDestination.Home)),
            snapshot,
            images,
        )
        Spacer(GlanceModifier.height(14.dp))
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .clickable(actionFor(WidgetDestination.Best50)),
        ) {
            WidgetText(
                text = context.getString(R.string.widget_personal_best),
                style = sectionStyle(snapshot.accentArgb),
            )
            Spacer(GlanceModifier.height(6.dp))
            val visibleScores = snapshot.topScores.take(3)
            visibleScores.forEachIndexed { index, score ->
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    images.covers[score.imageName]?.let { bitmap ->
                        Image(
                            provider = ImageProvider(bitmap),
                            contentDescription = null,
                            modifier = GlanceModifier.size(34.dp).cornerRadius(7.dp),
                        )
                        Spacer(GlanceModifier.width(8.dp))
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetText(text = score.title, style = bodyStyle())
                        Row {
                            WidgetText(text = score.difficulty.displayDifficulty(), style = difficultyStyle(score.difficulty))
                            WidgetText(text = " · ${score.achievement.formatAchievement()}", style = secondaryStyle())
                        }
                    }
                    ScoreRatingText(score.rating)
                }
                if (index < visibleScores.lastIndex) Spacer(GlanceModifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun WidgetAvatar(bitmap: Bitmap?, dimension: androidx.compose.ui.unit.Dp) {
    bitmap?.let {
        Image(
            provider = ImageProvider(it),
            contentDescription = null,
            modifier = GlanceModifier.size(dimension).cornerRadius(dimension / 2),
        )
    }
}

@Composable
private fun RowScope.Stat(label: String, value: Int) {
    Column(modifier = GlanceModifier.defaultWeight()) {
        WidgetText(text = value.toString(), style = statValueStyle())
        WidgetText(text = label, style = statLabelStyle())
    }
}

private fun titleStyle() = TextStyle(color = WidgetColors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
@SuppressLint("RestrictedApi")
private fun sectionStyle(accentArgb: Int) = TextStyle(
    color = ColorProvider(Color(accentArgb)),
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
)
private fun bodyStyle() = TextStyle(color = WidgetColors.primary, fontSize = 13.sp)
private fun secondaryStyle() = TextStyle(color = WidgetColors.secondary, fontSize = 11.sp)
private fun statValueStyle() = TextStyle(
    color = WidgetColors.primary,
    fontSize = 18.sp,
    fontWeight = FontWeight.Bold,
)
private fun statLabelStyle() = TextStyle(
    color = WidgetColors.secondary,
    fontSize = 13.sp,
    fontWeight = FontWeight.Bold,
)
private fun difficultyStyle(difficulty: String) = TextStyle(color = difficultyColorProvider(difficulty), fontSize = 11.sp)

/** 小组件的成绩卡片 Rating：和 App 内卡片一样按单曲 Rating ×50 取段位牌配色。 */
@Composable
private fun ScoreRatingText(rating: Int) {
    val context = LocalContext.current
    val typeface = LocalWidgetTypefaces.current.bold
    Image(
        provider = ratingTextProvider(
            context = context,
            text = rating.toString(),
            rating = rating * 50, // 段位牌配色按单曲 Rating ×50 映射到 0–16000 区间，显示值不变
            fontSizeSp = 15f,
            typeface = typeface,
        ),
        contentDescription = rating.toString(),
    )
}

/**
 * 小组件文字：选中自定义字体时画成位图（RemoteViews 不支持 App 字体），否则沿用 Glance 文本。
 */
@Composable
private fun WidgetText(
    text: String,
    style: TextStyle,
    maxLines: Int = 1,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val typefaces = LocalWidgetTypefaces.current
    if (!typefaces.available) {
        Text(text = text, style = style, maxLines = maxLines, modifier = modifier)
        return
    }
    Image(
        provider = widgetTextProvider(context, text, style, typefaces),
        contentDescription = text,
        modifier = modifier,
    )
}

@SuppressLint("RestrictedApi")
private fun widgetTextProvider(
    context: Context,
    text: String,
    style: TextStyle,
    typefaces: WidgetTypefaces,
): ImageProvider {
    val fontWeight = style.fontWeight ?: androidx.glance.text.FontWeight.Normal
    val isBold = fontWeight.value >= 600
    val fallback = Typeface.create(Typeface.DEFAULT, if (isBold) Typeface.BOLD else Typeface.NORMAL)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = (style.fontSize?.value ?: 14f) * context.resources.displayMetrics.scaledDensity
        typeface = (if (isBold) typefaces.bold else typefaces.regular) ?: fallback
        color = style.color.getColor(context).toArgb()
    }
    val padding = 1
    val textWidth = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
    val fontMetrics = paint.fontMetrics
    val textHeight = ceil(fontMetrics.descent - fontMetrics.ascent).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(
        textWidth + padding * 2,
        textHeight + padding * 2,
        Bitmap.Config.ARGB_8888,
    )
    Canvas(bitmap).drawText(text, padding.toFloat(), padding - fontMetrics.ascent, paint)
    return ImageProvider(bitmap)
}

/** 总 Rating：段位牌渐变，虹牌用对角方向。 */
@Composable
private fun RatingText(rating: Int, compact: Boolean = false) {
    val context = LocalContext.current
    val typeface = LocalWidgetTypefaces.current.bold
    Image(
        provider = ratingTextProvider(
            context = context,
            text = rating.toString(),
            rating = rating,
            fontSizeSp = if (compact) 13f else 28f,
            typeface = typeface,
        ),
        contentDescription = rating.toString(),
    )
}

/**
 * Glance 的 [TextStyle] 只接受纯色，段位牌渐变只能自己画成位图再交给 [Image]。
 * 位图按 scaledDensity 渲染，所以系统字体缩放和 App 内的文字一致。
 */
private fun ratingTextProvider(
    context: Context,
    text: String,
    rating: Int,
    fontSizeSp: Float,
    typeface: android.graphics.Typeface?,
): ImageProvider {
    val darkTheme = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val colors = ratingGradientColors(rating, dimOnLightSurface = !darkTheme).map { it.toArgb() }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fontSizeSp * context.resources.displayMetrics.scaledDensity
        this.typeface = typeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val padding = 1
    val textWidth = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
    val fontMetrics = paint.fontMetrics
    val textHeight = ceil(fontMetrics.descent - fontMetrics.ascent).toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(
        textWidth + padding * 2,
        textHeight + padding * 2,
        Bitmap.Config.ARGB_8888,
    )
    // 虹牌用对角渐变，其余档位沿牌面做竖向渐变，和 App 内的 ratingBrush 一致。
    paint.shader = if (rating >= 15_000) {
        LinearGradient(
            0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
            colors.toIntArray(), null, Shader.TileMode.CLAMP,
        )
    } else {
        LinearGradient(
            0f, 0f, 0f, bitmap.height.toFloat(),
            colors.toIntArray(), null, Shader.TileMode.CLAMP,
        )
    }
    Canvas(bitmap).drawText(text, padding.toFloat(), padding - fontMetrics.ascent, paint)
    return ImageProvider(bitmap)
}

@SuppressLint("RestrictedApi")
private fun difficultyColorProvider(difficulty: String): ColorProvider = ColorProvider(
    when {
        difficulty.contains("basic", true) -> R.color.widget_difficulty_basic
        difficulty.contains("advanced", true) -> R.color.widget_difficulty_advanced
        difficulty.contains("expert", true) -> R.color.widget_difficulty_expert
        difficulty.contains("remaster", true) -> R.color.widget_difficulty_remaster
        difficulty.contains("master", true) -> R.color.widget_difficulty_master
        else -> R.color.widget_difficulty_unknown
    },
)

private fun Double.formatAchievement(): String = "%.4f%%".format(Locale.ROOT, this)
private fun String.displayDifficulty(): String = when {
    equals("remaster", true) -> "RE:MASTER"
    else -> uppercase(Locale.ROOT)
}
private fun serverLabel(context: Context, server: String?): String = when (server?.lowercase()) {
    "cn" -> context.getString(R.string.server_cn)
    "intl", "us", "usa" -> context.getString(R.string.server_intl)
    else -> context.getString(R.string.server_jp)
}
