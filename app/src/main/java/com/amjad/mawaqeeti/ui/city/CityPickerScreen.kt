package com.amjad.mawaqeeti.ui.city

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.data.city.City
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.ui.theme.Accent
import com.amjad.mawaqeeti.util.Countries
import kotlinx.coroutines.delay

private val ARABIC_KEYS = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي".map(Char::toString)
private val LATIN_KEYS = ('A'..'Z').map(Char::toString)
private const val KEYS_PER_ROW = 7

/** @param onBack null hides the back button, for the welcome screen. */
@Composable
fun CityPickerScreen(
    onBack: (() -> Unit)?,
    onSaved: () -> Unit,
    viewModel: CityPickerViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val saved: (City) -> Unit = { city ->
        val name = city.displayName(state.language)
        Toast.makeText(context, context.getString(R.string.city_saved, name), Toast.LENGTH_LONG).show()
        onSaved()
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.detect(saved)
        } else {
            Toast.makeText(context, R.string.location_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    CityPickerContent(
        state = state,
        onBack = onBack,
        onQuery = viewModel::setQuery,
        onKey = viewModel::append,
        onBackspace = viewModel::backspace,
        onSelect = { viewModel.select(it, saved) },
        onDetect = {
            if (viewModel.deviceHasLocation()) {
                // Asks only the first time; after that it answers at once
                permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                viewModel.detect(saved)
            }
        }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CityPickerContent(
    state: CityPickerState,
    onBack: (() -> Unit)?,
    onQuery: (String) -> Unit,
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onSelect: (City) -> Unit,
    onDetect: () -> Unit
) {
    val busy = searchIsShown(state)
    if (isPhone()) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PickerTitle(onBack)
            QueryField(state.query, busy, onQuery)
            Results(state, onSelect, onDetect, Modifier.weight(1f))
        }
        return
    }
    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 28.dp)
            .onPreviewKeyEvent { typeFromKeyboard(it, onKey, onBackspace) },
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        // Coming back from the cities leads to the key that was used last, not to the back button
        Column(Modifier.width(430.dp).focusRestorer().focusGroup()) {
            PickerTitle(onBack)
            Spacer(Modifier.height(12.dp))
            QueryBox(state.query, busy)
            Spacer(Modifier.height(10.dp))
            LetterKeys(state.language, onKey, onBackspace, onClear = { onQuery("") })
        }
        Results(state, onSelect, onDetect, Modifier.weight(1f))
    }
}

/** Remotes with letters and USB keyboards type letters directly. */
private fun typeFromKeyboard(event: KeyEvent, onKey: (String) -> Unit, onBackspace: () -> Unit): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    if (event.key == Key.Backspace) {
        onBackspace()
        return true
    }
    val char = event.utf16CodePoint
    if (char == 0 || !Character.isLetter(char)) return false
    onKey(String(Character.toChars(char)))
    return true
}

@Composable
private fun PickerTitle(onBack: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconAction(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(
                stringResource(R.string.choose_city),
                color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold
            )
            Text(stringResource(R.string.choose_city_hint), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        }
    }
}

/**
 * Whether to show that a search is running. A search is often too fast to notice, so this stays
 * on a little longer. The results never wait for it.
 */
@Composable
private fun searchIsShown(state: CityPickerState): Boolean {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(state.query, state.searched) {
        shown = state.query.isNotBlank()
        if (state.searched) {
            delay(600)
            shown = false
        }
    }
    return shown
}

/** For phones, which have a good keyboard of their own. */
@Composable
private fun QueryField(query: String, busy: Boolean, onQuery: (String) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    // Its own copy, because the text from the state comes back too late for quick typing
    var text by rememberSaveable { mutableStateOf(query) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; onQuery(it) },
        placeholder = { Text(stringResource(R.string.search_city_placeholder)) },
        trailingIcon = if (busy) ({ LoadingDots(Modifier.padding(end = 12.dp), Accent) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
            cursorColor = Accent,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
            unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
        )
    )
}

