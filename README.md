# Adhan TV 🕌

> **A smart, modern prayer companion, designed for Android TV.**

Adhan TV (أذان التلفاز) delivers precise daily prayer times, a reminder before each prayer, a full-screen Adhan experience, and a prayer times screensaver — all wrapped in a stunning glassmorphism UI.

![Platform](https://img.shields.io/badge/Platform-Android%20TV-brightgreen?style=for-the-badge&logo=android)
![Language](https://img.shields.io/badge/Language-Kotlin-blue?style=for-the-badge&logo=kotlin)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-navy?style=for-the-badge&logo=jetpackcompose)
![Multilingual](https://img.shields.io/badge/Languages-English%20%7C%20Arabic-orange?style=for-the-badge)

---

## ✨ Key Features

### 🕌 Prayer Times

| Feature | Description |
|---|---|
| 📍 **Global Prayer Times** | Powered by the Aladhan API, fetched for the exact coordinates of your city |
| 🧮 **Calculation Methods** | 23 methods, picked automatically by country or chosen by hand |
| 🔎 **Offline City Search** | About 69,000 cities, searchable by English name, and by Arabic name for many of them, with an on-screen letter keyboard |
| 🧭 **Location Detection** | Optional. The permission, for the approximate location only, is requested when you use it |
| 🌅 **Sunrise & Adjustments** | Sunrise on the home screen, in the display mode and in the screensaver, plus a manual minute adjustment for each prayer |
| 📶 **Honest Status** | A notice when there is no internet, also when only the router is on. It says what that means for the times (right until which day, from an earlier day, a week old, the clocks have changed, still for the previous city or method) and when they were last updated. Also a warning when the TV's date is wrong, and when the TV's time zone is not the one of your city or the sun does not rise or set there |

### 🔔 Adhan & Reminders

| Feature | Description |
|---|---|
| 📺 **Full-screen Adhan** | The Adhan screen opens by itself at prayer time |
| ⏰ **Reminder** | One reminder 15 minutes before each prayer: a short chime and a message on the screen |
| 🎙️ **Sound per Prayer** | Full Adhan, short tone, silent, or your own recording from the device or a USB stick |
| ⏳ **Iqama Countdown** | Set the minutes for each prayer; shown on the home and Adhan screens |
| 🌙 **Ramadan Mode** | Imsak and iftar times, shown automatically in Ramadan, always, or never |
| 📿 **Adhkar** | A silent card on the home screen, in the display mode and in the screensaver with adhkar for the time of day: between adhan and iqama, morning, evening and general; each kind can be turned off |
| 🕋 **Friday Reminder** | A special reminder one hour before the Friday prayer |
| 🔁 **Self-Renewing Alarms** | Rescheduled after a reboot, an app update, or a clock or time zone change |

### 🎨 Display

| Feature | Description |
|---|---|
| 🖥️ **Display Mode** | Always-on clock, Gregorian and Hijri dates, next-prayer countdown and prayer times, with Lava Lamp, time-of-day and dark backgrounds, shifting slightly every minute to help prevent burn-in |
| 💤 **TV Screensaver** | The same picture as the display mode while the TV is idle, with the background you chose there; darker, and moving further every minute to help prevent burn-in |
| ⏱️ **Opens by Itself** | Optional. The display mode opens after 5, 10 or 30 minutes without the remote, while the app is open |
| 🌊 **Aurora UI** | Dynamic Lava Lamp background, drawn lighter on low-memory devices, or a still one if you prefer |
| 🎮 **Remote Friendly** | The selected button is clearly highlighted when using the remote |
| 🌍 **Bilingual** | Full English & Arabic support with auto RTL/LTR layout |
| 👋 **Welcome Setup** | Language, privacy policy, city, calculation method, permissions and a sound check on first launch |
| 🧪 **Test Lab** | See whether the next alert is set, and try every alert, from **Settings → More** |

---

## 🛠️ Tech Stack

- **Architecture:** MVVM + Repository Pattern
- **Dependency Injection:** Hilt (Dagger)
- **UI Framework:** Jetpack Compose + [LavaLampCompose](https://github.com/amjad-awad-allah/LavaLampCompose)
- **Storage:** Jetpack DataStore (Preferences)
- **Async:** Kotlin Coroutines & Flow
- **Network:** Retrofit + Gson (Aladhan API)
- **Alarms:** AlarmManager with `setAlarmClock` for the Adhan and its reminder, and `setExactAndAllowWhileIdle` for the iqama, the Friday reminder and a silent alarm that gets a TV in standby ready
- **Adhan Playback:** Foreground service with audio focus
- **Daily Refresh:** WorkManager
- **Screensaver:** `DreamService` drawn with Compose

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug or newer
- JDK 17
- Android TV 7.0+ (API 24) device or emulator

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Install on a TV
```bash
./gradlew installDebug
```

### Install on a TV from Windows
Turn on network (ADB) debugging on the TV, then run `run-on-tv.bat` from the project folder. It lists the devices on your network, builds and installs the app on the one you choose, and grants the permissions that some TVs have no settings page for. It needs the Android SDK, which Android Studio downloads on first launch.

---

## 📱 Language Support

The app starts in your device language (Arabic or English). Switch between **English** and **Arabic** from **Settings → Language & Display**.  
The app automatically applies the correct text direction:
- **English** → Left-to-Right (LTR)
- **Arabic** → Right-to-Left (RTL)

---

## 📺 Android TV Notes

### Full-screen Adhan
For the full-screen Adhan to appear automatically on TV, grant the **"Display over other apps"** permission when prompted on first launch. Without this, Android 10 and newer restrict opening the screen from the background.

### Waking from standby
At prayer time the Adhan turns a sleeping TV on. Reminders and the iqama do not. This has been confirmed on a TCL TV with Android 12; other models may differ. A TV that is fully powered off cannot be woken by an app.

### Always running
The app stays running in the background, so that the TV does not miss an Adhan. After a power cut it comes back by itself, about a minute after the TV has started. TCL TVs need two switches for this, **"Allow app to auto-start"** and **"Allow app associative start"**. The app asks for them, and `run-on-tv.bat` sets them.

### Kids' profile
While a Google TV kids' profile is open, there is no Adhan, because Google TV suspends the app.

### Screensaver
Open **Settings → Language & Display → TV Screensaver** and choose Adhan TV in the TV's screensaver settings. Some TVs do not allow other screensavers. On those, let the display mode open by itself instead, from the same page of the settings. For testing, you can also run `run-on-tv.bat` once. If the TV accepts the permission it grants, a switch appears in the same place.

---

## 🌐 Internet & Data

The app shows its privacy policy on first launch and continues only once you accept it. You can read it again under **Settings → More**. There are no accounts, ads or usage statistics.

Prayer times are fetched from the internet and stored. When there is no connection, the app keeps using the last stored times, and tells you when they were last updated and how far off they may be. The times of the next 30 days are stored and renewed every day, so they stay right during an outage. A new city or method needs internet.

- **Prayer times:** [Aladhan API](https://aladhan.com/prayer-times-api)
- **Location from the internet:** [ipwho.is](https://ipwho.is/), only when you ask for your location and the TV does not know it
- **City data:** [GeoNames](https://www.geonames.org/), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) and adapted for this app

---

## 🤝 Contributing

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change.

---

*Built with ❤️ by **Amjad** — may it never let you miss a prayer.* 🤲
