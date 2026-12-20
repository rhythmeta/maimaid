package org.rhythmeta.maimaid.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.rhythmeta.maimaid.core.data.PresetAvatarRepository

@Composable
fun rememberProfileAvatarModel(
    avatarPath: String?,
    avatarUrl: String?,
    presetAvatarRepository: PresetAvatarRepository,
): Any? = remember(avatarPath, avatarUrl, presetAvatarRepository) {
    presetAvatarRepository.profileAvatarModel(avatarPath, avatarUrl)
}
