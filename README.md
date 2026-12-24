# Move Smooth

Door-to-door trip planning and guidance for Android and iPhone. It mixes walking, ride-hail, train, BART and bus, then walks you through the trip one step at a time.

With a Google Maps key, routes, timetables and driving times are real. Without one, the app shows sample times. Ride prices are always estimates, and live delays are not connected yet.

## Run it on an iPhone

You need a Mac with Xcode 16 or newer, and Java 17 or newer (from adoptium.net, or included with Android Studio).

1. Open `ios/MoveSmooth.xcodeproj`.
2. In Xcode settings, add your Apple Account.
3. Select the MoveSmooth target, open Signing & Capabilities, and choose your team.
4. Connect the iPhone, choose it at the top of the window, and press Run.
5. The first time, turn on Developer Mode and trust your account on the phone when it asks.

With a free Apple Account the app stops opening after 7 days. Run it from Xcode again to renew it.

## Run it on Android

Open this folder in Android Studio and press Run, or download the APK from Actions > Android > Artifacts. Needs Android 8.0 or later.

Command line: `./gradlew :core:jvmTest :app:assembleDebug`. To credit rides to your own Uber developer app, add `UBER_CLIENT_ID=...` to `~/.gradle/gradle.properties`.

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
| `core/text` | All wording, shared by both apps |
| `ios/MoveSmooth` | The iPhone app, in SwiftUI |
| `ios/MoveSmoothUITests` | Taps through a whole trip in the simulator |
| `app/data` | Android versions of location, address search, storage and opening other apps |
| `app/trip` | Background tracking, notifications and leave alarms |
| `app/ui` | Screens |
| `app/AppContainer.kt` | Where interfaces are matched to implementations |

Both apps use the same `core`, so a change to planning, trip rules or wording reaches both.

## Common changes

- **Live delays:** write a `LiveFeed`. Android connects it in `AppContainer`, iPhone in `TripTracker`.
- **How options are ranked:** edit the weights at the bottom of `PlanRanker`.
- **Any wording during a trip:** edit `core/text/GuidanceText.kt`.

Test builds show "12 min late" and "Cancelled" buttons on the trip screen so you can see how the app reacts.
