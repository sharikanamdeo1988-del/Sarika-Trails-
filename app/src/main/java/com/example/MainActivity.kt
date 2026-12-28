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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.ViewInAr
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.DrapeArViewModel
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.screens.ArMirrorScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.TryOnStudioScreen
import com.example.ui.screens.WardrobeScreen
import com.example.ui.screens.WardrobeTab
import com.example.ui.theme.DrapeArTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val ROUTE_DISCOVER = "discover"
private const val ROUTE_MIRROR = "mirror"
private const val ROUTE_STUDIO = "studio"
private const val ROUTE_WARDROBE = "wardrobe"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestination(ROUTE_DISCOVER, R.string.nav_discover, Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    NavDestination(ROUTE_MIRROR, R.string.nav_mirror, Icons.Rounded.ViewInAr, Icons.Outlined.ViewInAr, "nav_mirror"),
    NavDestination(ROUTE_STUDIO, R.string.nav_studio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_studio"),
    NavDestination(ROUTE_WARDROBE, R.string.nav_wardrobe, Icons.Rounded.Checkroom, Icons.Outlined.Checkroom, "nav_wardrobe")
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge layout
        enableEdgeToEdge()

        setContent {
            DrapeArTheme {
                AppContent(application = application)
            }
        }
    }
}

@Composable
private fun AppContent(application: android.app.Application) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* stay on AuthScreen */ }
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: DrapeArViewModel = viewModel(
                key = uid,
                factory = DrapeArViewModel.provideFactory(application = application, userId = uid)
            )
            DrapeArApp(
                viewModel = viewModel,
                userDisplayName = user.displayName,
                userEmail = user.email,
                userPhoneNumber = user.phoneNumber,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun DrapeArApp(
    viewModel: DrapeArViewModel,
    userDisplayName: String?,
    userEmail: String?,
    userPhoneNumber: String?,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DISCOVER
    val snackbarHostState = remember { SnackbarHostState() }

    val garments by viewModel.allGarments.collectAsStateWithLifecycle()
    val userGarments by viewModel.userGarments.collectAsStateWithLifecycle()
    val savedLooks by viewModel.savedLooks.collectAsStateWithLifecycle()
    val bodyProfile by viewModel.bodyProfile.collectAsStateWithLifecycle()
    val mirrorGarment by viewModel.mirrorGarment.collectAsStateWithLifecycle()
    val studioSelection by viewModel.studioSelection.collectAsStateWithLifecycle()
    val tryOnState by viewModel.tryOnState.collectAsStateWithLifecycle()
    val fitAnalysisState by viewModel.fitAnalysisState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var initialWardrobeTab by remember { mutableStateOf(WardrobeTab.LOOKS) }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToastMessage()
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(ROUTE_DISCOVER) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 0.dp
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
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
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DISCOVER,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DISCOVER) {
                        DiscoverScreen(
                            garments = garments,
                            savedLooksCount = savedLooks.size,
                            bodyProfile = bodyProfile,
                            onOpenMirror = { garment ->
                                garment?.let(viewModel::selectMirrorGarment)
                                navigateTo(ROUTE_MIRROR)
                            },
                            onOpenStudio = { garment ->
                                garment?.let { viewModel.preloadGarmentIntoStudio(it) }
                                navigateTo(ROUTE_STUDIO)
                            },
                            onAddGarmentClicked = {
                                initialWardrobeTab = WardrobeTab.CLOSET
                                navigateTo(ROUTE_WARDROBE)
                            },
                            onOpenSizing = {
                                initialWardrobeTab = WardrobeTab.SIZING
                                navigateTo(ROUTE_WARDROBE)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    composable(ROUTE_MIRROR) {
                        ArMirrorScreen(
                            garments = garments,
                            selectedGarment = mirrorGarment ?: garments.firstOrNull(),
                            bodyProfile = bodyProfile,
                            onSelectGarment = viewModel::selectMirrorGarment,
                            onCaptureToTryOn = { capturedBitmap, garment ->
                                viewModel.setPersonPhotoFromCamera(capturedBitmap)
                                garment?.let { viewModel.preloadGarmentIntoStudio(it, announce = false) }
                                navigateTo(ROUTE_STUDIO)
                            }
                        )
                    }

                    composable(ROUTE_STUDIO) {
                        TryOnStudioScreen(
                            selection = studioSelection,
                            garments = garments,
                            tryOnState = tryOnState,
                            fitAnalysisState = fitAnalysisState,
                            onPickPersonUri = viewModel::setPersonPhotoFromUri,
                            onUseSampleModel = viewModel::loadSampleModelPhoto,
                            onPickGarmentUri = viewModel::setGarmentPhotoFromUri,
                            onSelectCatalogGarment = { viewModel.preloadGarmentIntoStudio(it, announce = false) },
                            onSetFitStyle = viewModel::setFitStyle,
                            onSetLightingMode = viewModel::setLightingMode,
                            onSetSizeCode = viewModel::setSelectedSizeCode,
                            onGenerateTryOn = viewModel::generateRealisticTryOn,
                            onAnalyzeFit = viewModel::analyzeFitAndSizing,
                            onSaveLook = viewModel::saveCurrentTryOnLook,
                            onShareResult = viewModel::shareCurrentResult
                        )
                    }

                    composable(ROUTE_WARDROBE) {
                        WardrobeScreen(
                            initialTab = initialWardrobeTab,
                            savedLooks = savedLooks,
                            userGarments = userGarments,
                            bodyProfile = bodyProfile,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            userPhoneNumber = userPhoneNumber,
                            onSignOut = onSignOut,
                            onAddGarment = viewModel::addUserGarment,
                            onDeleteGarment = viewModel::deleteUserGarment,
                            onTryInAr = { garment ->
                                viewModel.selectMirrorGarment(garment)
                                navigateTo(ROUTE_MIRROR)
                            },
                            onTryInStudio = { garment ->
                                viewModel.preloadGarmentIntoStudio(garment)
                                navigateTo(ROUTE_STUDIO)
                            },
                            onShareLook = viewModel::shareSavedLook,
                            onDeleteLook = viewModel::deleteSavedLook,
                            onSaveBodyProfile = viewModel::updateBodyProfile
                        )
                    }
                }
            }
        }
    }
}
