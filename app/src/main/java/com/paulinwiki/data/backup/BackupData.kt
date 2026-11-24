package com.paulinwiki.data.backup

import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.ArticleLink
import com.paulinwiki.data.db.ArticleSubcategory
import com.paulinwiki.data.db.GalleryImage
import java.time.LocalDate
import kotlinx.serialization.Serializable

const val BACKUP_VERSION = 1

@Serializable
data class BackupData(
    val version: Int = BACKUP_VERSION,
    val exportedAt: Long,
    val articles: List<Article>,
    val subcategories: List<ArticleSubcategory>,
    val gallery: List<GalleryImage>,
    val links: List<ArticleLink>,
)

data class BackupInfo(val articles: Int, val images: Int, val exportedAt: Long)

class BackupException(message: String) : Exception(message)

fun backupFileName(date: LocalDate): String = "paulinwiki-backup-$date.zip"
