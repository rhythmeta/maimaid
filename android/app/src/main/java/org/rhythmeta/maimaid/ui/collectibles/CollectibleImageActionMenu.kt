package org.rhythmeta.maimaid.ui.collectibles

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.ui.components.setClipboardPrimaryClip
import org.rhythmeta.maimaid.ui.song.prepareSharedJacket
import org.rhythmeta.maimaid.ui.song.saveJacketToDownloads
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.window.WindowListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CollectibleImageActionMenu(
    expanded: Boolean,
    source: File?,
    item: Collectible,
    title: String,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    scope: CoroutineScope,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val savedMessage = stringResource(R.string.collectible_image_saved)
    val failedMessage = stringResource(R.string.song_jacket_action_failed)
    val copiedMessage = stringResource(R.string.common_copied_to_clipboard)
    val chooserTitle = stringResource(R.string.collectible_image_share_chooser)
    val haptic = LocalHapticFeedback.current
    val fileName = "${item.kind}-${item.id}-${title.ifBlank { "collectible" }}"

    fun withSource(action: suspend (File) -> Unit) {
        val file = source ?: return
        onDismiss()
        scope.launch { action(file) }
    }
    WindowListPopup(
        show = expanded,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = onDismiss,
    ) {
        ListPopupColumn {
            CollectibleImageActionItem(stringResource(R.string.song_jacket_download), Icons.Rounded.Download, source != null) {
                withSource { file -> onMessage(if (saveJacketToDownloads(context, file, fileName)) savedMessage else failedMessage) }
            }
            CollectibleImageActionItem(stringResource(R.string.song_jacket_copy), Icons.Rounded.ContentCopy, source != null) {
                withSource { file ->
                    val shared = prepareSharedJacket(context, file, fileName)
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    if (shared != null && clipboard != null) {
                        setClipboardPrimaryClip(clipboard, ClipData.newUri(context.contentResolver, title, shared.uri))
                        onMessage(copiedMessage)
                    } else onMessage(failedMessage)
                }
            }
            CollectibleImageActionItem(stringResource(R.string.song_jacket_share), Icons.Rounded.Share, source != null) {
                withSource { file ->
                    val shared = prepareSharedJacket(context, file, fileName)
                    if (shared == null) {
                        onMessage(failedMessage)
                        return@withSource
                    }
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = shared.mimeType
                            putExtra(Intent.EXTRA_STREAM, shared.uri)
                            clipData = ClipData.newUri(context.contentResolver, title, shared.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, chooserTitle))
                    }.onFailure { onMessage(failedMessage) }
                }
            }
        }
    }
    // Keep the same haptic feedback as the song cover menu, including on cold-cache image loads.
    if (expanded) LaunchedEffect(Unit) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    }
}

@Composable
private fun CollectibleImageActionItem(text: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val color = if (enabled) MiuixTheme.colorScheme.onSurfaceContainer else MiuixTheme.colorScheme.disabledOnSecondaryVariant
    Row(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(text, style = MiuixTheme.textStyles.body1, color = color)
    }
}
