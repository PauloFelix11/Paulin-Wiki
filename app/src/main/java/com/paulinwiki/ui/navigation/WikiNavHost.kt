package com.paulinwiki.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable

@Composable
fun WikiNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> { Placeholder("Início") }
        composable<CategoryRoute> { Placeholder("Categoria") }
        composable<ArticleRoute> { Placeholder("Artigo") }
        composable<EditRoute> { Placeholder("Edição") }
        composable<SearchRoute> { Placeholder("Busca") }
        composable<SettingsRoute> { Placeholder("Configurações") }
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text) }
}