@Composable
private fun QueryBox(query: String, busy: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp) // Arabic letters are taller, and the keys below must not move
            .border(2.dp, if (busy) Accent else Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = query.ifEmpty { stringResource(R.string.search_city_placeholder) },
            color = Color.White.copy(alpha = if (query.isEmpty()) 0.6f else 1f),
            fontSize = 20.sp,
            maxLines = 1,
            // Arabic starts on the right in the English app too
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
            modifier = Modifier.weight(1f)
        )
        if (busy) LoadingDots(color = Accent)
    }
}

/**
 * Our own keys, because the TV's keyboard covers the results, and on many TVs has no Arabic.
 */
@Composable
private fun LetterKeys(
    language: String,
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    // Null until the user switches, so the letters follow the app's language when that changes
    var switchedTo by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val arabic = switchedTo ?: (language == "ar")
    val rows = (if (arabic) ARABIC_KEYS else LATIN_KEYS).chunked(KEYS_PER_ROW)

    Column {
        rows.forEachIndexed { rowIndex, row ->
            Row {
                row.forEachIndexed { index, letter ->
                    val modifier = Modifier.weight(1f).height(56.dp)
                    LetterKey(
                        letter, { onKey(letter) },
                        if (rowIndex == 0 && index == 0) modifier.initialFocus() else modifier
                    )
                }
                val missing = KEYS_PER_ROW - row.size
                if (missing > 0) Spacer(Modifier.weight(missing.toFloat()))
            }
        }
        Row {
            LetterKey(stringResource(R.string.key_space), { onKey(" ") }, Modifier.weight(2f).height(56.dp))
            Pressable(
                { switchedTo = !arabic }, Modifier.weight(2f).height(56.dp),
                shape = RoundedCornerShape(12.dp), focusedScale = 1.1f, contentPadding = PaddingValues(0.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (arabic) R.string.key_to_english else R.string.key_to_arabic),
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                }
            }
            LetterKey(stringResource(R.string.key_clear), onClear, Modifier.weight(2f).height(56.dp))
            Pressable(onBackspace, Modifier.weight(1f).height(56.dp), contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.key_backspace), Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun LetterKey(label: String, onClick: () -> Unit, modifier: Modifier) {
    Pressable(
        onClick, modifier,
        shape = RoundedCornerShape(12.dp), focusedScale = 1.1f, contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Results(
    state: CityPickerState,
    onSelect: (City) -> Unit,
    onDetect: () -> Unit,
    modifier: Modifier
) {
    val searching = state.query.isNotBlank()
    val cities = if (searching) state.results else state.nearby.ifEmpty { state.suggestions }

    val firstCity = remember { FocusRequester() }
    // From the keys, the remote would land on the city that happens to be next to the key, but the
    // first result is the best one. The requester may only be used while a city has it.
    val toFirstCity = searching && cities.isNotEmpty()

    Column(
        modifier
            .focusProperties { enter = { if (toFirstCity) firstCity else FocusRequester.Default } }
            .focusGroup()
            .verticalScroll(rememberScrollState())
    ) {
        if (!searching) {
            ActionRow(
                stringResource(if (state.detecting) R.string.detecting_location else R.string.get_current_location),
                onDetect,
                subtitle = stringResource(
                    when {
                        state.detectFailed -> R.string.detect_failed
                        else -> R.string.get_current_location_sub
                    }
                ),
                leading = { Icon(Icons.Default.MyLocation, null) },
                trailing = if (state.detecting) ({ LoadingDots() }) else null
            )
        }
        val heading = when {
            !searching && state.nearby.isNotEmpty() -> R.string.nearby_cities
            !searching && cities.isNotEmpty() -> R.string.suggested_cities
            searching && cities.isNotEmpty() -> R.string.results
            state.searched -> R.string.no_city_found
            searching -> R.string.searching
            else -> null
        }
        if (heading != null) {
            Text(
                stringResource(heading), Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                color = Accent, fontSize = 16.sp
            )
        }
        cities.forEachIndexed { index, city ->
            ActionRow(
                title = city.displayName(state.language),
                subtitle = listOfNotNull(
                    Countries.displayName(city.countryCode, state.language),
                    city.name.takeIf { it != city.displayName(state.language) }
                ).joinToString(" · "),
                onClick = { onSelect(city) },
                modifier = if (index == 0) Modifier.focusRequester(firstCity) else Modifier
            )
        }
    }
}
