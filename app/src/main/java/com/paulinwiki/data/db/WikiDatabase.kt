package com.paulinwiki.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Article::class, ArticleSubcategory::class, GalleryImage::class, ArticleLink::class, GroupIntro::class],
    version = 4,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class WikiDatabase : RoomDatabase() {
    abstract fun articles(): ArticleDao

    companion object {
        /** 1 → 2: legenda nas fotos da galeria (1.5.0). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE gallery_images ADD COLUMN caption TEXT NOT NULL DEFAULT ''")
            }
        }

        /** 2 → 3: favoritos, página de Paulo (isOwner, extras) e apresentação dos grupos (1.7.0). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE articles ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE articles ADD COLUMN isOwner INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE articles ADD COLUMN extras TEXT NOT NULL DEFAULT '{}'")
                db.execSQL(GROUP_INTROS_SQL)
            }
        }

        private const val GROUP_INTROS_SQL =
            "CREATE TABLE IF NOT EXISTS `group_intros` (`subcategory` TEXT NOT NULL, `imagePath` TEXT, " +
                "`description` TEXT NOT NULL DEFAULT '', `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`subcategory`))"

        /** 3 → 4: personagens das Histórias (1.9.0). */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE articles ADD COLUMN characters TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun create(context: Context): WikiDatabase =
            Room.databaseBuilder(context, WikiDatabase::class.java, "paulinwiki.db").addMigrations(*MIGRATIONS).build()
    }
}
