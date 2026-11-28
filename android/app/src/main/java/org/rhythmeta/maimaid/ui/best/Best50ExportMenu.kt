package org.rhythmeta.maimaid.ui.best

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.rhythmeta.maimaid.R
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
internal fun Best50ExportMenu(
    exporting: Boolean,
    onActionSelected: (Best50ExportAction) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val exportLabel = stringResource(R.string.best50_export)
    val exportingLabel = stringResource(R.string.best50_exporting)
    Box {
        IconButton(
            onClick = { expanded = true },
            enabled = !exporting,
            modifier = Modifier.semantics(mergeDescendants = true) {
                contentDescription = exportLabel
                if (exporting) {
                    disabled()
                    stateDescription = exportingLabel
                }
            },
        ) {
            if (exporting) {
                CircularProgressIndicator(
                    size = 20.dp,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(imageVector = Icons.Rounded.IosShare, contentDescription = null)
            }
        }
        WindowListPopup(
            show = expanded && !exporting,
            alignment = PopupPositionProvider.Align.End,
            enableWindowDim = true,
            onDismissRequest = { expanded = false },
        ) {
            ListPopupColumn {
                DropdownImpl(
                    text = stringResource(R.string.best50_save_to_gallery),
                    optionSize = 2,
                    isSelected = false,
                    index = 0,
                    onSelectedIndexChange = {
                        expanded = false
                        onActionSelected(Best50ExportAction.SaveToGallery)
                    },
                )
                DropdownImpl(
                    text = stringResource(R.string.collections_share),
                    optionSize = 2,
                    isSelected = false,
                    index = 1,
                    onSelectedIndexChange = {
                        expanded = false
                        onActionSelected(Best50ExportAction.Share)
                    },
                )
            }
        }
    }
}
