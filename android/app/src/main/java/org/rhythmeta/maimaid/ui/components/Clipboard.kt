package org.rhythmeta.maimaid.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

@Suppress("UsePropertyAccessSyntax")
internal fun setClipboardPrimaryClip(clipboard: ClipboardManager, clip: ClipData) {
    clipboard.setPrimaryClip(clip)
}

internal fun copyToClipboard(
    context: Context,
    label: String,
    value: String,
): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    setClipboardPrimaryClip(clipboard, ClipData.newPlainText(label, value))
    return true
}
