package com.amjad.mawaqeeti.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.util.CalculationMethods
import com.amjad.mawaqeeti.util.Countries
import com.amjad.mawaqeeti.util.DeviceUtils
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.SystemScreensaver
import com.amjad.mawaqeeti.widget.PrayerWidgetReceiver

private val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

enum class SettingsGroup(@StringRes val title: Int, val icon: ImageVector) {
    LOCATION(R.string.settings_location, Icons.Default.LocationOn),
    ADHAN(R.string.settings_adhan, Icons.AutoMirrored.Filled.VolumeUp),
    TIMES(R.string.settings_times, Icons.Default.Schedule),
    RAMADAN(R.string.settings_ramadan, Icons.Default.NightsStay),
    DISPLAY(R.string.settings_display, Icons.Default.Tv),
    MORE(R.string.settings_more, Icons.Default.MoreHoriz)
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCityClick: () -> Unit,
    onTestClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val current = state ?: return

    Box(Modifier.fillMaxSize().background(Night)) {
        AppBackground(current.backgroundMode, speed = 0.15f, alpha = 0.2f)
        SettingsLayout(onBack) { group ->
            when (group) {
                SettingsGroup.LOCATION -> LocationSettings(current, viewModel, onCityClick)
                SettingsGroup.ADHAN -> AdhanSettings(current, viewModel)
                SettingsGroup.TIMES -> TimesSettings(current, viewModel)
                SettingsGroup.RAMADAN -> RamadanSettings(current, viewModel)
                SettingsGroup.DISPLAY -> DisplaySettings(current, viewModel)
                SettingsGroup.MORE -> MoreSettings(onTestClick)
            }
        }
    }
}

/** Wide screens show the list and the chosen group side by side, phones one at a time. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SettingsLayout(onBack: () -> Unit, content: @Composable ColumnScope.(SettingsGroup) -> Unit) {
    var open by rememberSaveable { mutableStateOf<SettingsGroup?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (maxWidth >= 720.dp) {
            val shown = open ?: SettingsGroup.LOCATION
            // Back from the city screen lands on the group that was open
            val firstShown = remember { shown }
            Row(
                Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                // Going back from the settings leads to the group they belong to, not to the nearest one
                val shownGroup = remember { FocusRequester() }
                Column(
                    Modifier.width(290.dp).verticalScroll(rememberScrollState())
                        .focusProperties { enter = { shownGroup } }
                        .focusGroup()
                ) {
                    Header(stringResource(R.string.settings_title), onBack)
                    SettingsGroup.entries.forEach { group ->
                        GroupRow(
                            group, selected = group == shown, onClick = { open = group },
                            modifier = (if (group == shown) Modifier.focusRequester(shownGroup) else Modifier)
                                .then(if (group == firstShown) Modifier.initialFocus() else Modifier)
                        )
                    }
                }
                key(shown) { // each group starts at its top, for the remote too
                    val top = remember { FocusRequester() }
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState())
                            .focusProperties { enter = { top } }
                            .focusGroup()
                    ) {
                        GroupTitle(stringResource(shown.title))
                        Column(Modifier.focusRequester(top).focusGroup()) { content(shown) }
                    }
                }
            }
        } else {
            val shown = open
            BackHandler(enabled = shown != null) { open = null }
            key(shown) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (shown == null) {
                        Header(stringResource(R.string.settings_title), onBack)
                        SettingsGroup.entries.forEach { GroupRow(it, selected = false, onClick = { open = it }) }
                    } else {
                        Header(stringResource(shown.title)) { open = null }
                        content(shown)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupRow(group: SettingsGroup, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    ActionRow(
        stringResource(group.title), onClick, modifier, selected = selected,
        leading = { Icon(group.icon, null) }
    )

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
        Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text, Modifier.padding(start = 8.dp, top = 14.dp, bottom = 6.dp),
        color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text, Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp
    )
}

@Composable
private fun LocationSettings(state: SettingsState, viewModel: SettingsViewModel, onCityClick: () -> Unit) {
    val country = state.countryCode?.let { Countries.displayName(it, state.language) } ?: state.countryName
    ActionRow(
        "${state.cityName}، $country".takeIf { state.language == "ar" } ?: "${state.cityName}, $country",
        onCityClick,
        subtitle = stringResource(R.string.change_city),
        leading = { Icon(Icons.Default.LocationOn, null) }
    )

    GroupTitle(stringResource(R.string.calculation_method))
    MethodChoices(state) { viewModel.setMethod(it) }
}

/** @param focusCurrent puts the remote on the current choice, for the welcome screen. */
@Composable
fun MethodChoices(state: SettingsState, focusCurrent: Boolean = false, onChoose: (Int) -> Unit) {
    val automatic = stringResource(CalculationMethods.nameOf(CalculationMethods.forCountry(state.countryCode)))
    ChoiceRow(
        stringResource(R.string.method_auto, automatic),
        selected = state.method == CalculationMethods.AUTO,
        onClick = { onChoose(CalculationMethods.AUTO) },
        modifier = if (focusCurrent && state.method == CalculationMethods.AUTO) Modifier.initialFocus() else Modifier
    )
    CalculationMethods.names.forEach { (id, name) ->
        ChoiceRow(
            stringResource(name), selected = state.method == id, onClick = { onChoose(id) },
            modifier = if (focusCurrent && state.method == id) Modifier.initialFocus() else Modifier
        )
    }
}

