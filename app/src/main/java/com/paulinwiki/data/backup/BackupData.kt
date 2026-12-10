package com.paulinwiki.data.backup

import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.ArticleLink
import com.paulinwiki.data.db.ArticleSubcategory
import com.paulinwiki.data.db.GalleryImage
import com.paulinwiki.data.db.GroupIntro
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
    /** Desde a 1.7.0; backups antigos não têm (lista vazia). */
    val groupIntros: List<GroupIntro> = emptyList(),
)

data class BackupInfo(
    val articles: Int,
    val images: Int,
    val exportedAt: Long,
    /** Arquivo só com o data.json (sem fotos dentro). */
    val onlyData: Boolean = false,
    /** Fotos que os dados usam e que não estão neste aparelho. */
    val missingImages: Int = 0,
)

class BackupException(message: String) : Exception(message)

fun backupFileName(date: LocalDate): String = "paulinwiki-backup-$date.zip"
