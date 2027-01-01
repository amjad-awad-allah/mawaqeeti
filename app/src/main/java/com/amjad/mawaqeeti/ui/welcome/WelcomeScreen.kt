package com.amjad.mawaqeeti.ui.welcome

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.ui.city.CityPickerScreen
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.policy.PolicyContent
import com.amjad.mawaqeeti.ui.settings.MethodChoices
import com.amjad.mawaqeeti.ui.settings.SettingsState
import com.amjad.mawaqeeti.ui.settings.SettingsViewModel
import com.amjad.mawaqeeti.ui.settings.methodName
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.AppPermission
import com.amjad.mawaqeeti.util.AppPermissions

enum class WelcomeStep { LANGUAGE, POLICY, CITY, METHOD, PERMISSIONS, SOUND }

/**
 * Shown once, before the home screen.
 *
 * @param onLanguageChanged has to recreate the activity, which applies the language. The step
 * is saved, so the welcome continues where it was.
 */
@Composable
fun WelcomeScreen(
    onLanguageChanged: () -> Unit,
    onDecline: () -> Unit,
    onDone: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var step by rememberSaveable { mutableStateOf(WelcomeStep.LANGUAGE) }
    val settings by viewModel.state.collectAsState()
    val state = settings ?: return

    BackHandler(enabled = step != WelcomeStep.LANGUAGE) { step = WelcomeStep.entries[step.ordinal - 1] }

    Box(Modifier.fillMaxSize().background(Night)) {
        AppBackground(state.backgroundMode, speed = 0.2f, alpha = 0.25f)
        when (step) {
            WelcomeStep.LANGUAGE -> LanguageStep(state.language) { code ->
                step = WelcomeStep.POLICY
                // Saved in any case, so that it no longer follows the language of the device
                viewModel.setLanguage(code) { if (code != state.language) onLanguageChanged() }
            }
            // Before the city, because choosing one is what first uses the internet
            WelcomeStep.POLICY -> PolicyContent(
                onAccept = { viewModel.acceptPolicy { step = WelcomeStep.CITY } }, onDecline = onDecline
            )
            WelcomeStep.CITY -> CityPickerScreen(onBack = null, onSaved = { step = WelcomeStep.METHOD })
            WelcomeStep.METHOD -> MethodStep(state, viewModel::setMethod) { step = WelcomeStep.PERMISSIONS }
            WelcomeStep.PERMISSIONS -> PermissionsStep { step = WelcomeStep.SOUND }
            WelcomeStep.SOUND -> SoundStep(
                onPlay = { viewModel.playAdhan("Dhuhr") },
                onStop = viewModel::stopAdhan,
                onDone = { viewModel.finishWelcome(onDone) }
            )
        }
    }
}

@Composable
private fun StepLayout(title: String, text: String, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StepTitle(title, text)
            content()
        }
    }
}

@Composable
private fun StepTitle(title: String, text: String) {
    Text(
        title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold,
        lineHeight = if (isPhone()) 40.sp else TextUnit.Unspecified, // takes two lines on a phone
        textAlign = TextAlign.Center
    )
    Text(
        text, Modifier.padding(top = 8.dp, bottom = 16.dp),
        color = Color.White.copy(alpha = 0.75f), fontSize = 17.sp, textAlign = TextAlign.Center
    )
}

/** In both languages, because the right one is not known yet. */
@Composable
private fun LanguageStep(current: String, onChosen: (String) -> Unit) {
    StepLayout("أذان التلفاز · Adhan TV", "اختر لغة التطبيق · Choose the app language") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("ar" to "العربية", "en" to "English").forEach { (code, name) ->
                TextAction(
                    name, { onChosen(code) },
                    if (code == current) Modifier.initialFocus() else Modifier, fontSize = 22
                )
            }
        }
    }
}

/**
 * One method is always chosen already, so the remote starts on the button that goes on with it.
 * Only the list scrolls: the chosen method and the button stay in sight.
 */
@Composable
private fun MethodStep(state: SettingsState, onChoose: (Int) -> Unit, onNext: () -> Unit) {
    val nextButton = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StepTitle(stringResource(R.string.calculation_method), stringResource(R.string.welcome_method_text))
            Text(
                stringResource(R.string.welcome_method_current, methodName(state.method, state.countryCode)),
                Modifier.padding(bottom = 8.dp),
                color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            )
            TextAction(
                stringResource(R.string.next), onNext,
                Modifier.focusRequester(nextButton).initialFocus(), fontSize = 20
            )
            Text(
                stringResource(R.string.welcome_method_other), Modifier.padding(top = 12.dp, bottom = 4.dp),
                color = Color.White.copy(alpha = 0.75f), fontSize = 16.sp
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                MethodChoices(state) { method ->
                    onChoose(method)
                    nextButton.requestFocus()
                }
            }
        }
    }
}

