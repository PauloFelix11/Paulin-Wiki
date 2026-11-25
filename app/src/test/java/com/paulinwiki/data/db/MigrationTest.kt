package com.paulinwiki.data.db

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Um banco da versão 1 (como o app 1.0 a 1.4 criava) abre na versão nova sem perder nada. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private val v1Tables = listOf(
        "CREATE TABLE IF NOT EXISTS `articles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `imagePath` TEXT, `description` TEXT NOT NULL, `feelings` TEXT NOT NULL, `trivia` TEXT NOT NULL, `googlePhotosUrl` TEXT, `fullName` TEXT NOT NULL, `nicknames` TEXT NOT NULL, `birthday` TEXT NOT NULL, `hometown` TEXT NOT NULL, `occupation` TEXT NOT NULL, `relationship` TEXT NOT NULL, `firstAppearance` TEXT NOT NULL, `parentId` INTEGER, `address` TEXT NOT NULL, `firstVisit` TEXT NOT NULL, `originalTitle` TEXT NOT NULL, `year` TEXT NOT NULL, `genre` TEXT NOT NULL, `creator` TEXT NOT NULL, `platform` TEXT NOT NULL, `status` TEXT, `consumedAt` TEXT NOT NULL, `ratingTenths` INTEGER, `favorites` TEXT NOT NULL, `favoriteMoment` TEXT NOT NULL, `tmdbId` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`parentId`) REFERENCES `articles`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL DEFERRABLE INITIALLY DEFERRED)",
        "CREATE TABLE IF NOT EXISTS `article_subcategories` (`articleId` INTEGER NOT NULL, `subcategory` TEXT NOT NULL, PRIMARY KEY(`articleId`, `subcategory`), FOREIGN KEY(`articleId`) REFERENCES `articles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED)",
        "CREATE TABLE IF NOT EXISTS `gallery_images` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `articleId` INTEGER NOT NULL, `path` TEXT NOT NULL, `position` INTEGER NOT NULL, FOREIGN KEY(`articleId`) REFERENCES `articles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED)",
        "CREATE TABLE IF NOT EXISTS `article_links` (`fromId` INTEGER NOT NULL, `toId` INTEGER NOT NULL, `kind` TEXT NOT NULL, PRIMARY KEY(`fromId`, `toId`, `kind`), FOREIGN KEY(`fromId`) REFERENCES `articles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED, FOREIGN KEY(`toId`) REFERENCES `articles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE DEFERRABLE INITIALLY DEFERRED)",
        "CREATE INDEX IF NOT EXISTS `index_articles_category` ON `articles` (`category`)",
        "CREATE INDEX IF NOT EXISTS `index_articles_parentId` ON `articles` (`parentId`)",
        "CREATE INDEX IF NOT EXISTS `index_gallery_images_articleId` ON `gallery_images` (`articleId`)",
        "CREATE INDEX IF NOT EXISTS `index_article_links_toId` ON `article_links` (`toId`)",
    )

    @Test fun v1ToLatest_keepsData_andAddsNewColumnsAndTables() = runTest {
        val name = "migration-test.db"
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    v1Tables.forEach(db::execSQL)
                    db.execSQL(
                        "INSERT INTO articles (id, category, title, description, feelings, trivia, fullName, nicknames, birthday, " +
                            "hometown, occupation, relationship, firstAppearance, address, firstVisit, originalTitle, year, genre, " +
                            "creator, platform, consumedAt, favorites, favoriteMoment, createdAt, updatedAt) VALUES " +
                            "(1, 'PESSOA', 'Ana', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', '', 1, 1)",
                    )
                    db.execSQL("INSERT INTO gallery_images (articleId, path, position) VALUES (1, 'images/a.jpg', 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build(),
        )
        helper.writableDatabase.close()
        helper.close()

        val db = Room.databaseBuilder(context, WikiDatabase::class.java, name)
            .addMigrations(*WikiDatabase.MIGRATIONS).allowMainThreadQueries().build()
        val full = db.articles().getFull(1)!!
        assertEquals("Ana", full.article.title)
        assertEquals(listOf("images/a.jpg" to ""), full.orderedGallery.map { it.path to it.caption })
        // 2 → 3: sem favorito, não é a página de Paulo, sem extras, e a tabela dos grupos existe.
        assertEquals(false, full.article.favorite)
        assertEquals(false, full.article.isOwner)
        assertEquals(emptyMap<String, String>(), full.article.extras)
        assertEquals(emptyList<GroupIntro>(), db.articles().allGroupIntros())
        // 3 → 4: personagens das histórias.
        assertEquals(emptyList<StoryCharacter>(), full.article.characters)
        db.close()
    }
}
