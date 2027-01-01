package com.amjad.mawaqeeti.ui.settings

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
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.amjad.mawaqeeti.BuildConfig
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.PRAYER_KEYS
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.ui.theme.Night
import com.amjad.mawaqeeti.util.CalculationMethods
import com.amjad.mawaqeeti.util.Countries
import com.amjad.mawaqeeti.util.DeviceUtils
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.SystemScreensaver
import kotlin.math.abs

private val DISPLAY_AFTER_CHOICES = listOf(0, 5, 10, 30)

enum class SettingsGroup(@StringRes val title: Int, val icon: ImageVector) {
    LOCATION(R.string.settings_location, Icons.Default.LocationOn),
    ADHAN(R.string.settings_adhan, Icons.AutoMirrored.Filled.VolumeUp),
    TIMES(R.string.settings_times, Icons.Default.Schedule),
    RAMADAN(R.string.settings_ramadan, Icons.Default.NightsStay),
    ADHKAR(R.string.settings_adhkar, Icons.AutoMirrored.Filled.MenuBook),
    DISPLAY(R.string.settings_display, Icons.Default.Tv),
    MORE(R.string.settings_more, Icons.Default.MoreHoriz)
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCityClick: () -> Unit,
    onTestClick: () -> Unit,
    onPolicyClick: () -> Unit,
    onDashboardClick: () -> Unit,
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
                SettingsGroup.ADHKAR -> AdhkarSettings(current, viewModel)
                SettingsGroup.DISPLAY -> DisplaySettings(current, viewModel, onDashboardClick)
                SettingsGroup.MORE -> MoreSettings(onTestClick, onPolicyClick)
            }
        }
    }
}

/** For phones: the list, and then only the chosen group. */
@Composable
private fun PhoneSettingsLayout(onBack: () -> Unit, content: @Composable ColumnScope.(SettingsGroup) -> Unit) {
    var open by rememberSaveable { mutableStateOf<SettingsGroup?>(null) }
    BackHandler(enabled = open != null) { open = null }
    val shown = open
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Header(stringResource(shown?.title ?: R.string.settings_title)) { if (shown == null) onBack() else open = null }
        key(shown) { // each group starts at its top
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (shown != null) content(shown)
                else SettingsGroup.entries.forEach { GroupRow(it, selected = false, onClick = { open = it }) }
            }
        }
    }
}

/** On a TV the list and the chosen group are side by side. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SettingsLayout(onBack: () -> Unit, content: @Composable ColumnScope.(SettingsGroup) -> Unit) {
    if (isPhone()) {
        PhoneSettingsLayout(onBack, content)
        return
    }
    var shown by rememberSaveable { mutableStateOf(SettingsGroup.LOCATION) }
    // Back from the city screen lands on the group that was open
    val firstShown = remember { shown }
    Row(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 40.dp, vertical = 24.dp),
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
                    group, selected = group == shown, onClick = { shown = group },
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

@Composable
fun MethodChoices(state: SettingsState, onChoose: (Int) -> Unit) {
    (listOf(CalculationMethods.AUTO) + CalculationMethods.names.map { (id, _) -> id }).forEach { id ->
        ChoiceRow(methodName(id, state.countryCode), selected = state.method == id, onClick = { onChoose(id) })
    }
}

/** The automatic one also says which method that is in this country. */
@Composable
fun methodName(method: Int, countryCode: String?): String =
    if (method == CalculationMethods.AUTO) {
        stringResource(
            R.string.method_auto,
            stringResource(CalculationMethods.nameOf(CalculationMethods.forCountry(countryCode)))
        )
    } else stringResource(CalculationMethods.nameOf(method))

