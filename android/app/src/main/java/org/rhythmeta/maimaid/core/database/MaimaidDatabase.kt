package org.rhythmeta.maimaid.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.UUID

@Database(
    entities = [
        SongEntity::class,
        SheetEntity::class,
        UserProfileEntity::class,
        ScoreEntity::class,
        PlayRecordEntity::class,
        SongCategoryEntity::class,
        GameVersionEntity::class,
        SongAliasEntity::class,
        PresetAvatarEntity::class,
        Collectible::class,
        SongCollectionEntity::class,
        SongCollectionItemEntity::class,
    ],
    version = 13,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class MaimaidDatabase : RoomDatabase() {
    abstract fun collectibleDao(): CollectibleDao
    abstract fun catalogDao(): CatalogDao
    abstract fun presetAvatarDao(): PresetAvatarDao
    abstract fun profileDao(): ProfileDao
    abstract fun scoreDao(): ScoreDao
    abstract fun songCollectionDao(): SongCollectionDao

    companion object {
        val Migration12To13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN gameVersion TEXT")
            }
        }

        val Migration11To12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE collectibles ADD COLUMN translations TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val Migration10To11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE collectibles ADD COLUMN description TEXT")
                db.execSQL("ALTER TABLE collectibles ADD COLUMN songs TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val Migration9To10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE collectibles (" +
                        "kind TEXT NOT NULL, id INTEGER NOT NULL, name TEXT NOT NULL, " +
                        "rare TEXT, image TEXT, condition TEXT, genre TEXT, PRIMARY KEY(kind, id))",
                )
            }
        }

        val Migration8To9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // The China cabinet reports a per-chart play count. Existing rows have no
                // value, and the column stays nullable so "unknown" is not stored as zero.
                db.execSQL("ALTER TABLE `scores` ADD COLUMN `playCount` INTEGER")
            }
        }

        val Migration7To8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Otogame imports previously stored the full SHA-256 digest. Use the
                // same first 16 bytes and UUID bits as new imports and iOS, retaining
                // every record and allowing subsequent imports to find duplicates.
                db.query("""
                    SELECT rowid, CASE WHEN length(id) = 64 AND id NOT GLOB '*[^0-9a-fA-F]*' THEN lower(
                        substr(id, 1, 8) || '-' || substr(id, 9, 4) || '-5' ||
                        substr(id, 14, 3) || '-' ||
                        substr('89ab89ab89ab89ab', instr('0123456789abcdef', lower(substr(id, 17, 1))), 1) ||
                        substr(id, 18, 3) || '-' || substr(id, 21, 12)
                    ) ELSE NULL END FROM play_records
                    ORDER BY rowid
                """.trimIndent()).use { records ->
                    // Keep all rows in the result: CursorWindow may re-run the query
                    // while paging, so filtering out updated IDs would skip records.
                    while (records.moveToNext()) {
                        if (records.isNull(1)) continue
                        var id = records.getString(1)
                        while (db.query("SELECT 1 FROM play_records WHERE id IN (?, ?) LIMIT 1", arrayOf(id, id.uppercase())).use { it.moveToFirst() }) {
                            // An older cross-platform import may already contain the UUID.
                            // Preserve both rows instead of overwriting either history entry.
                            id = UUID.randomUUID().toString()
                        }
                        db.execSQL("UPDATE play_records SET id = ? WHERE rowid = ?", arrayOf<Any>(id, records.getLong(0)))
                    }
                }
            }
        }

        val Migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `preset_avatars` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`genre` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        val Migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `intlVersion` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `intlLevel` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `intlLevelValue` REAL")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `intlInternalLevel` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `intlInternalLevelValue` REAL")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `cnVersion` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `cnLevel` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `cnLevelValue` REAL")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `cnInternalLevel` TEXT")
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `cnInternalLevelValue` REAL")
            }
        }

        val Migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sheets` ADD COLUMN `multiverInternalLevelValue` TEXT")
            }
        }

        val Migration4To5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_play_records_profileId_sheetKey` " +
                        "ON `play_records` (`profileId`, `sheetKey`)",
                )
            }
        }

        val Migration5To6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `song_collections` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `sortIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `song_collection_items` (`id` TEXT NOT NULL, `collectionId` TEXT NOT NULL, `songId` TEXT NOT NULL, `chartType` TEXT NOT NULL, `difficulty` TEXT NOT NULL, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_collections_sortIndex` ON `song_collections` (`sortIndex`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_collections_updatedAt` ON `song_collections` (`updatedAt`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_song_collection_items_collectionId_songId_chartType_difficulty` ON `song_collection_items` (`collectionId`, `songId`, `chartType`, `difficulty`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_collection_items_collectionId_position` ON `song_collection_items` (`collectionId`, `position`)")
            }
        }

        val Migration6To7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `song_collections` ADD COLUMN `clientUpdatedAt` INTEGER")
                db.execSQL("ALTER TABLE `song_collection_items` ADD COLUMN `clientUpdatedAt` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_collections_clientUpdatedAt` ON `song_collections` (`clientUpdatedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_collection_items_clientUpdatedAt` ON `song_collection_items` (`clientUpdatedAt`)")
            }
        }
    }
}
