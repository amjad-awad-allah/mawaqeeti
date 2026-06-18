package com.amjad.mawaqeeti.ui.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.util.LocaleUtils
import com.amjad.mawaqeeti.widget.PrayerWidgetReceiver
import com.example.lavalamp.LavaContainerMode
import com.example.lavalamp.LavaLamp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val city by viewModel.selectedCity.collectAsState()
    val country by viewModel.selectedCountry.collectAsState()
    val method by viewModel.selectedMethod.collectAsState()
    val lavaMode by viewModel.lavaMode.collectAsState()
    val languageCode by viewModel.languageCode.collectAsState()

    val fOff by viewModel.fajrOffset.collectAsState()
    val dOff by viewModel.dhuhrOffset.collectAsState()
    val aOff by viewModel.asrOffset.collectAsState()
    val mOff by viewModel.maghribOffset.collectAsState()
    val iOff by viewModel.ishaOffset.collectAsState()

    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val adhanEnabled by viewModel.adhanEnabled.collectAsState()

    var tempCity by remember(city) { mutableStateOf(city) }
    var tempCountry by remember(country) { mutableStateOf(country) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val searchSuggestions by viewModel.searchSuggestions.collectAsState()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsState()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            Toast.makeText(context, context.getString(R.string.detecting_location), Toast.LENGTH_SHORT).show()
            viewModel.detectCurrentLocation(
                onSuccess = { resolvedCity, resolvedCountry ->
                    tempCity = resolvedCity
                    tempCountry = resolvedCountry
                    viewModel.updateLocation(resolvedCity, resolvedCountry, method)
                    Toast.makeText(
                        context,
                        context.getString(R.string.location_success, resolvedCity, resolvedCountry),
                        Toast.LENGTH_LONG
                    ).show()
                },
                onError = { error ->
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }
            )
        } else {
            Toast.makeText(context, context.getString(R.string.location_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF03070C))) {
        // Subtle Background Animation
        LavaLamp(
            containerMode = LavaContainerMode.AMBIENT_BACKGROUND,
            modifier = Modifier.fillMaxSize().alpha(0.2f),
            speed = 0.15f
        )

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                    title = { Text(stringResource(R.string.settings_title), color = Color.White, fontWeight = FontWeight.ExtraBold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = Color.White)
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Location Section
                SettingsSection(title = stringResource(R.string.location_section), icon = Icons.Default.LocationOn) {
                    ModernTextField(
                        value = tempCity,
                        onValueChange = {
                            tempCity = it
                            viewModel.searchCities(it)
                        },
                        label = stringResource(R.string.city_label),
                        trailingIcon = {
                            if (isDetectingLocation) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF64FFDA),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                TvFriendlyIconButton(
                                    onClick = {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    icon = Icons.Default.MyLocation,
                                    contentDescription = stringResource(R.string.get_current_location)
                                )
                            }
                        }
                    )

                    // Autocomplete Suggestions List with Focus Highlighting
                    if (searchSuggestions.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
                            color = Color(0xFF0D1B2A).copy(alpha = 0.95f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column {
                                searchSuggestions.forEach { suggestion ->
                                    val suggestionInteractionSource = remember { MutableInteractionSource() }
                                    val isSuggestionFocused by suggestionInteractionSource.collectIsFocusedAsState()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(
                                                interactionSource = suggestionInteractionSource,
                                                indication = LocalIndication.current
                                            ) {
                                                tempCity = suggestion.city
                                                tempCountry = suggestion.country
                                                viewModel.clearSuggestions()
                                                focusManager.clearFocus()
                                            }
                                            .background(
                                                if (isSuggestionFocused) Color(0xFF64FFDA).copy(alpha = 0.2f) else Color.Transparent
                                            )
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            null,
                                            tint = if (isSuggestionFocused) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = suggestion.displayName,
                                            color = if (isSuggestionFocused) Color(0xFF64FFDA) else Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSuggestionFocused) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    ModernTextField(
                        value = tempCountry,
                        onValueChange = { tempCountry = it },
                        label = stringResource(R.string.country_label)
                    )
                    Spacer(Modifier.height(16.dp))
                    
                    TvFriendlyButton(
                        onClick = { 
                            viewModel.updateLocation(tempCity, tempCountry, method)
                            viewModel.clearSuggestions()
                            focusManager.clearFocus()
                        },
                        text = stringResource(R.string.save_changes),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                }

                // Offsets Section
                SettingsSection(title = stringResource(R.string.offsets_section), icon = Icons.Default.Schedule) {
                    OffsetItem(stringResource(R.string.prayer_fajr), fOff) { viewModel.updateOffset("Fajr", it) }
                    OffsetItem(stringResource(R.string.prayer_dhuhr), dOff) { viewModel.updateOffset("Dhuhr", it) }
                    OffsetItem(stringResource(R.string.prayer_asr), aOff) { viewModel.updateOffset("Asr", it) }
                    OffsetItem(stringResource(R.string.prayer_maghrib), mOff) { viewModel.updateOffset("Maghrib", it) }
                    OffsetItem(stringResource(R.string.prayer_isha), iOff) { viewModel.updateOffset("Isha", it) }
                }

                // Performance Section
                SettingsSection(title = stringResource(R.string.performance_section), icon = Icons.Default.AutoAwesome) {
                    val modes = listOf("FULL", "BALANCED", "BATTERY_SAVER")
                    modes.forEach { mode ->
                        val isSelected = lavaMode == mode
                        TvFriendlySelectableRow(
                            selected = isSelected,
                            onClick = { viewModel.setLavaMode(mode) },
                            modifier = Modifier.fillMaxWidth().height(56.dp).padding(vertical = 4.dp)
                        ) { isFocused ->
                            RadioButton(
                                selected = isSelected,
                                onClick = { viewModel.setLavaMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Color(0xFF64FFDA),
                                    unselectedColor = Color.White.copy(alpha = 0.6f)
                                )
                            )
                            Text(
                                text = when(mode) {
                                    "FULL" -> stringResource(R.string.mode_full)
                                    "BALANCED" -> stringResource(R.string.mode_balanced)
                                    else -> stringResource(R.string.mode_saver)
                                },
                                color = if (isFocused || isSelected) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.7f),
                                fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }

                // Notifications Section
                SettingsSection(title = stringResource(R.string.notifications_section), icon = Icons.Default.Notifications) {
                    ToggleSettingItem(
                        title = stringResource(R.string.enable_notifications),
                        subtitle = stringResource(R.string.enable_notifications_sub),
                        checked = notificationsEnabled,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                    Spacer(Modifier.height(12.dp))
                    ToggleSettingItem(
                        title = stringResource(R.string.enable_adhan),
                        subtitle = stringResource(R.string.enable_adhan_sub),
                        checked = adhanEnabled,
                        onCheckedChange = { viewModel.setAdhanEnabled(it) }
                    )
                }

                // Widget Management Section
                SettingsSection(title = stringResource(R.string.widget_section), icon = Icons.Default.Widgets) {
                    Text(
                        stringResource(R.string.widget_desc),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    TvFriendlyButton(
                        onClick = { requestPinAppWidget(context) },
                        text = stringResource(R.string.add_widget),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                }

                // Language Section
                SettingsSection(title = stringResource(R.string.language_section), icon = Icons.Default.Language) {
                    Text(
                        stringResource(R.string.language_restart_note),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    listOf("en" to stringResource(R.string.language_english),
                           "ar" to stringResource(R.string.language_arabic)).forEach { (code, label) ->
                        val isSelected = languageCode == code
                        TvFriendlySelectableRow(
                            selected = isSelected,
                            onClick = {
                                viewModel.setLanguageCode(code)
                                LocaleUtils.restartApp(context)
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp).padding(vertical = 4.dp)
                        ) { isFocused ->
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    viewModel.setLanguageCode(code)
                                    LocaleUtils.restartApp(context)
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = Color(0xFF64FFDA),
                                    unselectedColor = Color.White.copy(alpha = 0.6f)
                                )
                            )
                            Text(
                                text = label,
                                color = if (isFocused || isSelected) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.7f),
                                fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color(0xFF64FFDA).copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(text = title, color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White.copy(alpha = 0.05f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.05f))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                content()
            }
        }
    }
}

@Composable
fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = if (isFocused) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.4f)) },
        trailingIcon = trailingIcon,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        interactionSource = interactionSource,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
            focusedBorderColor = Color(0xFF64FFDA),
            unfocusedContainerColor = Color.White.copy(alpha = 0.02f),
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            cursorColor = Color(0xFF64FFDA),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        )
    )
}

@Composable
fun TvFriendlyButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isFocused) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.08f),
            contentColor = if (isFocused) Color.Black else Color.White
        ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isFocused) 2.dp else 1.dp,
            color = if (isFocused) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.05f)
        ),
        modifier = modifier
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun TvFriendlyIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    
    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .background(
                if (isFocused) Color(0xFF64FFDA) else Color.White.copy(alpha = 0.05f),
                CircleShape
            )
            .border(
                if (isFocused) 2.dp else 0.dp,
                Color(0xFF64FFDA),
                CircleShape
            )
            .size(38.dp)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (isFocused) Color.Black else Color(0xFF64FFDA),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun TvFriendlySelectableRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(isFocused: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        color = when {
            isFocused -> Color(0xFF64FFDA).copy(alpha = 0.2f)
            selected -> Color(0xFF64FFDA).copy(alpha = 0.1f)
            else -> Color.Transparent
        },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isFocused) 2.dp else if (selected) 1.dp else 0.dp,
            color = if (isFocused) Color(0xFF64FFDA) else if (selected) Color(0xFF64FFDA).copy(alpha = 0.3f) else Color.Transparent
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content(isFocused)
        }
    }
}