@Composable
private fun AdhanSettings(state: SettingsState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val isPhone = isPhone()
    val openDocument = remember { ActivityResultContracts.OpenDocument() }
    val picker = rememberLauncherForActivityResult(openDocument) { uri ->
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
    PRAYER_KEYS.forEach { prayer ->
        val sound = state.sounds[prayer] ?: AdhanSound.FULL
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionRow(
                LocaleUtils.getPrayerDisplayName(context, prayer),
                { viewModel.stopAdhan(); viewModel.nextSound(prayer) },
                Modifier.weight(1f),
                // A phone is too narrow for both in one line
                subtitle = if (isPhone) soundName(sound, state.customAdhanName) else null,
                trailing = if (isPhone) null else ({
                    Text(soundName(sound, state.customAdhanName), fontSize = 15.sp, maxLines = 1)
                })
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
            val types = arrayOf("audio/*")
            val opened = !DeviceUtils.opensPlaceholder(context, openDocument.createIntent(context, types)) &&
                runCatching { picker.launch(types) }.isSuccess
            // Many TVs have no app that can pick files
            if (!opened) Toast.makeText(context, R.string.no_file_picker, Toast.LENGTH_LONG).show()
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
    PRAYER_KEYS.forEach { prayer ->
        val minutes = state.iqamaMinutes[prayer] ?: 0
        StepperRow(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer),
            if (minutes == 0) stringResource(R.string.off) else stringResource(R.string.minutes_format, "", minutes.toString()),
            onLess = { viewModel.changeIqama(prayer, -1) },
            onMore = { viewModel.changeIqama(prayer, 1) }
        )
    }
    GroupTitle(stringResource(R.string.offsets_section))
    PRAYER_KEYS.forEach { prayer ->
        val minutes = state.offsets[prayer] ?: 0
        StepperRow(
            LocaleUtils.getPrayerDisplayName(LocalContext.current, prayer),
            stringResource(R.string.minutes_format, LocaleUtils.sign(minutes), abs(minutes).toString()),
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
private fun AdhkarSettings(state: SettingsState, viewModel: SettingsViewModel) {
    Note(stringResource(R.string.adhkar_hint))
    listOf(
        Triple(DhikrKind.AFTER_ADHAN, R.string.dhikr_after_adhan, R.string.dhikr_after_adhan_sub),
        Triple(DhikrKind.MORNING, R.string.dhikr_morning, R.string.dhikr_morning_sub),
        Triple(DhikrKind.EVENING, R.string.dhikr_evening, R.string.dhikr_evening_sub),
        Triple(DhikrKind.GENERAL, R.string.dhikr_general, R.string.dhikr_general_sub)
    ).forEach { (kind, title, subtitle) ->
        ToggleRow(
            stringResource(title), stringResource(subtitle),
            kind in state.adhkar, { viewModel.setDhikr(kind, it) }
        )
    }
}

@Composable
private fun DisplaySettings(state: SettingsState, viewModel: SettingsViewModel, onDashboardClick: () -> Unit) {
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

    // The big clock is made for a TV
    if (isPhone()) return

    ScreensaverSettings()

    // Works on every TV, unlike the screensaver above, but only while this app is on screen
    GroupTitle(stringResource(R.string.display_after))
    Note(stringResource(R.string.display_after_desc))
    DISPLAY_AFTER_CHOICES.forEach { minutes ->
        ChoiceRow(
            if (minutes == 0) stringResource(R.string.off) else pluralStringResource(R.plurals.display_after_minutes, minutes, minutes.toString()),
            state.displayAfter == minutes, { viewModel.setDisplayAfter(minutes) }
        )
    }
    ActionRow(stringResource(R.string.dashboard_open_now), onDashboardClick, leading = { Icon(Icons.Default.Tv, null) })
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
        if (noPage) Note(stringResource(R.string.screensaver_no_page))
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
private fun MoreSettings(onTestClick: () -> Unit, onPolicyClick: () -> Unit) {
    // Not in the store version
    if (BuildConfig.DEBUG) ActionRow(
        stringResource(R.string.test_lab_title), onTestClick,
        subtitle = stringResource(R.string.test_lab_sub), leading = { Icon(Icons.Default.BugReport, null) }
    )
    ActionRow(stringResource(R.string.privacy_policy), onPolicyClick, leading = { Icon(Icons.Default.PrivacyTip, null) })
    Note(stringResource(R.string.data_sources))
    Note(stringResource(R.string.adhan_credit))
    Note(stringResource(R.string.chime_credit))
}
