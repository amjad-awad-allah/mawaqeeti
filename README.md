<div align="center">

# 🕌 Adhan TV · أذان التلفاز

**Prayer times, a full-screen adhan and a living display for Android TV, with a simple version for phones.**

![Android TV and phones 7.0+](https://img.shields.io/badge/Android%20TV%20%26%20phones-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
[![Background: LavaLamp](https://img.shields.io/badge/Background-LavaLamp-DB2777)](https://github.com/amjad-awad-allah/LavaLampCompose)
![Languages: English and Arabic](https://img.shields.io/badge/Languages-English%20%7C%20Arabic-E08A1E)

<img src="docs/media/demo.gif" width="800" alt="The home screen, the display mode and the full-screen adhan, over a moving lava lamp background">

[Watch the full demo](docs/media/demo.mp4) · [Features](#features) · [LavaLamp background](#lavalamp-background) · [Getting started](#getting-started) · [TV setup](#tv-setup)

</div>

## About

Adhan TV turns the TV in your living room into a prayer clock. It shows today's prayer times for your city, reminds you before each prayer, and opens a full-screen adhan when the time comes, even from standby on TVs that allow it. It is made for the remote control, in English and Arabic, with no accounts, ads or usage statistics.

## Screenshots

<table>
  <tr>
    <td width="50%"><img src="docs/media/adhan.png" alt="Full-screen adhan for Maghrib with the iqama countdown"><br><b>Full-screen adhan</b>, with the time left to the iqama</td>
    <td width="50%"><img src="docs/media/display.png" alt="Display mode with the clock, the Gregorian and Hijri dates and the prayer times"><br><b>Display mode</b>, an always-on clock with adhkar</td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/media/ramadan.png" alt="Home screen in Ramadan with the imsak and iftar times"><br><b>Ramadan</b>, with imsak and iftar</td>
    <td width="50%"><img src="docs/media/home-arabic.png" alt="Home screen in Arabic, laid out from right to left"><br><b>Arabic</b>, laid out from right to left</td>
  </tr>
</table>

## Features

**Prayer times**
- Times for the exact coordinates of your city, from the [Aladhan API](https://aladhan.com/prayer-times-api)
- 23 calculation methods, picked by country or by hand, and a minute adjustment for each prayer
- Offline search in about 69,000 cities, by English name and, for many of them, by Arabic name
- The next 30 days are stored, so the times stay right without internet
- Clear notices when there is no internet, or when the TV's date or time zone is wrong

**Adhan and reminders**
- A full-screen adhan at prayer time, and one reminder 15 minutes before it
- A sound for each prayer: full adhan, short tone, silent, or your own recording
- An iqama countdown and alert, with the minutes you set for each prayer
- Imsak and iftar times in Ramadan, and a reminder before the Friday prayer
- Alarms that are set again after a restart, an app update or a clock change

**Display**
- A display mode with the clock, Gregorian and Hijri dates, countdown and prayer times
- The same picture as a TV screensaver
- Silent adhkar for the time of day: after the adhan, morning, evening and general
- Content that moves slightly every minute, to help prevent burn-in

**On phones and tablets**
- One page with the countdown, today's times, the Hijri date and the adhkar, and the same settings
- The adhan as a notification, and as a full screen while the phone is locked
- No sound while the phone is on silent or vibrate
- The display mode and the screensaver are for TVs only

## LavaLamp background

The moving liquid behind every main screen is drawn by **[LavaLamp for Jetpack Compose](https://github.com/amjad-awad-allah/LavaLampCompose)**, an open-source library by the same author. Its blobs rise, melt together and part again.

Adhan TV adapts it to the TV:

- **Colors:** its own palette of turquoise, blue, violet, rose and amber
- **Motion:** a calm rise, in which some blobs meet and melt together while others stay alone
- **Performance:** drawn at half the resolution, and with fewer blobs at 30 frames a second on devices with little memory
- **Choice:** full, balanced, or a still background, under **Settings → Language & Display**

See [`AppBackground.kt`](app/src/main/java/com/amjad/mawaqeeti/ui/components/AppBackground.kt) for the setup, and the [library's page](https://github.com/amjad-awad-allah/LavaLampCompose) to use it in your own app.

## Getting started

You need Android Studio Ladybug or newer, JDK 17, and a TV, phone or emulator with Android 7.0 (API 24) or newer.

```bash
git clone https://github.com/amjad-awad-allah/mawaqeeti.git
cd mawaqeeti
./gradlew installDebug
```

Run the unit tests with:

```bash
./gradlew :app:testDebugUnitTest
```

**On Windows**, turn on network (ADB) debugging on the TV and run `run-on-tv.bat`. It finds the devices on your network, builds and installs the app, and grants the permissions that some TVs have no settings page for. It needs the Android SDK, which Android Studio downloads on first launch.

## TV setup

The welcome screen asks for what the app needs. TVs differ, so these details can help:

| Topic | What to know |
|---|---|
| **Full-screen adhan** | Allow **Display over other apps**. Without it, Android 10 and newer keep the adhan screen from opening by itself. |
| **Standby** | The adhan turns a sleeping TV on; reminders and the iqama do not. Confirmed on a TCL TV with Android 12; other models may differ. A TV that is fully off cannot be woken by an app. |
| **After a power cut** | The app comes back about a minute after the TV starts. TCL TVs need **Allow app to auto-start** and **Allow app associative start**. |
| **Screensaver** | Choose Adhan TV in the TV's screensaver settings. If the TV does not offer that, let the display mode open by itself after 5, 10 or 30 minutes, under **Settings → Language & Display**. |
| **Kids' profile** | There is no adhan while a Google TV kids' profile is open, because Google TV suspends the app. |

To check the alerts on your TV, install it with `run-on-tv.bat` and open the test lab under **Settings → More**. The store version does not have it.

## Built with

| Area | Technology |
|---|---|
| UI | Jetpack Compose, [LavaLamp](https://github.com/amjad-awad-allah/LavaLampCompose) |
| Architecture | MVVM with repositories, Hilt, Coroutines and Flow |
| Data | Retrofit, Gson, Jetpack DataStore |
| Alerts | AlarmManager, a foreground service with audio focus, WorkManager for the daily refresh |
| Screensaver | `DreamService` drawn with Compose |

## Privacy and data sources

The app shows its privacy policy on first launch and continues only once you accept it. Location is optional, approximate, and asked for only when you use it.

- **Prayer times:** [Aladhan API](https://aladhan.com/prayer-times-api)
- **Location from the internet:** [ipwho.is](https://ipwho.is/), only when you ask for your location and the TV does not know it
- **Adhan:** [«أذان يلملم شتات قلبك بالأداء الذي لا ينسى للشيخ ناصر القطامي»](https://www.youtube.com/watch?v=tANcNdcM2VE) by Sheikh Nasser Al Qatami, licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), shortened and converted to MP3
- **Reminder tone:** [Notification Chime](https://freesound.org/people/sirkoto51/sounds/449547/) by sirkoto51, licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), converted to MP3 and made quieter
- **Cities:** [GeoNames](https://www.geonames.org/), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) and adapted for this app

## Contributing

Pull requests are welcome. For larger changes, please open an issue first.

---

## Author

Amjad Awadallah: [GitHub](https://github.com/amjad-awad-allah) · [LinkedIn](https://www.linkedin.com/in/amjad-awad-allah) · [amjadawadallah.com](https://amjadawadallah.com/) · amjad.awadallah93@gmail.com

