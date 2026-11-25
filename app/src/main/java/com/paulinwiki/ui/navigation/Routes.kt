package com.paulinwiki.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

/** `category` e `sub` são nomes de enum (Category / Subcategory). */
@Serializable data class CategoryRoute(val category: String, val sub: String? = null, val genre: String? = null)

@Serializable data class ArticleRoute(val id: Long)

/** id 0 = nova página (então `category`/`sub` dizem onde criar). */
@Serializable data class EditRoute(val id: Long = 0, val category: String = "", val sub: String? = null, val owner: Boolean = false)

@Serializable data object SearchRoute

@Serializable data object SettingsRoute