/** One permission at a time, each with what to do and a button that opens the page for it. */
@Composable
private fun PermissionsStep(onNext: () -> Unit) {
    val context = LocalContext.current
    val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>().firstOrNull()
    var missing by remember { mutableStateOf(AppPermissions.missing(context)) }
    // The user comes back from a settings page
    LifecycleResumeEffect(Unit) {
        missing = AppPermissions.missing(context)
        onPauseOrDispose { }
    }
    fun canExplain() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
    var couldExplainBefore by rememberSaveable { mutableStateOf(false) }
    var skipped by rememberSaveable { mutableStateOf(listOf<AppPermission>()) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        missing = AppPermissions.missing(context)
        // Refused twice: Android no longer shows its dialog, so only the settings page is left
        if (!granted && !couldExplainBefore && !canExplain()) {
            AppPermissions.openSettings(context, AppPermission.NOTIFICATIONS)
        }
    }

    val permission = missing.firstOrNull { it !in skipped }
    val allSkipped = permission == null && missing.isNotEmpty()
    LaunchedEffect(allSkipped) { if (allSkipped) onNext() }

    StepLayout(
        stringResource(R.string.welcome_permissions),
        stringResource(if (missing.isEmpty()) R.string.welcome_permissions_done else R.string.welcome_permissions_text)
    ) {
        if (permission == null) {
            TextAction(stringResource(R.string.next), onNext, Modifier.initialFocus(), fontSize = 20)
            return@StepLayout
        }
        val asksInDialog = permission == AppPermission.NOTIFICATIONS
        Column(
            Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(
                stringResource(permissionText(permission).first), Modifier.padding(bottom = 6.dp),
                color = Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
            PermissionHelp(permission)
        }
        ButtonRow(Modifier.padding(top = 16.dp)) {
            TextAction(
                stringResource(if (asksInDialog) R.string.permission_allow else R.string.permission_dialog_confirm),
                {
                    if (asksInDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        couldExplainBefore = canExplain()
                        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (!AppPermissions.openSettings(context, permission)) {
                        showUnsupported(context, permission)
                        skipped = skipped + permission
                    }
                },
                Modifier.initialFocus(permission), fontSize = 20
            )
            TextAction(
                stringResource(R.string.permission_dialog_dismiss), { skipped = skipped + permission }, fontSize = 20
            )
        }
    }
}

/** Why the app needs [permission], and what to press on the settings page where the user allows it. */
@Composable
fun PermissionHelp(permission: AppPermission) {
    Column {
        Text(
            stringResource(permissionText(permission).second),
            color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, lineHeight = 24.sp
        )
        // Notifications have a dialog instead of a page, and the text for TCL TVs has its own steps
        if (permission != AppPermission.NOTIFICATIONS && permission != AppPermission.AUTO_START) {
            Text(
                stringResource(R.string.permission_steps_title), Modifier.padding(top = 10.dp),
                color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.permission_steps, stringResource(R.string.permission_dialog_confirm)),
                color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, lineHeight = 26.sp
            )
        }
    }
}

/** Says that this TV has no way to allow [permission]. */
fun showUnsupported(context: Context, permission: AppPermission) {
    val title = context.getString(permissionText(permission).first)
    Toast.makeText(context, context.getString(R.string.permission_unsupported, title), Toast.LENGTH_LONG).show()
}

/** The title and the explanation for a permission. */
fun permissionText(permission: AppPermission): Pair<Int, Int> = when (permission) {
    AppPermission.NOTIFICATIONS -> R.string.permission_notifications_title to R.string.permission_notifications_desc
    AppPermission.EXACT_ALARM -> R.string.permission_exact_alarm_title to R.string.permission_exact_alarm_desc
    AppPermission.OVERLAY -> R.string.permission_dialog_title to R.string.permission_dialog_desc
    AppPermission.FULL_SCREEN -> R.string.permission_full_screen_title to R.string.permission_full_screen_desc
    AppPermission.WAKE_SCREEN -> R.string.permission_wake_screen_title to R.string.permission_wake_screen_desc
    AppPermission.AUTO_START -> R.string.permission_auto_start_title to R.string.permission_auto_start_desc
}

@Composable
private fun SoundStep(onPlay: () -> Unit, onStop: () -> Unit, onDone: () -> Unit) {
    DisposableEffect(Unit) { onDispose(onStop) }
    StepLayout(stringResource(R.string.welcome_sound), stringResource(R.string.welcome_sound_text)) {
        ActionRow(
            stringResource(R.string.play_adhan), onPlay, Modifier.initialFocus(),
            leading = { Icon(Icons.Default.PlayArrow, null) }
        )
        ActionRow(stringResource(R.string.stop_sound), onStop, leading = { Icon(Icons.Default.Stop, null) })
        Spacer(Modifier.height(16.dp))
        TextAction(stringResource(R.string.welcome_finish), onDone, fontSize = 20)
    }
}
