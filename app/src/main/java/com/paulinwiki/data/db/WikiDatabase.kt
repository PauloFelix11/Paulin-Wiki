package com.paulinwiki.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Article::class, ArticleSubcategory::class, GalleryImage::class, ArticleLink::class],
    version = 1,
    exportSchema = false,
)
abstract class WikiDatabase : RoomDatabase() {
    abstract fun articles(): ArticleDao

    companion object {
        fun create(context: Context): WikiDatabase =
            Room.databaseBuilder(context, WikiDatabase::class.java, "paulinwiki.db").build()
    }
}
