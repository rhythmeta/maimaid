package org.rhythmeta.maimaid.core.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import org.rhythmeta.maimaid.core.database.MaimaidDatabase
import org.rhythmeta.maimaid.core.database.PresetAvatarDao
import org.rhythmeta.maimaid.core.database.PresetAvatarEntity
import org.rhythmeta.maimaid.core.network.StaticBundleClient
import java.io.File

@Serializable
data class PresetAvatar(
    val id: Int,
    val name: String,
    val genre: String,
) {
    val imageUrl: String
        get() = StaticAssetUrls.presetAvatarUrl(id)
}

class PresetAvatarRepository(
    private val client: StaticBundleClient,
    private val database: MaimaidDatabase,
    private val avatarDao: PresetAvatarDao,
    private val imageStore: PresetAvatarImageStore,
    private val collectibles: CollectibleImageStore,
) {
    val avatars: Flow<List<PresetAvatar>> = avatarDao.observeAvatars()
        .map { entities -> entities.map(PresetAvatarEntity::toPresetAvatar) }

    suspend fun list(): List<PresetAvatar> {
        return avatarDao.avatars().map(PresetAvatarEntity::toPresetAvatar)
    }

    suspend fun refresh(bundledAvatars: List<PresetAvatar>? = null): List<PresetAvatar> {
        // A catalog import must never wait on a second request. The picker refreshes
        // from the hosted list independently, including on devices with an older bundle.
        if (!bundledAvatars.isNullOrEmpty()) {
            val existing = list()
            if (existing.size > bundledAvatars.size) return existing
            return store(bundledAvatars)
        }
        val avatars = try {
            client.fetchPresetAvatars().icons.also { icons ->
                require(icons.isNotEmpty() && icons.all { it.id > 0 })
                require(icons.distinctBy { it.id }.size == icons.size)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return list()
        }
        if (avatars != list()) store(avatars)
        return avatars
    }

    private suspend fun store(avatars: List<PresetAvatar>): List<PresetAvatar> {
        database.withTransaction {
            avatarDao.deleteAll()
            avatarDao.upsertAll(avatars.map(PresetAvatar::toEntity))
        }
        return avatars
    }

    fun profileAvatarModel(path: String?, url: String?): Any? =
        resolveProfileAvatar(path, url, imageStore::fileFor, collectibles::fileFor)

    fun imageFileFor(id: Int): File? = imageStore.fileFor(id)

    fun imageFileFor(url: String?): File? = PresetAvatarUrl.iconId(url)?.let(imageStore::fileFor)

    /** Bytes already cached for these avatars, used as the baseline of a resumable sync progress. */
    fun installedBytes(avatars: Iterable<PresetAvatar>): Long =
        imageStore.installedBytes(avatars.map(PresetAvatar::id))

    suspend fun downloadMissing(
        avatars: Iterable<PresetAvatar>,
        onProgress: (completedItems: Int, totalItems: Int) -> Unit = { _, _ -> },
        download: suspend (id: Int, destination: File) -> Unit,
    ) = imageStore.downloadMissing(avatars, onProgress, download)
}

object PresetAvatarUrl {
    fun forIcon(id: Int): String = StaticAssetUrls.presetAvatarUrl(id)

    fun isPreset(url: String?): Boolean = iconId(url) != null

    fun iconId(url: String?): Int? = StaticAssetUrls.presetAvatarId(url)
}

private fun PresetAvatarEntity.toPresetAvatar() = PresetAvatar(id, name, genre)

private fun PresetAvatar.toEntity() = PresetAvatarEntity(id, name, genre)
