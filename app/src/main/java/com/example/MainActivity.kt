package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.alter.data.remote.AlterCloudRepository
import com.example.alter.ui.screens.AuthScreen
import com.example.alter.ui.screens.BuildingEditorScreen
import com.example.alter.ui.screens.CardsInventoryScreen
import com.example.alter.ui.screens.CreatorStudioAndApiScreen
import com.example.alter.ui.screens.MainMenuScreen
import com.example.alter.ui.screens.ModerationScreen
import com.example.alter.ui.screens.NotesAndDiscoveriesScreen
import com.example.alter.ui.screens.ProfileAndSettingsScreen
import com.example.alter.ui.screens.SocialAndProposalsScreen
import com.example.alter.ui.screens.SubscriptionsScreen
import com.example.alter.ui.screens.WhatIfLabScreen
import com.example.alter.ui.screens.WorldMapScreen
import com.example.alter.ui.screens.WorldSelectionScreen
import com.example.alter.ui.theme.AlterTheme
import com.example.alter.ui.world3d.PlayWorldScreen
import com.example.alter.viewmodel.AlterViewModel
import com.example.alter.viewmodel.AppDestination
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var deepLinkWorldId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkWorldId = parseWorldDeepLink(intent)
        setContent {
            AlterTheme {
                AlterAuthGateApp(initialDeepLinkWorldId = deepLinkWorldId)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkWorldId = parseWorldDeepLink(intent)
    }

    private fun parseWorldDeepLink(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme == "alter" && data.host == "world") {
            return data.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
        }
        return null
    }
}

@Composable
fun AlterAuthGateApp(initialDeepLinkWorldId: String? = null) {
    val context = LocalContext.current
    val firebaseAvailable = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)
    }

    var currentUser by remember(context) {
        mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull())
    }
    val guestPrefs = remember(context) {
        context.getSharedPreferences("alter_auth_preferences", android.content.Context.MODE_PRIVATE)
    }
    var guestMode by remember(context, firebaseAvailable) {
        mutableStateOf(
            guestPrefs.getBoolean("guest_mode", false) &&
                runCatching { Firebase.auth.currentUser == null }.getOrDefault(true)
        )
    }

    DisposableEffect(firebaseAvailable) {
        if (!firebaseAvailable) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    guestMode = false
                    guestPrefs.edit().putBoolean("guest_mode", false).apply()
                }
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val activeUser = currentUser
    if (activeUser != null) {
        val uid = activeUser.uid
        val app = context.applicationContext as Application
        key(uid) {
            val vm: AlterViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        AlterViewModel(
                            application = app,
                            boundUserId = uid,
                            boundEmail = activeUser.email.orEmpty(),
                            boundUsername = activeUser.displayName.orEmpty(),
                            cloudRepo = AlterCloudRepository(app)
                        )
                    }
                }
            )
            AlterRootApp(initialDeepLinkWorldId = initialDeepLinkWorldId, vm = vm)
        }
    } else if (guestMode) {
        val app = context.applicationContext as Application
        key("local-guest") {
            val vm: AlterViewModel = viewModel(
                key = "local-guest",
                factory = viewModelFactory {
                    initializer {
                        AlterViewModel(
                            application = app,
                            boundUserId = null,
                            boundEmail = "",
                            boundUsername = "Guest",
                            cloudRepo = null
                        )
                    }
                }
            )
            AlterRootApp(
                initialDeepLinkWorldId = initialDeepLinkWorldId,
                vm = vm,
                onRequestSignIn = {
                    guestPrefs.edit().putBoolean("guest_mode", false).apply()
                    guestMode = false
                }
            )
        }
    } else {
        AuthScreen(
            googleSignInEnabled = firebaseAvailable,
            onAuthSuccess = {
                val signedIn = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (signedIn != null) {
                    currentUser = signedIn
                    guestMode = false
                    guestPrefs.edit().putBoolean("guest_mode", false).apply()
                }
            },
            onContinueAsGuest = {
                guestPrefs.edit().putBoolean("guest_mode", true).apply()
                guestMode = true
            }
        )
    }
}

@Composable
fun AlterRootApp(
    initialDeepLinkWorldId: String? = null,
    vm: AlterViewModel = viewModel(),
    onRequestSignIn: () -> Unit = {}
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, vm) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                vm.saveStateOnBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(initialDeepLinkWorldId) {
        if (initialDeepLinkWorldId != null) {
            state.worlds.firstOrNull { it.id == initialDeepLinkWorldId }?.let {
                vm.switchWorld(it)
                vm.navigate(AppDestination.PLAY_WORLD)
            }
        }
    }

    when (state.currentScreen) {
        AppDestination.MAIN_MENU -> MainMenuScreen(state, vm, onRequestSignIn)
        AppDestination.PLAY_WORLD -> PlayWorldScreen(state, vm)
        AppDestination.WORLD_SELECT -> WorldSelectionScreen(state, vm)
        AppDestination.CARD_INVENTORY -> CardsInventoryScreen(state, vm)
        AppDestination.WORLD_MAP -> WorldMapScreen(state, vm)
        AppDestination.BUILDING_EDITOR -> BuildingEditorScreen(state, vm)
        AppDestination.WHAT_IF_LAB -> WhatIfLabScreen(state, vm)
        AppDestination.NOTES_DISCOVERIES -> NotesAndDiscoveriesScreen(state, vm)
        AppDestination.SOCIAL_HUB -> SocialAndProposalsScreen(state, vm)
        AppDestination.PLAYER_PROFILE -> ProfileAndSettingsScreen(state, vm, isProfileMode = true)
        AppDestination.CREATOR_STUDIO, AppDestination.API_SETTINGS -> CreatorStudioAndApiScreen(state, vm)
        AppDestination.SUBSCRIPTIONS -> SubscriptionsScreen(state, vm)
        AppDestination.MODERATION -> ModerationScreen(state, vm)
        AppDestination.SETTINGS -> ProfileAndSettingsScreen(state, vm, isProfileMode = false)
    }
}
