package org.rhythmeta.maimaid.ui.song

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.CompletableDeferred
import org.rhythmeta.maimaid.core.chart.Chart
import org.rhythmeta.maimaid.core.chart.ChartProgress
import org.rhythmeta.maimaid.core.chart.PreparedChart
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun ChartFullscreen(
    onDismiss: () -> Unit,
    onFirstFrame: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Rotate the host while the inline preview is still visible. Opening the dialog
    // before the resize lets Android capture a portrait version of the landscape HUD.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            if (previous != null) activity.requestedOrientation = previous
        }
    }
    val bounds = LocalWindowInfo.current.containerSize
    if (bounds.width <= bounds.height) {
        BackHandler(onBack = onDismiss)
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        val view = LocalView.current
        val firstDraw = remember(view) { CompletableDeferred<Unit>() }
        DisposableEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.apply {
                setWindowAnimations(0)
                setBackgroundDrawableResource(android.R.color.black)
            }
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
        LaunchedEffect(view, LocalConfiguration.current.orientation) {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        LaunchedEffect(firstDraw) {
            firstDraw.await()
            withFrameNanos { }
            onFirstFrame()
        }
        // The dialog can receive its new constraints one layout pass after the host.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth > maxHeight) {
                Box(Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    if (!firstDraw.isCompleted) firstDraw.complete(Unit)
                }) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun ChartFullscreenStats(
    chart: Chart,
    prepared: PreparedChart,
    noExLabel: String?,
    positionMs: () -> Double,
) {
    val noExTimes = prepared.breakNoExCompletionTimes
    val noExCount by remember(prepared, positionMs) {
        derivedStateOf { prepared.countCompleted(noExTimes, positionMs()) }
    }
    val progress = remember(chart) { ChartProgress(chart.notes) }
    val current by remember(progress, positionMs) { derivedStateOf { progress.at(positionMs()) } }
    val total = progress.total
    BoxWithConstraints(Modifier.fillMaxSize().displayCutoutPadding().padding(12.dp)) {
        val font = with(LocalDensity.current) { minOf(maxWidth / 50, maxHeight / 22, 18.dp).toSp() }
        Text(
            text = "FiNALE Rate\n${rate(current.finale(total), 2)}\n\nDELUXE Rate\n${rate(current.deluxe(total), 4)}",
            modifier = Modifier.align(Alignment.CenterStart),
            color = Color.White,
            fontSize = font,
            fontWeight = FontWeight.Bold,
            lineHeight = font * 1.3f,
        )
        val labels = remember(noExLabel) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = DensityColors.tap)) { append("TAP\n") }
                withStyle(SpanStyle(color = DensityColors.hold)) { append("HOLD\n") }
                withStyle(SpanStyle(color = DensityColors.slide)) { append("SLIDE\n") }
                withStyle(SpanStyle(color = DensityColors.touch)) { append("TOUCH\n") }
                withStyle(SpanStyle(color = DensityColors.breakNote)) {
                    append("BREAK\n")
                    if (noExLabel != null) append("$noExLabel\n")
                }
                append("TOTAL")
            }
        }
        // Reserve enough space for four-digit counts so the labels stay put during playback.
        val panelWidth = minOf(maxWidth * .19f, 200.dp)
        val countFont = with(LocalDensity.current) { minOf(panelWidth / 11, maxHeight / 22).toSp() }
        Row(Modifier.align(Alignment.CenterEnd).width(panelWidth)) {
            Text(
                text = labels,
                modifier = Modifier.width(panelWidth * .4f),
                color = Color.White,
                fontSize = countFont,
                fontWeight = FontWeight.Bold,
                lineHeight = countFont * 1.3f,
            )
            Text(
                text = "${current.tap} / ${total.tap}\n${current.hold} / ${total.hold}\n" +
                    "${current.slide} / ${total.slide}\n${current.touch} / ${total.touch}\n" +
                    "${current.breaks} / ${total.breaks}\n" +
                    (if (noExLabel != null) "$noExCount / ${noExTimes.size}\n" else "") +
                    "${current.all} / ${total.all}",
                color = Color.White,
                fontSize = countFont,
                fontWeight = FontWeight.Bold,
                lineHeight = countFont * 1.3f,
            )
        }
    }
}

internal fun rate(value: Long, precision: Int): String {
    if (value == 0L) return "0%"
    val digits = value.toString().padStart(precision + 1, '0')
    return "${digits.dropLast(precision)}.${digits.takeLast(precision)}%"
}