@Composable
private fun AdhanSettings(state: SettingsState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importAdhan(uri) { worked ->
                val message = if (worked) R.string.adhan_file_saved else R.string.adhan_file_failed
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }
    DisposableEffect(Unit) { onDispose { viewModel.stopAdhan() } }

    ToggleRow(
        stringResource(R.string.enable_notifications), stringResource(R.string.enable_notifications_sub),
        state.notificationsEnabled, viewModel::setNotificationsEnabled
    )
    ToggleRow(
        stringResource(R.string.enable_adhan), stringResource(R.string.enable_adhan_sub),
        state.adhanEnabled, viewModel::setAdhanEnabled
    )

    GroupTitle(stringResource(R.string.sound_per_prayer))
    Note(stringResource(R.string.sound_per_prayer_hint))
    PRAYERS.forEach { prayer ->
        val sound = state.sounds[prayer] ?: AdhanSound.FULL
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionRow(
                LocaleUtils.getPrayerDisplayName(context, prayer),
                { viewModel.stopAdhan(); viewModel.nextSound(prayer) },
                Modifier.weight(1f),
                trailing = { Text(soundName(sound, state.customAdhanName), fontSize = 15.sp, maxLines = 1) }
            )
            IconAction(Icons.Default.PlayArrow, stringResource(R.string.play_sound), { viewModel.playAdhan(prayer) })
        }
    }
    ActionRow(
        stringResource(R.string.stop_sound), viewModel::stopAdhan, leading = { Icon(Icons.Default.Stop, null) }
    )
    ActionRow(
        stringResource(R.string.choose_adhan_file),
        {
            runCatching { picker.launch(arrayOf("audio/*")) }.onFailure {
                // Some TVs have no app that can pick files
                Toast.makeText(context, R.string.no_file_picker, Toast.LENGTH_LONG).show()
            }
        },
        subtitle = state.customAdhanName ?: stringResource(R.string.choose_adhan_file_sub),
        leading = { Icon(Icons.Default.AudioFile, null) }
    )
}

@Composable
private fun soundName(sound: AdhanSound, customName: String?): String = when (sound) {
    AdhanSound.FULL -> stringResource(R.string.sound_full)
    AdhanSound.CUSTOM -> customName ?: stringResource(R.string.sound_custom)
    AdhanSound.SHORT -> stringResource(R.string.sound_short)
    AdhanSound.SILENT -> stringResource(R.string.sound_silent)
}

@Composable
private fun TimesSettings(state: SettingsState, viewModel: SettingsViewModel) {
    ToggleRow(
        stringResource(R.string.iqama_reminder), stringResource(R.string.iqama_reminder_sub),
        state.iqamaReminder, viewModel::setIqamaReminder
    )
    Note(stringResource(R.string.iqama_hint))
    PRAYERS.forEach { prayer ->
        val minutes = state.iqamaMinutes[prayer] ?: 0
        StepperRow(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer),
            if (minutes == 0) stringResource(R.string.off) else stringResource(R.string.minutes_format, "", minutes.toString()),
            onLess = { viewModel.changeIqama(prayer, -1) },
            onMore = { viewModel.changeIqama(prayer, 1) }
        )
    }
    GroupTitle(stringResource(R.string.offsets_section))
    PRAYERS.forEach { prayer ->
        val minutes = state.offsets[prayer] ?: 0
        StepperRow(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer),
            stringResource(R.string.minutes_format, if (minutes > 0) "+" else "", minutes.toString()),
            onLess = { viewModel.changeOffset(prayer, -1) },
            onMore = { viewModel.changeOffset(prayer, 1) }
        )
    }
}

