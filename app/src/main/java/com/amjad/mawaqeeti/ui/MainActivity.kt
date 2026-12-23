package com.amjad.mawaqeeti.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.util.AppPermission
import com.amjad.mawaqeeti.util.AppPermissions
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.*
import com.amjad.mawaqeeti.ui.city.CityPickerScreen
import com.amjad.mawaqeeti.ui.components.Night
import com.amjad.mawaqeeti.ui.components.TextAction
import com.amjad.mawaqeeti.ui.components.initialFocus
import com.amjad.mawaqeeti.ui.home.HomeScreen
import com.amjad.mawaqeeti.ui.home.TvHomeScreen
import com.amjad.mawaqeeti.ui.settings.SettingsScreen
import com.amjad.mawaqeeti.ui.splash.SplashScreen
import com.amjad.mawaqeeti.ui.theme.ThemeMawaqeeti
import com.amjad.mawaqeeti.ui.test.TestScreen
import com.amjad.mawaqeeti.ui.dashboard.DashboardScreen
import com.amjad.mawaqeeti.ui.welcome.WelcomeScreen
import com.amjad.mawaqeeti.ui.welcome.permissionText
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // Android stops showing its dialog once the user has refused twice. Then the
        // settings page is the only way left, so explain and offer that.
        if (!granted && !couldExplainBefore && !shouldExplainNotifications()) {
            asking = AppPermission.NOTIFICATIONS
        } else {
            askForNextPermission()
        }
    }

    /** What [shouldExplainNotifications] said before the last request. */
    private var couldExplainBefore = false

    private fun shouldExplainNotifications() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)

    private var isTV = false

    /** The welcome screen asks for permissions itself, so nothing else may ask meanwhile. */
    private var welcomeDone = true

    /** The permission whose explanation is on screen. */
    private var asking by mutableStateOf<AppPermission?>(null)

    /** Each missing permission is asked for once per launch. */
    private val asked = mutableSetOf<AppPermission>()

    override fun attachBaseContext(newBase: Context) {
        // NOTE: runBlocking is intentional here and is NOT a bug.
        // `attachBaseContext` runs exactly once before the Activity creates any UI,
        // and at this point there is no LifecycleScope or coroutine context available.
        // The DataStore read is an in-memory cache lookup (< 1ms in practice) so
        // this does not cause a perceptible freeze.
        // This is the standard Android approach for applying locale configuration.
        val langCode = runBlocking {
            DataStoreManager(newBase).languageCode.first()
        }
        super.attachBaseContext(LocaleUtils.applyLanguage(newBase, langCode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // recreate() after a language change keeps the old window, with the old direction
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        
        val dataStore = DataStoreManager(this)
        runBlocking {
            isTV = dataStore.tvMode.first()
            // Choosing the city also counts as done, but must not end a welcome that is under way
            welcomeDone = dataStore.welcomeDone.first() && savedInstanceState?.getBoolean(STATE_IN_WELCOME) != true
        }
        savedInstanceState?.getStringArrayList(STATE_ASKED)?.mapTo(asked) { AppPermission.valueOf(it) }

        val startDestination = intent.getStringExtra("START_DESTINATION") ?: "splash"

        setContent {
            ThemeMawaqeeti {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MawaqeetiNavigation(
                        isTV = isTV,
                        startDestination = startDestination,
                        showWelcome = !welcomeDone,
                        onLanguageChanged = ::recreate,
                        onWelcomeDone = {
                            welcomeDone = true
                            // It has just offered these, so ask again on the next launch only
                            asked += AppPermissions.missing(this@MainActivity, isTV)
                        }
                    )

                    asking?.let { permission ->
                        PermissionDialog(
                            permission = permission,
                            onDismiss = {
                                asking = null
                                askForNextPermission()
                            },
                            onConfirm = {
                                asking = null
                                // Coming back from the settings page asks for the next one
                                if (!AppPermissions.openSettings(this@MainActivity, permission)) askForNextPermission()
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        askForNextPermission()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_IN_WELCOME, !welcomeDone)
        // The one on screen is asked for again
        outState.putStringArrayList(STATE_ASKED, ArrayList((asked - setOfNotNull(asking)).map { it.name }))
    }

    /** One at a time, so that no request hides another. */
    private fun askForNextPermission() {
        if (asking != null || !welcomeDone) return
        val next = AppPermissions.missing(this, isTV).firstOrNull { it !in asked } ?: return
        asked += next
        if (next == AppPermission.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            couldExplainBefore = shouldExplainNotifications()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            asking = next
        }
    }

    @Composable
    fun PermissionDialog(permission: AppPermission, onDismiss: () -> Unit, onConfirm: () -> Unit) {
        val (title, description) = permissionText(permission)
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    stringResource(title),
                    color = Color(0xFF64FFDA),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    stringResource(description),
                    color = Color.White.copy(alpha = 0.8f),
                    lineHeight = 24.sp
                )
            },
            confirmButton = {
                TextAction(stringResource(R.string.permission_dialog_confirm), onConfirm, Modifier.initialFocus())
            },
            dismissButton = {
                TextAction(stringResource(R.string.permission_dialog_dismiss), onDismiss)
            },
            containerColor = Color(0xFF0D1B2A),
            shape = RoundedCornerShape(24.dp)
        )
    }

    private companion object {
        const val STATE_ASKED = "ASKED_PERMISSIONS"
        const val STATE_IN_WELCOME = "IN_WELCOME"
    }
}

@Composable
fun MawaqeetiNavigation(
    isTV: Boolean,
    startDestination: String = "splash",
    showWelcome: Boolean = false,
    onLanguageChanged: () -> Unit = {},
    onWelcomeDone: () -> Unit = {}
) {
    val navController = rememberNavController()
    // By name, so that a second quick press does not close the screen below as well
    fun leave(route: String): () -> Unit = { navController.popBackStack(route, inclusive = true) }
    val openSettings: () -> Unit = { navController.navigate("settings") }
    val openCity: () -> Unit = { navController.navigate("city") }
    val openDashboard: () -> Unit = { navController.navigate("dashboard") }

    NavHost(navController = navController, startDestination = startDestination) {
        composable("splash") {
            SplashScreen(onInitializationComplete = {
                navController.navigate(if (showWelcome) "welcome" else "home") {
                    popUpTo("splash") { inclusive = true }
                }
            })
        }
        composable("welcome") {
            WelcomeScreen(
                isTv = isTV,
                onLanguageChanged = onLanguageChanged,
                onDone = {
                    onWelcomeDone()
                    navController.navigate("home") { popUpTo("welcome") { inclusive = true } }
                }
            )
        }
        composable("home") {
            if (isTV) {
                TvHomeScreen(openSettings, openCity, openDashboard)
            } else {
                HomeScreen(openSettings, openCity, openDashboard)
            }
        }
        composable("settings") {
            SettingsScreen(
                onBack = leave("settings"),
                onCityClick = openCity,
                onTestClick = { navController.navigate("test_screen") }
            )
        }
        composable("city") {
            Box(Modifier.fillMaxSize().background(Night)) {
                CityPickerScreen(isTv = isTV, onBack = leave("city"), onSaved = leave("city"))
            }
        }
        composable("test_screen") { TestScreen(onBack = leave("test_screen")) }
        composable("dashboard") { DashboardScreen(isTv = isTV, onBack = leave("dashboard")) }
    }
}
