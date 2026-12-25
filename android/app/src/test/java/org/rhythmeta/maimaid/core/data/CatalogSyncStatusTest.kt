package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class CatalogSyncStatusTest {
    private val covers = CatalogSyncProgress(CatalogSyncStage.Covers, 0.5f)

    @Test
    fun catalogTakesPriorityUntilReady() {
        val bundle = CatalogSyncProgress(CatalogSyncStage.CatalogBundle, 0.2f)
        assertNull(CatalogSyncStatus.Checking.activeDownloadProgress(covers))
        assertSame(bundle, CatalogSyncStatus.Downloading("v1", bundle).activeDownloadProgress(covers))
        val ready = CatalogSyncStatus.Ready("v1", fromCache = false)
        assertSame(covers, ready.activeDownloadProgress(covers))
        assertNull(ready.activeDownloadProgress(null))
    }

    @Test
    fun resumedCoverDownloadIsVisibleWithCachedCatalog() {
        assertSame(covers, CatalogSyncStatus.Ready("v1", fromCache = true).activeDownloadProgress(covers))
    }
}
