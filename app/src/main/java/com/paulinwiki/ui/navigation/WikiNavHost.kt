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
import com.paulinwiki.domain.Category
import com.paulinwiki.ui.home.HomeRouteScreen

@Composable
fun WikiNavHost(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController, startDestination = HomeRoute, modifier = modifier) {
        composable<HomeRoute> {
            HomeRouteScreen(
                onOpenArticle = { navController.navigate(ArticleRoute(it)) },
                onOpenCategory = { c, sub -> navController.navigate(CategoryRoute(c.name, sub?.name)) },
                onCreate = { navController.navigate(EditRoute(category = Category.PESSOA.name)) },
            )
        }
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
