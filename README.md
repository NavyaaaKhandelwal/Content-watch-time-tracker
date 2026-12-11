# Content Watch Time Tracker

An Android app that shows how much time you spend in your apps, and how many Reels and Shorts you scroll through in Instagram and YouTube.

Android's built-in Digital Wellbeing tells you how long an app was open. This app goes one step further and estimates how many short videos you watched and how long each one held your attention.

## What it does

* Shows time spent per app for today, this week and this month
* Shows total time, average time per day and the top five apps
* Draws a bar chart of daily screen time
* Groups apps into categories: short-form video, long-form video, social and other
* Counts Reels (Instagram) and Shorts (YouTube) swipes and estimates the average watch length per item
* Keeps swipe records in a local Room database
* Has a Settings tab with permission status, a privacy summary and a button to clear stored swipe data

## Permissions

The app needs two permissions, and both are switched on by the user in Android settings.

|Permission|Why it is needed|
|-|-|
|Usage Access|Lets the app read how long each app was used. Needed for all reports.|
|Accessibility service|Lets the app notice scroll events in Instagram and YouTube so swipes can be counted. Optional.|

## Privacy

* All data stays on the phone. The app has no internet permission, no accounts and no server.
* The accessibility service listens to scroll events from two apps only (Instagram and YouTube).
* It does not read text, messages, video content, passwords or account details.
* Swipe data can be deleted from the Settings tab.

## How swipe counting works

1. The accessibility service receives a scroll event from Instagram or YouTube.
2. It checks whether the user is on the Reels or Shorts screen.
3. If so, it saves the time as one item. Events that arrive within a short gap of each other are treated as one swipe.
4. Average watch length is estimated from the time between two consecutive swipes.

## Limitations

* Swipe counting is an estimate. Pausing, replaying a video or leaving the app mid-video changes the watch length, and small scrolls can be miscounted.
* Detection depends on how Instagram and YouTube build their screens, so an app update can break it.
* Some phone makers stop background services to save battery, which can cause missed swipes.
* Android keeps detailed usage events for a limited time, so the month view only fills in for recent days.
* Swipe counting has been tested on YouTube Shorts on an emulator. The Instagram Reels detection is implemented but still needs testing on a real phone.
* Android only. iOS does not allow apps to observe activity inside other apps.

## Tech stack

* Kotlin
* Jetpack Compose and Material 3
* `UsageStatsManager` for app usage
* `AccessibilityService` for swipe detection
* Room (with KSP) for local storage
* Android Studio, Git and GitHub

## Project structure

|File|What it does|
|-|-|
|`MainActivity.kt`|App screens: Today, Week, Month and navigation|
|`UsageRepository.kt`|Reads app usage events and builds the daily, weekly and monthly reports|
|`SwipeAccessibilityService.kt`|Detects swipes in Reels and Shorts|
|`SwipeData.kt`|Room database, swipe storage and swipe statistics|
|`SettingsScreen.kt`|Permission status, privacy information and clear data|

## How to run

1. Open the project in Android Studio.
2. Wait for Gradle to finish syncing.
3. Connect an Android phone with USB debugging on, or start an emulator with the Google Play image (API 26 or higher).
4. Press Run.
5. Open the app and grant Usage Access when asked.
6. To count swipes, open **Settings > Accessibility**, find **Watch Time Tracker** and turn it on. Android turns this off again each time the app is reinstalled from Android Studio, so switch it back on after each Run.

## Not included

* Friends dashboard and sharing
* iOS version
* Play Store release. The app is built for evaluation and installed as an APK.

