package org.rhythmeta.maimaid.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.rhythmeta.maimaid.core.database.CollectibleDao
import org.rhythmeta.maimaid.core.network.StaticBundleClient

class CollectibleRepository(
    private val dao: CollectibleDao,
    private val client: StaticBundleClient,
) {
    val items = dao.observeAll()
    fun observe(kind: String, id: Int) = dao.observe(kind, id)
    private var revision: String? = null
    private val fallbackMutex = Mutex()

    suspend fun hasData(): Boolean = dao.count() > 0

    /** Compatibility only for bundles published before collectible_index was included. */
    suspend fun refresh() {
        if (items.first().isNotEmpty()) return
        fallbackMutex.withLock {
            if (items.first().isNotEmpty()) return
            apply(client.fetchCollectibles())
        }
    }

    suspend fun apply(index: CollectibleIndex) {
        if (revision == index.revision) return
        withContext(Dispatchers.Default) { index.validate() }
        dao.replace(index.items)
        revision = index.revision
    }
}
