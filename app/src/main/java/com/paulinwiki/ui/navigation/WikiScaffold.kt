package com.paulinwiki.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.paulinwiki.domain.Category
import com.paulinwiki.ui.components.HomeIcon
import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.theme.NeonGlow
import com.paulinwiki.ui.theme.WikiColors
import com.paulinwiki.ui.theme.scanlines

/** Abas da barra inferior: null = Início. */
private val tabs: List<Category?> = listOf(null) + Category.entries

/** Logo de fliperama: "PAULIN" branco e "WIKI" verde neon, com brilho de tubo. */
@Composable
fun WikiLogo() {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = WikiColors.white)) { append("PAULIN") }
            withStyle(SpanStyle(color = WikiColors.neon)) { append("WIKI") }
        },
        style = MaterialTheme.typography.titleLarge.copy(shadow = NeonGlow, letterSpacing = 2.sp),
        fontWeight = FontWeight.Black,
        modifier = Modifier.semantics { contentDescription = "PaulinWiki" },
    )
}

fun NavHostController.openTab(category: Category?) {
    val route: Any = if (category == null) HomeRoute else CategoryRoute(category.name)
    navigate(route) {
        popUpTo(HomeRoute) { saveState = false }
        launchSingleTop = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WikiScaffold(navController: NavHostController, openArticle: Long? = null, onArticleOpened: () -> Unit = {}) {
    LaunchedEffect(openArticle) {
        if (openArticle != null) {
            navController.navigate(ArticleRoute(openArticle))
            onArticleOpened()
        }
    }
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val fullScreen = destination?.hasRoute(EditRoute::class) == true || destination?.hasRoute(SearchRoute::class) == true
    var selectedTab by rememberSaveable { mutableStateOf<String?>("HOME") }
    when {
        destination?.hasRoute(HomeRoute::class) == true -> selectedTab = "HOME"
        destination?.hasRoute(CategoryRoute::class) == true -> selectedTab = entry!!.toRoute<CategoryRoute>().category
    }
    var menuOpen by remember { mutableStateOf(false) }
    com.paulinwiki.ui.settings.SyncConflictDialog()

    Scaffold(
        // Telas cheias (edição, busca) têm o próprio Scaffold e cuidam das barras do sistema.
        contentWindowInsets = if (fullScreen) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!fullScreen) Column(Modifier.scanlines()) {
                TopAppBar(
                    title = { WikiLogo() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = WikiColors.white,
                        actionIconContentColor = WikiColors.white,
                    ),
                    actions = {
                        IconButton(onClick = { navController.navigate(SearchRoute) }) {
                            Icon(Icons.Filled.Search, contentDescription = "Buscar")
                        }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Configurações") },
                                onClick = { menuOpen = false; navController.navigate(SettingsRoute) },
                            )
                        }
                    },
                )
                HorizontalDivider(thickness = 1.dp, color = WikiColors.neon)
            }
        },
        bottomBar = {
            if (!fullScreen) Column {
                HorizontalDivider(thickness = 1.dp, color = WikiColors.greenMid)
                NavigationBar(containerColor = WikiColors.black) {
                    tabs.forEach { category ->
                        val key = category?.name ?: "HOME"
                        NavigationBarItem(
                            selected = selectedTab == key,
                            onClick = { navController.openTab(category) },
                            icon = { Icon(category?.icon() ?: HomeIcon, contentDescription = null) },
                            // Seis abas: rótulo menor e numa linha só, para caber em telas estreitas.
                            label = {
                                Text(
                                    category?.label ?: "Início",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        WikiNavHost(navController, Modifier.padding(padding).consumeWindowInsets(padding))
    }
}
