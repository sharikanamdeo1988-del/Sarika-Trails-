package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolDetailScreen
import com.example.ui.theme.FreeAiHubTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.utils.UrlUtils
import dagger.hilt.android.AndroidEntryPoint

private const val ROUTE_HOME = "home"
private const val ROUTE_CATEGORIES = "categories"
private const val ROUTE_BOOKMARKS = "bookmarks"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_DETAIL = "tool_detail/{toolId}"

private data class TopNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopNavItems = listOf(
    TopNavItem(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_home"),
    TopNavItem(ROUTE_CATEGORIES, R.string.nav_categories, Icons.Rounded.Category, Icons.Outlined.Category, "nav_categories"),
    TopNavItem(ROUTE_BOOKMARKS, R.string.nav_bookmarks, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_bookmarks"),
    TopNavItem(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            FreeAiHubTheme(themeMode = state.themeMode) {
                FreeAiHubRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun FreeAiHubRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val showBottomChrome = TopNavItems.any { it.route == currentRoute }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(ROUTE_HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openTool(toolId: String) {
        navController.navigate("tool_detail/$toolId") {
            launchSingleTop = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomChrome && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 0.dp
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showBottomChrome && useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        TopNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            state = state,
                            onSearchChange = viewModel::onSearchQueryChange,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleFreeOnly = viewModel::toggleFreeOnly,
                            onClearFilters = viewModel::clearFilters,
                            onRefresh = viewModel::refreshCatalog,
                            onToggleTheme = viewModel::cycleQuickTheme,
                            onOpenCategoriesTab = { navigateTopLevel(ROUTE_CATEGORIES) },
                            onToolClick = { openTool(it.id) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onShareTool = { tool ->
                                UrlUtils.shareTool(
                                    context,
                                    tool.name,
                                    tool.category,
                                    tool.description,
                                    tool.website
                                )
                            }
                        )
                    }

                    composable(ROUTE_CATEGORIES) {
                        CategoriesScreen(
                            categoryCounts = state.categoryCounts,
                            onSelectCategory = { category ->
                                viewModel.selectCategory(category)
                                navigateTopLevel(ROUTE_HOME)
                            }
                        )
                    }

                    composable(ROUTE_BOOKMARKS) {
                        BookmarksScreen(
                            bookmarkedTools = state.bookmarkedTools,
                            onToolClick = { openTool(it.id) },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onShareTool = { tool ->
                                UrlUtils.shareTool(
                                    context,
                                    tool.name,
                                    tool.category,
                                    tool.description,
                                    tool.website
                                )
                            },
                            onExploreClick = { navigateTopLevel(ROUTE_HOME) }
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onSelectTheme = viewModel::setThemeMode,
                            onSaveRemoteUrl = viewModel::saveRemoteCatalogUrl,
                            onRefreshCatalog = viewModel::refreshCatalog,
                            onRateApp = { UrlUtils.openRateApp(context) },
                            onShareApp = {
                                UrlUtils.shareText(
                                    context = context,
                                    subject = "Free AI Hub",
                                    body = "Check out Free AI Hub — a curated Android directory of the best free AI tools across 10 categories!"
                                )
                            }
                        )
                    }

                    composable(
                        route = ROUTE_DETAIL,
                        arguments = listOf(navArgument("toolId") { type = NavType.StringType })
                    ) { entry ->
                        val toolId = entry.arguments?.getString("toolId").orEmpty()
                        val tool = state.allTools.firstOrNull { it.id == toolId }
                        if (tool != null) {
                            val invalidUrlMsg = stringResource(R.string.msg_invalid_url)
                            val linkCopiedMsg = stringResource(R.string.msg_link_copied)
                            ToolDetailScreen(
                                tool = tool,
                                relatedTools = viewModel.getRelatedTools(tool),
                                onBack = { navController.popBackStack() },
                                onOpenWebsite = {
                                    val opened = UrlUtils.openWebsite(context, it.website)
                                    if (!opened) viewModel.notifyMessage(invalidUrlMsg)
                                },
                                onCopyLink = {
                                    UrlUtils.copyToClipboard(context, it.name, it.website)
                                    viewModel.notifyMessage(linkCopiedMsg)
                                },
                                onShare = {
                                    UrlUtils.shareTool(
                                        context,
                                        it.name,
                                        it.category,
                                        it.description,
                                        it.website
                                    )
                                },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onRelatedToolClick = { openTool(it.id) }
                            )
                        } else {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        }
                    }
                }
            }
        }
    }
}
