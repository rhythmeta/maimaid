package org.rhythmeta.maimaid.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import org.rhythmeta.maimaid.MainActivity
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.util.ratingGradientColors

// Draw in a square coordinate space so launchers scale the entire layout together.
internal fun Context.ratingWidget(
    snapshot: WidgetSnapshot,
    avatar: Bitmap?,
    regular: Typeface?,
    bold: Typeface?,
): RemoteViews {
    val side = (148 * resources.displayMetrics.density).toInt().coerceIn(148, 640)
    val bitmap = createBitmap(side, side)
    val canvas = Canvas(bitmap)
    canvas.scale(side / 148f, side / 148f)
    val primary = getColor(R.color.widget_primary)
    val secondary = getColor(R.color.widget_secondary)
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val description = mutableListOf<String>()

    fun label(text: String, x: Float, baseline: Float, size: Float, strong: Boolean = false) {
        description.add(text)
        paint.typeface = if (strong) bold ?: Typeface.DEFAULT_BOLD else regular
        paint.textSize = size
        paint.color = if (strong) primary else secondary
        val line = text.replace('\n', ' ').replace('\r', ' ')
        val visible = TextUtils.ellipsize(line, paint, 136f - x, TextUtils.TruncateAt.END)
        canvas.drawText(visible.toString(), x, baseline, paint)
    }

    if (snapshot.profileId != null) {
        if (avatar != null) {
            val dx = (avatar.width - avatar.height).coerceAtLeast(0) / 2
            val dy = (avatar.height - avatar.width).coerceAtLeast(0) / 2
            canvas.save()
            canvas.clipPath(Path().apply { addCircle(31f, 31f, 19f, Path.Direction.CW) })
            canvas.drawBitmap(
                avatar, Rect(dx, dy, avatar.width - dx, avatar.height - dy),
                RectF(12f, 12f, 50f, 50f), paint,
            )
            canvas.restore()
        }
        val start = if (avatar == null) 12f else 58f
        label(snapshot.profileName ?: getString(R.string.default_profile_name), start, 29f, 16f, true)
        val server = when (snapshot.server?.lowercase()) {
            "cn" -> R.string.server_cn
            "intl", "us", "usa" -> R.string.server_intl
            else -> R.string.server_jp
        }
        label(getString(server), start, 45f, 11f)
    }

    val rating = snapshot.rating
    if (rating != null) {
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val colors = ratingGradientColors(rating, dimOnLightSurface = !dark).map { it.toArgb() }
        paint.typeface = bold ?: Typeface.DEFAULT_BOLD
        paint.textSize = 28f
        val digits = rating.toString()
        val width = paint.measureText(digits)
        if (width > 124f) paint.textSize *= 124f / width
        paint.shader = LinearGradient(
            12f, 92f, if (rating >= 15_000) 12f + paint.measureText(digits) else 12f, 114f,
            colors.toIntArray(), null, Shader.TileMode.CLAMP,
        )
        canvas.drawText(digits, 12f, 114f, paint)
        paint.shader = null
        description.add(digits)
        label(getString(R.string.widget_dx_rating), 12f, 133f, 11f)
    } else {
        val message = if (snapshot.profileId == null) R.string.widget_no_profile else R.string.widget_no_scores
        label(getString(message), 12f, 128f, 11f)
    }

    val click = PendingIntent.getActivity(
        this, 0, widgetLaunchIntent(), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return RemoteViews(packageName, R.layout.widget_rating).apply {
        setOnClickPendingIntent(R.id.widget_root, click)
        setViewVisibility(R.id.widget_loading, View.GONE)
        setImageViewBitmap(R.id.widget_content, bitmap)
        setContentDescription(R.id.widget_content, description.joinToString(", "))
    }
}

internal fun Context.widgetLaunchIntent(): Intent =
    Intent.makeMainActivity(ComponentName(this, MainActivity::class.java))
        .setPackage(packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
