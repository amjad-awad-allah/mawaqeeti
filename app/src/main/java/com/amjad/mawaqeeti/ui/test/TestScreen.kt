package com.amjad.mawaqeeti.ui.test

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amjad.mawaqeeti.R
import com.amjad.mawaqeeti.notification.AlarmPlanner
import com.amjad.mawaqeeti.notification.AlarmReceiver
import com.amjad.mawaqeeti.notification.NotificationScheduler
import com.amjad.mawaqeeti.ui.components.*
import com.amjad.mawaqeeti.util.LocaleUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    // Many TVs cut off the edge of the picture
    val edge = if (LocalConfiguration.current.screenWidthDp >= 600) 28.dp else 0.dp

    Scaffold(
        modifier = Modifier.background(Color(0xFF0A0E14)).padding(horizontal = edge, vertical = edge / 2),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.test_lab_title), Modifier.padding(start = 10.dp), fontSize = 18.sp) },
                navigationIcon = {
                    IconAction(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack, Modifier.initialFocus())
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0A0E14),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = Color(0xFF0A0E14)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TestSection(
                title = stringResource(R.string.lab_now),
                description = stringResource(R.string.lab_now_sub)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallTestButton(stringResource(R.string.lab_now_adhan), Modifier.weight(1f)) { triggerTestAlarm(context, "Fajr", 0) }
                SmallTestButton(stringResource(R.string.lab_now_hour_late), Modifier.weight(1f)) { triggerTestAlarm(context, "Dhuhr", 0, System.currentTimeMillis() - 3600000) }
                SmallTestButton(stringResource(R.string.lab_now_two_minutes_late), Modifier.weight(1f)) { triggerTestAlarm(context, "Asr", 0, System.currentTimeMillis() - 120000) }
            }

            Divider(color = Color.White.copy(alpha = 0.1f))

            TestSection(
                title = stringResource(R.string.lab_later),
                description = stringResource(R.string.lab_later_sub)
            )

            TestButton(
                text = stringResource(R.string.lab_adhan_10s),
                icon = Icons.Default.Timer,
                onClick = { scheduleTestAlarm(context, "Maghrib", 0, 10) }
            )

            TestButton(
                text = stringResource(R.string.lab_iqama_10s),
                icon = Icons.Default.Timer,
                onClick = { scheduleTestAlarm(context, "Maghrib", AlarmPlanner.IQAMA, 10) }
            )

            TestButton(
                text = stringResource(R.string.lab_reminder_15_10s),
                icon = Icons.Default.Timer,
                onClick = { scheduleTestAlarm(context, "Isha", 15, 10) }
            )

            TestButton(
                text = stringResource(R.string.lab_adhan_9m),
                icon = Icons.Default.Timer,
                onClick = { scheduleTestAlarm(context, "Dhuhr", 0, 540) }
            )

            TestButton(
                text = stringResource(R.string.lab_adhan_30m),
                icon = Icons.Default.Timer,
                onClick = {
                    NotificationScheduler(context.applicationContext).scheduleStandbyTest("Asr", 30)
                    Toast.makeText(context, R.string.lab_adhan_30m_done, Toast.LENGTH_SHORT).show()
                }
            )

            TestButton(
                text = stringResource(R.string.lab_reminder_60_10s),
                icon = Icons.Default.Timer,
                onClick = { scheduleTestAlarm(context, "Fajr", 60, 10) }
            )

            Divider(color = Color.White.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 8.dp))

            Text(
                stringResource(R.string.lab_tip),
                color = Color(0xFF64FFDA).copy(alpha = 0.7f),
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun TestSection(title: String, description: String) {
    Column {
        Text(title, color = Color(0xFF64FFDA), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Color.Gray, fontSize = 13.sp)
    }
}

@Composable
fun TestButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    ActionRow(text, onClick, leading = { Icon(icon, contentDescription = null) })
}

@Composable
fun SmallTestButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    TextAction(text, onClick, modifier, fontSize = 14)
}

private fun triggerTestAlarm(context: Context, prayerKey: String, minutesBefore: Int, scheduledTime: Long = System.currentTimeMillis()) {
    context.sendBroadcast(AlarmReceiver.intent(context, prayerKey, minutesBefore, scheduledTime))
}

private fun scheduleTestAlarm(context: Context, prayerKey: String, minutesBefore: Int, secondsDelayed: Int) {
    NotificationScheduler(context.applicationContext).scheduleTest(prayerKey, minutesBefore, secondsDelayed)
    val prayer = LocaleUtils.getPrayerDisplayName(context, prayerKey)
    Toast.makeText(context, context.getString(R.string.test_alarm_scheduled, prayer, secondsDelayed.toString()), Toast.LENGTH_SHORT).show()
}