@Composable
private fun StepperRow(label: String, value: String, onLess: () -> Unit, onMore: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        IconAction(Icons.Default.Remove, stringResource(R.string.less, label), onLess)
        Box(Modifier.width(96.dp), contentAlignment = Alignment.Center) {
            Text(value, color = Accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        IconAction(Icons.Default.Add, stringResource(R.string.more, label), onMore)
    }
}

@Composable
private fun RamadanSettings(state: SettingsState, viewModel: SettingsViewModel) {
    Note(stringResource(R.string.ramadan_hint))
    listOf(
        RamadanMode.AUTO to R.string.ramadan_auto,
        RamadanMode.ON to R.string.ramadan_on,
        RamadanMode.OFF to R.string.ramadan_off
    ).forEach { (mode, name) ->
        ChoiceRow(stringResource(name), state.ramadanMode == mode, { viewModel.setRamadanMode(mode) })
    }
    GroupTitle(stringResource(R.string.friday))
    ToggleRow(
        stringResource(R.string.friday_reminder), stringResource(R.string.friday_reminder_sub),
        state.fridayReminder, viewModel::setFridayReminder
    )
}

@Composable
private fun DisplaySettings(state: SettingsState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    listOf("ar" to R.string.language_arabic, "en" to R.string.language_english).forEach { (code, name) ->
        ChoiceRow(stringResource(name), state.language == code, {
            if (state.language != code) viewModel.setLanguage(code) { LocaleUtils.restartApp(context) }
        })
    }

    GroupTitle(stringResource(R.string.performance_section))
    listOf(
        "FULL" to R.string.mode_full,
        "BALANCED" to R.string.mode_balanced,
        "BATTERY_SAVER" to R.string.mode_still
    ).forEach { (mode, name) ->
        ChoiceRow(stringResource(name), state.backgroundMode == mode, { viewModel.setBackgroundMode(mode) })
    }

    ScreensaverSettings()

    // Only for boxes that do not say they are a TV
    if (!DeviceUtils.isTv(context)) {
        GroupTitle(stringResource(R.string.tv_mode))
        ToggleRow(stringResource(R.string.tv_mode), stringResource(R.string.tv_mode_sub), state.tvMode) {
            viewModel.setTvMode(it) { LocaleUtils.restartApp(context) }
        }
    }
}

@Composable
private fun ScreensaverSettings() {
    val context = LocalContext.current
    var canSet by remember { mutableStateOf(SystemScreensaver.canSet(context)) }
    var ours by remember { mutableStateOf(SystemScreensaver.isOurs(context)) }
    var noPage by rememberSaveable { mutableStateOf(false) }
    // Both can change in the TV's settings or from the computer
    LifecycleResumeEffect(Unit) {
        canSet = SystemScreensaver.canSet(context)
        ours = SystemScreensaver.isOurs(context)
        onPauseOrDispose { }
    }

    GroupTitle(stringResource(R.string.screensaver_section))
    if (canSet) {
        ToggleRow(stringResource(R.string.screensaver_use), stringResource(R.string.screensaver_use_sub), ours) {
            if (!SystemScreensaver.set(context, it)) {
                Toast.makeText(context, R.string.screensaver_refused, Toast.LENGTH_LONG).show()
            }
            ours = SystemScreensaver.isOurs(context)
        }
    } else {
        Note(stringResource(R.string.screensaver_desc))
        ActionRow(
            stringResource(R.string.screensaver_open_settings),
            { noPage = !SystemScreensaver.openSettings(context) }
        )
        if (noPage) Note(stringResource(R.string.screensaver_not_supported))
    }
    if (ours) {
        ActionRow(stringResource(R.string.screensaver_show_now), {
            if (!SystemScreensaver.showNow(context)) {
                Toast.makeText(context, R.string.screensaver_cannot_show, Toast.LENGTH_LONG).show()
            }
        })
    }
}

@Composable
private fun MoreSettings(onTestClick: () -> Unit) {
    val context = LocalContext.current
    ActionRow(
        stringResource(R.string.test_lab_title), onTestClick,
        subtitle = stringResource(R.string.test_lab_sub), leading = { Icon(Icons.Default.BugReport, null) }
    )
    ActionRow(
        stringResource(R.string.add_widget), { requestPinAppWidget(context) },
        leading = { Icon(Icons.Default.Widgets, null) }
    )
    Note(stringResource(R.string.data_sources))
}

fun requestPinAppWidget(context: Context) {
    // Null on TVs without widgets
    val appWidgetManager: AppWidgetManager? = context.getSystemService(AppWidgetManager::class.java)
    val myProvider = ComponentName(context, PrayerWidgetReceiver::class.java)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager?.isRequestPinAppWidgetSupported == true) {
        appWidgetManager.requestPinAppWidget(myProvider, null, null)
    } else {
        Toast.makeText(context, context.getString(R.string.widget_not_supported), Toast.LENGTH_SHORT).show()
    }
}
