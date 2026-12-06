package org.rhythmeta.maimaid.core.font

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as AndroidFontFamily
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.theme.CjkFont
import org.rhythmeta.maimaid.ui.theme.WesternFont

/**
 * 主题字体的按需下载与组合。
 *
 * 字体不随包体分发：第一次选中某个字体时才从 Google Fonts 拉取到 `filesDir/app-fonts/`，
 * 之后直接复用缓存。西文字体用 Google Fonts 的 TTF 字幕（每档字重几十 KB），
 * 中文字体用 Noto Sans SC/TC/JP 的可变字体（约 18 MB，只在选中时下载一次）。
 *
 * 组合方式：以西文为基底字体，把 Noto 作为自定义回退族挂上去，
 * 这样同一段文字里拉丁走西文字体、汉字走 Noto。
 */
class AppFontRepository(private val context: Context) {
    private val root = File(context.filesDir, "app-fonts")
    private val resolved = mutableMapOf<String, FontFamily>()
    private val resolvedTypefaces = mutableMapOf<String, android.graphics.Typeface>()

    /** 解析当前选择对应的字体族；null 表示用系统默认字体。 */
    suspend fun resolve(western: WesternFont, cjk: CjkFont, locale: Locale = Locale.getDefault()): FontFamily? =
        withContext(Dispatchers.IO) {
            if (western == WesternFont.Default && cjk == CjkFont.Default) return@withContext null
            val cjkName = cjk.notoFamilyName(locale)
            val key = "${western.value}|${cjk.value}|$cjkName"
            resolved[key]?.let { return@withContext it }

            val cjkFile = cjkName?.let { name -> cachedCjkFile(name) }
            val family = runCatching { composeFamily(western, cjkFile) }.getOrNull()
            // 只缓存成功结果：字体刚下载完时不能再返回之前的 null。
            if (family != null) resolved[key] = family
            family
        }

    /** 当前选择是否已经下载好，可以立即切换。 */
    fun isCached(western: WesternFont, cjk: CjkFont, locale: Locale = Locale.getDefault()): Boolean {
        val westernReady = when (western) {
            WesternFont.Default, WesternFont.Sora -> true // Sora 随包体分发，无需下载
            WesternFont.Nunito -> cachedLatinFiles("Nunito").orEmpty().keys.containsAll(LATIN_WEIGHTS)
        }
        val cjkReady = cjk.notoFamilyName(locale)?.let { cachedCjkFile(it) != null } ?: true
        return westernReady && cjkReady
    }

    /**
     * 下载当前选择缺失的字体文件，[onProgress] 收到 0..1 的进度（总量未知时为 null）。
     * 返回是否全部就绪；失败时已下载的文件会保留，重试只需补缺失部分。
     */
    suspend fun download(
        western: WesternFont,
        cjk: CjkFont,
        locale: Locale = Locale.getDefault(),
        onProgress: suspend (Float?) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val sources = runCatching { fontSources(western, cjk, locale) }.getOrNull()
            ?: return@withContext false
        val pending = sources.filter { !it.destination.isFile || it.destination.length() == 0L }
        if (pending.isEmpty()) {
            onProgress(1f)
            return@withContext true
        }
        val sizes = pending.map { contentLength(it.url) }
        val total = if (sizes.all { it > 0 }) sizes.sum() else 0L
        var downloaded = 0L
        onProgress(if (total > 0) 0f else null)
        for ((index, source) in pending.withIndex()) {
            val ok = runCatching {
                download(source.url, source.destination) { bytes ->
                    downloaded += bytes
                    if (total > 0) {
                        val fraction = (downloaded.toFloat() / total).coerceIn(0f, 1f)
                        onProgress(fraction)
                    }
                }
            }.isSuccess
            if (!ok) return@withContext false
            if (sizes[index] <= 0 && total > 0) downloaded += sizes[index].coerceAtLeast(0)
        }
        onProgress(1f)
        true
    }

    private data class FontSource(val url: String, val destination: File)

