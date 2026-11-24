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
import androidx.navigation.toRoute
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.list.CategoryListRouteScreen
import com.paulinwiki.ui.article.ArticleRouteScreen
import com.paulinwiki.ui.edit.CoverSearchSheet
import com.paulinwiki.ui.edit.EditRouteScreen
import com.paulinwiki.ui.home.HomeRouteScreen
import com.paulinwiki.ui.search.SearchRouteScreen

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
        composable<CategoryRoute> { entry ->
            val route = entry.toRoute<CategoryRoute>()
            CategoryListRouteScreen(
                category = Category.valueOf(route.category),
                initialSub = route.sub?.let(Subcategory::valueOf),
                onOpen = { navController.navigate(ArticleRoute(it)) },
                onCreate = { c, sub -> navController.navigate(EditRoute(category = c.name, sub = sub?.name)) },
            )
        }
        composable<ArticleRoute> { entry ->
            ArticleRouteScreen(
                id = entry.toRoute<ArticleRoute>().id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(EditRoute(id = it)) },
                onOpenArticle = { navController.navigate(ArticleRoute(it)) },
                onOpenCategory = { c, sub -> navController.navigate(CategoryRoute(c.name, sub?.name)) },
            )
        }
        composable<EditRoute> { entry ->
            val route = entry.toRoute<EditRoute>()
            EditRouteScreen(
                id = route.id,
                category = route.category.takeIf { it.isNotEmpty() }?.let(Category::valueOf),
                initialSub = route.sub?.let(Subcategory::valueOf),
                onCancel = { navController.popBackStack() },
                onSaved = { id, isNew ->
                    if (isNew) {
                        navController.navigate(ArticleRoute(id)) { popUpTo<EditRoute> { inclusive = true } }
                    } else {
                        navController.popBackStack()
                    }
                },
                coverSheet = { vm, dismiss -> CoverSearchSheet(vm, dismiss) },
            )
        }
        composable<SearchRoute> {
            SearchRouteScreen(onBack = { navController.popBackStack() }, onOpen = { navController.navigate(ArticleRoute(it)) })
        }
        composable<SettingsRoute> { Placeholder("Configurações") }
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text) }
}
