package com.pes.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pes.app.navigation.PESRoutes
import com.pes.designsystem.theme.PESColors
import com.pes.feature.chat.ChatScreen
import com.pes.feature.chat.ChatViewModel
import com.pes.feature.chat.MemoryContextProvider
import com.pes.core.memory.EncryptedMemoryStore
import com.pes.feature.chat.HttpMemoryCandidateExtractor
import com.pes.feature.chat.HttpChatBackendClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pes.app.auth.OidcSessionManager
import com.pes.feature.home.HomeScreen
import com.pes.feature.home.HomeViewModel
import com.pes.feature.life.LifeScreen
import com.pes.feature.life.ProgressScreen
import com.pes.feature.life.data.HttpLifeRepository
import com.pes.feature.profile.ProfileScreen
import com.pes.feature.profile.ProfileViewModel
import com.pes.feature.profile.data.ProfileRepository
import com.pes.feature.settings.SettingsScreen
import com.pes.feature.settings.SettingsViewModel
import com.pes.feature.settings.data.SettingsRepository

@Composable
fun PESNavHost(
    settingsRepository: SettingsRepository,
    profileRepository: ProfileRepository,
    authManager: OidcSessionManager,
    navController: NavHostController = rememberNavController()
) {
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(settingsRepository))
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val profileViewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(profileRepository))
    val profileState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val memoryStorageKey by authManager.memoryStorageKey.collectAsStateWithLifecycle()
    val memoryStore = androidx.compose.runtime.remember(appContext, memoryStorageKey) {
        memoryStorageKey?.let { key ->
            EncryptedMemoryStore(
                context = appContext,
                keyAlias = "pes.memory.$key.aes",
                fileName = "pes_memory_$key.enc"
            )
        }
    }
    // The existing ChatViewModel can outlive an account switch; read the latest account store.
    val latestMemoryStore = androidx.compose.runtime.rememberUpdatedState(memoryStore)
    var memoryContextEnabled by androidx.compose.runtime.remember(memoryStorageKey) { androidx.compose.runtime.mutableStateOf(false) }
    val latestMemoryContextEnabled = androidx.compose.runtime.rememberUpdatedState(memoryContextEnabled)
    val memoryExtractor = androidx.compose.runtime.remember {
        HttpMemoryCandidateExtractor(com.pes.app.BuildConfig.PES_BACKEND_BASE_URL, authManager.tokenProvider, com.pes.app.BuildConfig.PES_ALLOW_HTTP_DEV)
    }
    val chatBackend = androidx.compose.runtime.remember {
        HttpChatBackendClient(
            baseUrl = com.pes.app.BuildConfig.PES_BACKEND_BASE_URL,
            tokenProvider = authManager.tokenProvider,
            allowLocalHttp = com.pes.app.BuildConfig.PES_ALLOW_HTTP_DEV
        )
    }
    val chatViewModel: ChatViewModel = viewModel(factory = ChatViewModel.factory(
        chatBackend,
        MemoryContextProvider { query ->
            withContext(Dispatchers.IO) {
                if (latestMemoryContextEnabled.value) latestMemoryStore.value?.search(query)?.map { it.content } ?: emptyList()
                else emptyList()
            }
        }
    ))
    val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val authSignedIn by authManager.signedIn.collectAsStateWithLifecycle()
    val lifeRepository = androidx.compose.runtime.remember(authManager) {
        com.pes.app.BuildConfig.PES_BACKEND_BASE_URL.takeIf { it.isNotBlank() }?.let { baseUrl ->
            HttpLifeRepository(
                baseUrl = baseUrl,
                tokenProvider = { authManager.tokenProvider.getAccessToken() },
                allowLocalHttp = com.pes.app.BuildConfig.PES_ALLOW_HTTP_DEV
            )
        }
    }
    LaunchedEffect(authSignedIn, memoryStorageKey) {
        if (authSignedIn && !memoryStorageKey.isNullOrBlank()) {
            chatViewModel.bindAccount(memoryStorageKey!!)
            chatViewModel.loadHistory()
        } else if (!authSignedIn) {
            chatViewModel.forgetConversationLocally()
        }
    }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: PESRoutes.HOME

    Scaffold(
        containerColor = PESColors.MidnightNavy,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in PESRoutes.topLevel) {
                NavigationBar(containerColor = PESColors.Surface) {
                    val items = listOf(
                        Triple(PESRoutes.HOME, "خانه", Icons.Filled.Home),
                        Triple(PESRoutes.CHAT, "گفت‌وگو", Icons.Filled.Send),
                        Triple(PESRoutes.LIFE, "زندگی", Icons.Filled.CheckCircle),
                        Triple(PESRoutes.PROGRESS, "پیشرفت", Icons.Filled.Info)
                    )
                    items.forEach { (route, label, icon) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = { if (currentRoute != route) navController.navigate(route) { launchSingleTop = true; popUpTo(PESRoutes.HOME) { saveState = true }; restoreState = true } },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = PESColors.SoftTeal, selectedTextColor = PESColors.SoftTeal, indicatorColor = PESColors.SurfaceElevated, unselectedIconColor = PESColors.TextMuted, unselectedTextColor = PESColors.TextMuted)
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(navController = navController, startDestination = PESRoutes.HOME, modifier = Modifier.padding(padding)) {
            composable(PESRoutes.HOME) {
                val homeViewModel: HomeViewModel = viewModel()
                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(homeState, settingsState.usePersianDigits,
                    onOpenSettings = { navController.navigate(PESRoutes.SETTINGS) },
                    onOpenChat = { navController.navigate(PESRoutes.CHAT) },
                    onOpenLife = { navController.navigate(PESRoutes.LIFE) },
                    onOpenProfile = { navController.navigate(PESRoutes.PROFILE) })
            }
            composable(PESRoutes.CHAT) {
                val signedIn by authManager.signedIn.collectAsStateWithLifecycle()
                val authError by authManager.error.collectAsStateWithLifecycle()
                ChatScreen(chatState, chatViewModel::updateDraft, chatViewModel::sendMessage, chatViewModel::clearConversation, chatViewModel::cancelRequest, chatViewModel::retryLastMessage, { navController.popBackStack() }, signedIn, authError, { authManager.login(false) }, { authManager.login(true) }, { authManager.logout(); chatViewModel.forgetConversationLocally() }, chatState.mode, chatViewModel::setMode, { navController.navigate(PESRoutes.MEMORY) })
            }
            composable(PESRoutes.MEMORY) {
                if (memoryStore == null) {
                    androidx.compose.material3.Text("برای دسترسی به حافظه، ابتدا با حساب خود وارد شو.")
                } else {
                    MemoryScreen(
                        store = memoryStore,
                        extractor = memoryExtractor,
                        conversationId = chatState.conversationId,
                        // The backend selects persisted message IDs; in-flight UI IDs are client-local.
                        sourceMessageIds = emptyList(),
                        memoryContextEnabled = memoryContextEnabled,
                        onMemoryContextEnabledChange = { memoryContextEnabled = it },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            composable(PESRoutes.LIFE) { LifeScreen(lifeRepository, authSignedIn) { authManager.login(false) } }
            composable(PESRoutes.PROGRESS) { ProgressScreen(lifeRepository, authSignedIn) }
            composable(PESRoutes.PROFILE) {
                ProfileScreen(profileState, profileViewModel::updateName, profileViewModel::updateAbout, profileViewModel::save, { navController.popBackStack() })
            }
            composable(PESRoutes.SETTINGS) {
                SettingsScreen(settingsState, settingsViewModel::setPersianDigits, { navController.popBackStack() })
            }
        }
    }
}