    private fun fontSources(western: WesternFont, cjk: CjkFont, locale: Locale): List<FontSource> {
        root.mkdirs()
        val sources = mutableListOf<FontSource>()
        // Sora 用包内的 res/font/sora.ttf，不参与下载。
        western.googleFamily?.let { family ->
            val slug = family.lowercase(Locale.ROOT).replace(" ", "-")
            parseCss(
                fetchText(
                    "https://fonts.googleapis.com/css?family=$family:${LATIN_WEIGHTS.joinToString(",")}",
                    legacyUserAgent = true,
                ),
            ).forEach { (weight, url) ->
                sources += FontSource(url, File(root, "$slug-$weight.ttf"))
            }
        }
        cjk.notoFamilyName(locale)?.let { name ->
            val slug = name.lowercase(Locale.ROOT).replace(" ", "")
            sources += FontSource(
                "https://raw.githubusercontent.com/google/fonts/main/ofl/$slug/" +
                    name.replace(" ", "") + "%5Bwght%5D.ttf",
                File(root, "$slug-vf.ttf"),
            )
        }
        return sources
    }

    private fun cachedLatinFiles(family: String): Map<Int, File>? {
        val slug = family.lowercase(Locale.ROOT).replace(" ", "-")
        val files = LATIN_WEIGHTS.mapNotNull { weight ->
            File(root, "$slug-$weight.ttf").takeIf { it.isFile && it.length() > 0 }?.let { weight to it }
        }.toMap()
        return files.takeIf { it.isNotEmpty() }
    }

    private fun cachedCjkFile(familyName: String): File? {
        val slug = familyName.lowercase(Locale.ROOT).replace(" ", "")
        return File(root, "$slug-vf.ttf").takeIf { it.isFile && it.length() > 0 }
    }

