package com.amjad.mawaqeeti.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.amjad.mawaqeeti.BuildConfig
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.ui.theme.Panel
import com.amjad.mawaqeeti.util.AppPermission
import com.amjad.mawaqeeti.util.AppPermissions
import com.amjad.mawaqeeti.util.LocaleUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.*
import com.amjad.mawaqeeti.ui.city.CityPickerScreen
import com.amjad.mawaqeeti.ui.components.KeepScreenOn
import com.amjad.mawaqeeti.ui.components.TextAction
import com.amjad.mawaqeeti.ui.components.initialFocus
import com.amjad.mawaqeeti.ui.components.isPhone
import com.amjad.mawaqeeti.ui.home.PhoneHomeScreen
import com.amjad.mawaqeeti.ui.home.TvHomeScreen
import com.amjad.mawaqeeti.ui.policy.PolicyContent
import com.amjad.mawaqeeti.ui.policy.PolicyReadScreen
import com.amjad.mawaqeeti.ui.settings.SettingsScreen
import com.amjad.mawaqeeti.ui.splash.SplashScreen
import com.amjad.mawaqeeti.ui.theme.ThemeMawaqeeti
import com.amjad.mawaqeeti.ui.test.TestScreen
import com.amjad.mawaqeeti.ui.dashboard.DashboardScreen
import com.amjad.mawaqeeti.ui.welcome.PermissionHelp
import com.amjad.mawaqeeti.ui.welcome.WelcomeScreen
import com.amjad.mawaqeeti.ui.welcome.permissionText
import com.amjad.mawaqeeti.ui.welcome.showUnsupported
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

    /** The welcome screen asks for permissions itself, so nothing else may ask meanwhile. */
    private var welcomeDone = true

    /** Only matters after the welcome screen, which asks for consent itself. */
    private var policyAccepted by mutableStateOf(true)

    /** Goes up with every key press, for [OpenDisplayWhenIdle]. */
    private var interactions by mutableIntStateOf(0)

    /** The permission whose explanation is on screen. */
    private var asking by mutableStateOf<AppPermission?>(null)

    /** Each missing permission is asked for once per launch, so again on the next one if refused. */
    private val asked = mutableSetOf<AppPermission>()

    /** See [DataStoreManager.unsupportedTold]. */
    private var unsupportedTold = emptySet<String>()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.applyChosenLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // recreate() after a language change keeps the old window, with the old direction
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        
        val dataStore = DataStoreManager(this)
        runBlocking {
            policyAccepted = dataStore.policyAccepted.first()
            unsupportedTold = dataStore.unsupportedTold.first()
            // Choosing the city also counts as done, but must not end a welcome that is under way
            welcomeDone = dataStore.welcomeDone.first() && savedInstanceState?.getBoolean(STATE_IN_WELCOME) != true
        }
        savedInstanceState?.getStringArrayList(STATE_ASKED)?.mapTo(asked) { AppPermission.valueOf(it) }

        setContent {
            ThemeMawaqeeti {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (welcomeDone && !policyAccepted) {
                        // Instead of the app, so that nothing leads around it. The adhan still plays
                        Box(Modifier.fillMaxSize().background(Night)) {
                            PolicyContent(onAccept = { acceptPolicy(dataStore) }, onDecline = ::finish)
                        }
                    } else MawaqeetiNavigation(
                        showWelcome = !welcomeDone,
                        onLanguageChanged = ::recreate,
                        interactions = { interactions },
                        displayAfterMinutes = remember { dataStore.displayAfterMinutes }.collectAsState(0).value,
                        onDecline = ::finish,
                        onWelcomeDone = {
                            welcomeDone = true
                            policyAccepted = true // it is one of its steps
                            // It has just offered these, so ask again on the next launch only
                            asked += AppPermissions.missing(this@MainActivity)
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
                                if (!AppPermissions.openSettings(this@MainActivity, permission)) {
                                    showUnsupported(this@MainActivity, permission)
                                    askForNextPermission()
                                }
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

    override fun onUserInteraction() {
        super.onUserInteraction()
        interactions++
    }

    private fun acceptPolicy(dataStore: DataStoreManager) {
        lifecycleScope.launch {
            dataStore.acceptPolicy()
            policyAccepted = true
            askForNextPermission()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_IN_WELCOME, !welcomeDone)
        // The one on screen is asked for again
        outState.putStringArrayList(STATE_ASKED, ArrayList((asked - setOfNotNull(asking)).map { it.name }))
    }

    /** One at a time, so that no request hides another. */
    private fun askForNextPermission() {
        if (asking != null || !welcomeDone || !policyAccepted) return
        val (supported, unsupported) = AppPermissions.missing(this).partition { AppPermissions.isSupported(this, it) }
        unsupported.filter { it.name !in unsupportedTold }.forEach(::tellUnsupported)
        val next = supported.firstOrNull { it !in asked } ?: return
        asked += next
        if (next == AppPermission.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            couldExplainBefore = shouldExplainNotifications()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            asking = next
        }
    }

    /** Only once and not on every launch, because the user cannot do anything about it. */
    private fun tellUnsupported(permission: AppPermission) {
        unsupportedTold = unsupportedTold + permission.name
        showUnsupported(this, permission)
        lifecycleScope.launch(Dispatchers.IO) { DataStoreManager(this@MainActivity).addUnsupportedTold(permission.name) }
    }

    @Composable
    fun PermissionDialog(permission: AppPermission, onDismiss: () -> Unit, onConfirm: () -> Unit) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    stringResource(permissionText(permission).first),
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { PermissionHelp(permission) },
            confirmButton = {
                TextAction(stringResource(R.string.permission_dialog_confirm), onConfirm, Modifier.initialFocus())
            },
            dismissButton = {
                TextAction(stringResource(R.string.permission_dialog_dismiss), onDismiss)
            },
            containerColor = Panel,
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
    showWelcome: Boolean = false,
    onLanguageChanged: () -> Unit = {},
    interactions: () -> Int = { 0 },
    displayAfterMinutes: Int = 0,
    onDecline: () -> Unit = {},
    onWelcomeDone: () -> Unit = {}
) {
    val navController = rememberNavController()
    // By name, so that a second quick press does not close the screen below as well
    fun leave(route: String): () -> Unit = { navController.popBackStack(route, inclusive = true) }
    fun open(route: String, closing: String? = null) = navController.navigate(route) {
        launchSingleTop = true // otherwise quick presses open the same screen several times
        if (closing != null) popUpTo(closing) { inclusive = true }
    }
    val openSettings: () -> Unit = { open("settings") }
    val openCity: () -> Unit = { open("city") }
    val openDashboard: () -> Unit = { open("dashboard") }

    OpenDisplayWhenIdle(navController, displayAfterMinutes, interactions, openDashboard)

    NavHost(navController = navController, startDestination = "splash") {
        composable("splash") {
            SplashScreen(onInitializationComplete = {
                open(if (showWelcome) "welcome" else "home", closing = "splash")
            })
        }
        composable("welcome") {
            WelcomeScreen(
                onLanguageChanged = onLanguageChanged,
                onDecline = onDecline,
                onDone = {
                    onWelcomeDone()
                    open("home", closing = "welcome")
                }
            )
        }
        composable("home") {
            if (isPhone()) PhoneHomeScreen(openSettings, openCity)
            else TvHomeScreen(openSettings, openCity, openDashboard)
        }
        composable("settings") {
            SettingsScreen(
                onBack = leave("settings"),
                onCityClick = openCity,
                onTestClick = { open("test_screen") },
                onPolicyClick = { open("policy") },
                onDashboardClick = openDashboard
            )
        }
        composable("city") {
            Box(Modifier.fillMaxSize().background(Night)) {
                CityPickerScreen(onBack = leave("city"), onSaved = leave("city"))
            }
        }
        composable("policy") { PolicyReadScreen(onBack = leave("policy")) }
        if (BuildConfig.DEBUG) composable("test_screen") { TestScreen(onBack = leave("test_screen")) }
        composable("dashboard") { DashboardScreen(onBack = leave("dashboard")) }
    }
}

/** Opens the display mode once the remote has not been used for [minutes] while the app is on screen. */
@Composable
private fun OpenDisplayWhenIdle(
    navController: NavController, minutes: Int, interactions: () -> Int, openDisplay: () -> Unit
) {
    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    if (minutes <= 0 || route !in IDLE_ROUTES) return

    // Otherwise the TV's own screensaver often comes first, and this would never open
    KeepScreenOn()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, minutes, route, interactions()) {
        // Starts over when the app comes back, for example after the adhan screen
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(minutes * 60_000L)
            openDisplay()
        }
    }
}

/** Not the welcome or the test lab, where someone may be waiting for something. */
private val IDLE_ROUTES = setOf("home", "settings", "city", "policy")
