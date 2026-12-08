package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.DesignRepository
import com.example.data.MarketplaceRepository
import com.example.ui.MainNavTab
import com.example.ui.StudioScreen
import com.example.ui.StudioViewModel
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.StudioHomeScreen
import com.example.ui.theme.CrownCultureTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CrownCultureTheme {
                CrownCultureApp()
            }
        }
    }
}

@Composable
fun CrownCultureApp() {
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
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedStudioRoot(
                currentUserId = uid,
                userDisplayName = user.displayName ?: user.email,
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
private fun AuthenticatedStudioRoot(
    currentUserId: String,
    userDisplayName: String?,
    onSignOut: () -> Unit
) {
    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudioViewModel(
                    repository = DesignRepository(db),
                    marketplaceRepository = MarketplaceRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val designsState by viewModel.designsState.collectAsStateWithLifecycle()
    val marketplaceTemplatesState by viewModel.marketplaceTemplatesState.collectAsStateWithLifecycle()
    val savedTemplatesState by viewModel.savedTemplatesState.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val mainNavTab by viewModel.mainNavTab.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (currentScreen) {
        StudioScreen.Home -> {
            BackHandler(enabled = mainNavTab == MainNavTab.MARKETPLACE) {
                viewModel.selectMainTab(MainNavTab.STUDIO)
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        NavigationBarItem(
                            selected = mainNavTab == MainNavTab.STUDIO,
                            onClick = { viewModel.selectMainTab(MainNavTab.STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.DesignServices,
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_studio_tab")
                        )
                        NavigationBarItem(
                            selected = mainNavTab == MainNavTab.MARKETPLACE,
                            onClick = { viewModel.selectMainTab(MainNavTab.MARKETPLACE) },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = stringResource(R.string.nav_marketplace)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_marketplace)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("nav_marketplace_tab")
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (mainNavTab) {
                        MainNavTab.STUDIO -> {
                            StudioHomeScreen(
                                userDisplayName = userDisplayName,
                                designsState = designsState,
                                selectedFilter = selectedFilter,
                                onSelectFilter = viewModel::setHomeFilter,
                                onCreateBlank = viewModel::startNewDesign,
                                onSelectPreset = viewModel::startFromPreset,
                                onOpenDesign = viewModel::openSavedDesign,
                                onDuplicateDesign = viewModel::duplicateSavedDesign,
                                onDeleteDesign = viewModel::deleteSavedDesign,
                                onPublishDesign = viewModel::publishToMarketplace,
                                onSignOut = onSignOut
                            )
                        }

                        MainNavTab.MARKETPLACE -> {
                            MarketplaceScreen(
                                currentUserId = currentUserId,
                                marketplaceState = marketplaceTemplatesState,
                                savedTemplatesState = savedTemplatesState,
                                onSaveTemplate = viewModel::saveMarketplaceTemplate,
                                onUnsaveTemplate = viewModel::unsaveMarketplaceTemplate,
                                onUseMarketplaceTemplate = viewModel::useMarketplaceTemplate,
                                onUseSavedTemplate = viewModel::useSavedTemplate,
                                onDeletePublishedTemplate = viewModel::deletePublishedTemplate
                            )
                        }
                    }
                }
            }
        }

        StudioScreen.Editor -> {
            val session = editorState
            if (session != null) {
                EditorScreen(
                    session = session,
                    defaultCreatorName = userDisplayName ?: "Studio Creator",
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onRequestExit = viewModel::exitEditorToHome
                )
            } else {
                LaunchedEffect(Unit) { viewModel.exitEditorToHome() }
            }
        }
    }
}