    private fun contentLength(url: String): Long = runCatching {
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "HEAD"
            if (url.contains("fonts.googleapis.com")) setRequestProperty("User-Agent", LEGACY_USER_AGENT)
        }.contentLengthLong
    }.getOrDefault(0L)

    private fun parseCss(css: String): List<Pair<Int, String>> =
        Regex("""@font-face\s*\{([^}]*)\}""").findAll(css).mapNotNull { match ->
            val body = match.groupValues[1]
            val weight = Regex("""font-weight:\s*(\d+)""").find(body)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@mapNotNull null
            val url = Regex("""url\((https://[^)]+)\)""").find(body)?.groupValues?.get(1)
                ?: return@mapNotNull null
            weight to url
        }.toList()

    private fun soraFont(weight: Int): PlatformFont =
        PlatformFont.Builder(context.resources, R.font.sora)
            .setWeight(weight)
            .setFontVariationSettings("'wght' $weight")
            .build()

    /**
     * Noto 的 400 实例比系统中文（MiSans/OPPO Sans）细不少，正文一档抬到 500 才不显单薄；
     * 其余字重保持原值。
     */
    private fun notoFont(file: File, weight: Int): PlatformFont {
        val axisWeight = if (weight <= 400) 500 else weight
        return PlatformFont.Builder(file)
            .setWeight(weight)
            .setFontVariationSettings("'wght' $axisWeight")
            .build()
    }

    /**
     * 每个字重单独构建一个「西文 + 中文回退」组合 Typeface，再包装成 Compose 的 [FontFamily]。
     * 这样既能中西文混排，又保留分字重（否则 Compose 只会拿到一个默认字面，粗体全丢）。
     */
    /**
     * 供小组件（RemoteViews 无法使用自定义字体）画位图文字时取用：
     * 返回对应字重的组合 Typeface，取不到时返回系统默认字重。
     */
    suspend fun resolveTypeface(
        western: WesternFont,
        cjk: CjkFont,
        weight: Int = 700,
        locale: Locale = Locale.getDefault(),
    ): android.graphics.Typeface? = withContext(Dispatchers.IO) {
        if (western == WesternFont.Default && cjk == CjkFont.Default) return@withContext null
        val cacheKey = "typeface|${western.value}|${cjk.value}|${cjk.notoFamilyName(locale)}|$weight"
        resolvedTypefaces[cacheKey]?.let { return@withContext it }
        val cjkFile = cjk.notoFamilyName(locale)?.let { cachedCjkFile(it) }
        val westernFace = runCatching { westernFace(western, weight) }.getOrNull()
        val cjkFace = cjkFile?.let { runCatching { cjkFace(it, weight) }.getOrNull() }
        val base = westernFace ?: cjkFace ?: return@withContext null
        val typeface = runCatching {
            val builder = Typeface.CustomFallbackBuilder(base)
            if (westernFace != null && cjkFace != null) builder.addCustomFallback(cjkFace)
            builder.build()
        }.getOrNull()
        if (typeface != null) resolvedTypefaces[cacheKey] = typeface
        typeface
    }

    private fun composeFamily(western: WesternFont, cjkFile: File?): FontFamily? {
        if (western == WesternFont.Default && cjkFile == null) return null
        val fonts = FONT_WEIGHTS.mapNotNull { weight ->
            val westernFace = westernFace(western, weight)
            val cjkFace = cjkFile?.let { cjkFace(it, weight) }
            val base = westernFace ?: cjkFace ?: return@mapNotNull null
            val builder = Typeface.CustomFallbackBuilder(base)
            if (westernFace != null && cjkFace != null) builder.addCustomFallback(cjkFace)
            TypefaceBackedFont(FontWeight(weight), builder.build())
        }
        return fonts.takeIf { it.isNotEmpty() }?.let { FontFamily(it) }
    }

    private fun westernFace(western: WesternFont, weight: Int): AndroidFontFamily? = when (western) {
        WesternFont.Default -> null
        WesternFont.Sora -> singleFace(soraFont(weight))
        WesternFont.Nunito -> cachedLatinFiles("Nunito")?.get(weight)?.let { file ->
            singleFace(PlatformFont.Builder(file).setWeight(weight).build())
        }
    }

    private fun cjkFace(file: File, weight: Int): AndroidFontFamily = singleFace(notoFont(file, weight))

    private fun singleFace(font: PlatformFont): AndroidFontFamily = AndroidFontFamily.Builder(font).build()

    private fun fetchText(url: String, legacyUserAgent: Boolean): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (legacyUserAgent) setRequestProperty("User-Agent", LEGACY_USER_AGENT)
        }
        return connection.inputStream.bufferedReader().use { it.readText() }
    }

    private suspend fun download(url: String, destination: File, onBytes: suspend (Long) -> Unit = {}) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            if (url.contains("fonts.googleapis.com")) setRequestProperty("User-Agent", LEGACY_USER_AGENT)
        }
        val temporary = File(destination.parentFile, destination.name + ".part")
        connection.inputStream.use { input ->
            temporary.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    onBytes(read.toLong())
                }
            }
        }
        check(temporary.length() > 0) { "Empty font file." }
        check(temporary.renameTo(destination)) { "Unable to store font file." }
    }

    private val WesternFont.googleFamily: String?
        get() = when (this) {
            WesternFont.Default -> null
            WesternFont.Sora -> "Sora"
            WesternFont.Nunito -> "Nunito"
        }

    private fun CjkFont.notoFamilyName(locale: Locale): String? {
        if (this == CjkFont.Default) return null
        val language = locale.language.lowercase(Locale.ROOT)
        val script = locale.script.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        return when {
            language == "ja" -> "Noto Sans JP"
            language == "zh" && (script == "hant" || country in setOf("TW", "HK", "MO")) -> "Noto Sans TC"
            else -> "Noto Sans SC"
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 60_000
        /** 旧版 UA 才会让 Google Fonts 返回 TTF 而不是 woff2。 */
        const val LEGACY_USER_AGENT = "Mozilla/5.0 (Windows NT 6.1; WOW64)"
        val LATIN_WEIGHTS = listOf(400, 500, 600, 700, 800)
        val FONT_WEIGHTS = listOf(400, 500, 600, 700, 800)
    }
}

/**
 * 把一个已经按字重构建好的组合 Typeface 包装成 Compose 的 [Font]。
 * Compose 没有公开 API 直接接收 Typeface，只能走 [AndroidFont] 子类。
 */
private class TypefaceBackedFont(
    override val weight: FontWeight,
    private val typeface: android.graphics.Typeface,
) : AndroidFont(FontLoadingStrategy.Blocking, TypefaceBackedFontLoader, FontVariation.Settings()) {
    override val style: FontStyle get() = FontStyle.Normal

    fun typeface(): android.graphics.Typeface = typeface
}

private object TypefaceBackedFontLoader : AndroidFont.TypefaceLoader {
    override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface =
        (font as? TypefaceBackedFont)?.typeface() ?: android.graphics.Typeface.DEFAULT

    override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface =
        loadBlocking(context, font)
}
