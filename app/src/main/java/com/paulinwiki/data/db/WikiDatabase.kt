package com.paulinwiki.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Article::class, ArticleSubcategory::class, GalleryImage::class, ArticleLink::class],
    version = 2,
    exportSchema = false,
)
abstract class WikiDatabase : RoomDatabase() {
    abstract fun articles(): ArticleDao

    companion object {
        /** 1 → 2: legenda nas fotos da galeria (1.5.0). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gallery_images ADD COLUMN caption TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2)

        fun create(context: Context): WikiDatabase =
            Room.databaseBuilder(context, WikiDatabase::class.java, "paulinwiki.db").addMigrations(*MIGRATIONS).build()
    }
}
