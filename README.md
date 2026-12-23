# Move Smooth

Door-to-door trip planning and guidance for Android. It mixes walking, ride-hail, train, BART and bus, then walks you through the trip one step at a time.

With a Google Maps key, routes, timetables and driving times are real. Without one, the app shows sample times. Ride prices are always estimates, and live delays are not connected yet.

## Run it

**Android Studio:** open this folder, let it sync, then press Run. Needs a phone or emulator on Android 8.0 or later.

**No computer set up for Android:** push this folder to a GitHub repository. The included workflow runs the tests and builds an installable APK. Find it under Actions > Build > Artifacts.

**Command line:** `./gradlew :core:test :app:assembleDebug`

To credit rides to your own Uber developer app, add `UBER_CLIENT_ID=...` to `~/.gradle/gradle.properties`.

## Use real routes

1. In Google Cloud, create a project, turn on billing, and enable **Routes API**.
2. Create an API key and restrict it to Routes API.
3. Set a daily request limit on Routes API, such as 200. A search makes at most seven requests.
4. Paste the key into the app under Settings.

Never put the key in this repository. The app keeps it only on the phone.

## Where things are

| Folder | What it holds |
| --- | --- |
| `core/model` | Places, legs, plans, prices |
| `core/port` | Interfaces for everything outside: routes, live data, location, storage |
| `core/planning` | Builds timed plans and ranks them |
| `core/tracking` | Trip rules: what step you are on, what to do next, delays, missed connections |
| `core/booking` | Ride providers |
| `core/google` | Real routes from Google, joined into mixed trips |
| `core/sample` | Built-in Bay Area network and simulated delays |
| `app/data` | Android versions of location, address search, storage and opening other apps |
| `app/trip` | Background tracking, notifications and leave alarms |
| `app/ui` | Screens |
| `app/AppContainer.kt` | Where interfaces are matched to implementations |

`core` has no Android code, so it can be shared with an iOS app through Kotlin Multiplatform.

## Common changes

- **Live delays:** write a `LiveFeed` and swap it in `AppContainer`.
- **How options are ranked:** edit the weights at the bottom of `PlanRanker`.
- **Any wording during a trip:** edit `ui/common/GuidanceText.kt`.

Test builds show "12 min late" and "Cancelled" buttons on the trip screen so you can see how the app reacts.
