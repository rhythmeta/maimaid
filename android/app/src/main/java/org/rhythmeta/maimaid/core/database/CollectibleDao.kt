package org.rhythmeta.maimaid.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectibleDao {
    @Query("SELECT * FROM collectibles ORDER BY kind, id DESC")
    fun observeAll(): Flow<List<Collectible>>

    @Query("SELECT * FROM collectibles WHERE kind = :kind AND id = :id")
    fun observe(kind: String, id: Int): Flow<Collectible?>

    @Query("DELETE FROM collectibles")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM collectibles")
    suspend fun count(): Int

    @Insert
    suspend fun insert(items: List<Collectible>)

    @Transaction
    suspend fun replace(items: List<Collectible>) {
        clear()
        insert(items)
    }
}