@Composable
fun OffsetItem(label: String, value: Int, onUpdate: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TvFriendlyIconButton(
                onClick = { onUpdate(value - 1) },
                icon = Icons.Default.Remove,
                contentDescription = "-"
            )
            
            Text(
                text = stringResource(R.string.minutes_format, if (value >= 0) "+" else "", value),
                modifier = Modifier.padding(horizontal = 16.dp),
                color = if (value != 0) Color(0xFF64FFDA) else Color.White,
                fontWeight = FontWeight.Bold
            )
            
            TvFriendlyIconButton(
                onClick = { onUpdate(value + 1) },
                icon = Icons.Default.Add,
                contentDescription = "+"
            )
        }
    }
}

@Composable
fun ToggleSettingItem(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current) {
                onCheckedChange(!checked)
            }
            .border(
                width = if (isFocused) 2.dp else 0.dp,
                color = if (isFocused) Color(0xFF64FFDA) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .background(
                color = if (isFocused) Color.White.copy(alpha = 0.05f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF64FFDA),
                checkedTrackColor = Color(0xFF64FFDA).copy(alpha = 0.3f),
                uncheckedThumbColor = Color.White.copy(alpha = 0.6f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.1f)
            )
        )
    }
}

fun requestPinAppWidget(context: Context) {
    val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
    val myProvider = ComponentName(context, PrayerWidgetReceiver::class.java)

    if (appWidgetManager.isRequestPinAppWidgetSupported) {
        appWidgetManager.requestPinAppWidget(myProvider, null, null)
    } else {
        Toast.makeText(context, context.getString(R.string.widget_not_supported), Toast.LENGTH_SHORT).show()
    }
}
