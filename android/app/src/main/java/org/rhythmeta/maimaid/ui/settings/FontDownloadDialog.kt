package org.rhythmeta.maimaid.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.ui.theme.CjkFont
import org.rhythmeta.maimaid.ui.theme.WesternFont
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 待下载的字体组合。 */
internal data class FontDownloadTarget(val western: WesternFont, val cjk: CjkFont)

/**
 * 切换字体前的下载确认 / 进度对话框。
 * 下载进行中时禁止关闭（[isDownloading] 为 true 时 onDismissRequest 传 null），完成后由调用方关闭。
 */
@Composable
internal fun FontDownloadDialog(
    target: FontDownloadTarget?,
    isDownloading: Boolean,
    progress: Float?,
    failed: Boolean,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = target != null,
        title = stringResource(R.string.font_download_title),
        summary = when {
            isDownloading -> null
            failed -> stringResource(R.string.font_download_failed)
            else -> stringResource(R.string.font_download_summary)
        },
        onDismissRequest = if (isDownloading) null else onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isDownloading) {
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = progress?.let { stringResource(R.string.font_download_progress, (it * 100).toInt()) }
                        ?: stringResource(R.string.font_download_waiting),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.font_download_cancel),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = if (failed) {
                            stringResource(R.string.font_download_retry)
                        } else {
                            stringResource(R.string.font_download_confirm)
                        },
                        onClick = onDownload,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}
