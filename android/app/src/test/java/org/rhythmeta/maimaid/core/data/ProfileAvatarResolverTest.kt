package org.rhythmeta.maimaid.core.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileAvatarResolverTest {
    private val legacy = "https://assets2.lxns.net/maimai/icon/123.png"
    private val current = PresetAvatarUrl.forIcon(123)

    @Test
    fun selectedPresetUsesBothCachesBeforeRequestingCurrentUrl() {
        val preset = File("preset")
        val collectible = File("collectible")
        assertEquals(preset, resolveProfileAvatar(null, legacy, { preset }, { collectible }))
        assertEquals(collectible, resolveProfileAvatar(null, legacy, { null }, { url -> collectible.takeIf { url == current } }))
        assertEquals(current, resolveProfileAvatar(null, legacy, { null }, { null }))
    }

    @Test
    fun unselectedAvatarDoesNotResolveAnyPreset() {
        assertNull(resolveProfileAvatar(null, " ", { error("Unexpected preset") }, { error("Unexpected icon") }))
        val remote = "https://example.com/avatar.png"
        assertEquals(remote, resolveProfileAvatar(null, remote, { null }, { null }))
    }
}
