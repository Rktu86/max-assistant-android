package com.max.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.max.assistant.ui.MaxViewModel
import com.max.assistant.ui.screens.CharacterCustomizationScreen
import com.max.assistant.ui.screens.CharacterUploadScreen
import com.max.assistant.ui.screens.ConversationScreen
import com.max.assistant.ui.screens.DeviceControlsScreen
import com.max.assistant.ui.screens.HomeDashboardScreen
import com.max.assistant.ui.screens.Live2DLibraryScreen
import com.max.assistant.ui.screens.PrivacySettingsScreen
import com.max.assistant.ui.screens.ScreenVisionScreen
import com.max.assistant.ui.screens.SecurityGuardScreen
import com.max.assistant.ui.screens.WhatsAppAssistantScreen
import com.max.assistant.ui.theme.MaxColors
import com.max.assistant.ui.theme.MaxTheme

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaxTheme {
                val maxViewModel: MaxViewModel = viewModel()
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                val statusMessage by maxViewModel.statusMessage.collectAsStateWithLifecycle()

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) maxViewModel.startVoiceCapture()
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(statusMessage) {
                    val msg = statusMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    maxViewModel.clearStatusMessage()
                }

                val requestMicAndListen = {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        maxViewModel.startVoiceCapture()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                val tabs = remember {
                    listOf(
                        BottomTab("home", "Home", Icons.Rounded.Home),
                        BottomTab("chat", "Chat", Icons.Rounded.Chat),
                        BottomTab("customize", "Avatar", Icons.Rounded.AutoAwesome),
                        BottomTab("controls", "Controls", Icons.Rounded.Tune),
                        BottomTab("security", "Guard", Icons.Rounded.Security)
                    )
                }

                val currentRoute by navController.currentBackStackEntryAsState()
                val activeRoute = currentRoute?.destination?.route ?: "home"

                Scaffold(
                    containerColor = MaxColors.DeepSpace,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(containerColor = MaxColors.SurfaceDark) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = activeRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaxColors.PurpleSoft,
                                        selectedTextColor = MaxColors.PurpleSoft,
                                        unselectedIconColor = MaxColors.TextSecondary,
                                        unselectedTextColor = MaxColors.TextSecondary,
                                        indicatorColor = MaxColors.SurfaceElevated
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("home") {
                            HomeDashboardScreen(
                                viewModel = maxViewModel,
                                onNavigate = { navController.navigate(it) },
                                onRequestMicAndListen = requestMicAndListen
                            )
                        }
                        composable("chat") {
                            ConversationScreen(
                                viewModel = maxViewModel,
                                onRequestMicAndListen = requestMicAndListen
                            )
                        }
                        composable("customize") {
                            CharacterCustomizationScreen(
                                viewModel = maxViewModel,
                                onNavigate = { navController.navigate(it) }
                            )
                        }
                        composable("upload") {
                            CharacterUploadScreen(
                                viewModel = maxViewModel,
                                onNavigate = { navController.navigate(it) }
                            )
                        }
                        composable("library") {
                            Live2DLibraryScreen(viewModel = maxViewModel)
                        }
                        composable("whatsapp") {
                            WhatsAppAssistantScreen(viewModel = maxViewModel)
                        }
                        composable("security") {
                            SecurityGuardScreen(viewModel = maxViewModel)
                        }
                        composable("vision") {
                            ScreenVisionScreen(viewModel = maxViewModel)
                        }
                        composable("controls") {
                            DeviceControlsScreen(viewModel = maxViewModel)
                        }
                        composable("privacy") {
                            PrivacySettingsScreen(viewModel = maxViewModel)
                        }
                    }
                }
            }
        }
    }
}
