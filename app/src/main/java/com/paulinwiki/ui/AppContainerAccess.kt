package com.paulinwiki.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.paulinwiki.AppContainer
import com.paulinwiki.PaulinWikiApp
import com.paulinwiki.domain.ArticleSummary

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as PaulinWikiApp).container

/** "Pessoas › IFTM · UFU" */
fun ArticleSummary.breadcrumb(): String =
    if (subcategories.isEmpty()) category.label
    else "${category.label} › ${subcategories.joinToString(" · ") { it.label }}"
