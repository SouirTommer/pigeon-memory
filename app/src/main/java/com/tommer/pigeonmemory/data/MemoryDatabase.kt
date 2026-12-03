package com.tommer.pigeonmemory.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Schema 已匯出至 app/schemas（CI artifact），版本升級時以此核對 migration。
@Database(entities = [MemoryItem::class], version = 7, exportSchema = true)
abstract class MemoryDatabase : RoomDatabase() {
    abstract fun dao(): MemoryDao

    companion object {
        /** v2：加 sourceUri（圖庫原圖 URI），舊用戶資料原封不動保留。 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memory_items ADD COLUMN sourceUri TEXT")
            }
        }

        /** v3：加 note（用戶附註）。 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memory_items ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v4：加 subcategory（細分類）。 */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memory_items ADD COLUMN subcategory TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v5：為常用篩選及排序欄位建立索引。 */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_memory_items_category ON memory_items(category)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_memory_items_subcategory ON memory_items(subcategory)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_memory_items_createdAt ON memory_items(createdAt)"
                )
            }
        }

        /** v6：加 (status, createdAt) 複合索引同 sourceLabel 索引。 */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_memory_items_status_createdAt ON memory_items(status, createdAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_memory_items_sourceLabel ON memory_items(sourceLabel)"
                )
            }
        }

        /** v7：加 archived（封存）。 */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memory_items ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun build(context: Context): MemoryDatabase =
            Room.databaseBuilder(context, MemoryDatabase::class.java, "pigeon_memory.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .build()
    }
}
