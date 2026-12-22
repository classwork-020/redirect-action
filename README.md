# Redirect Guard

Redirect Guard provides two complementary protections for Android 10+:

1. **Browser interception** checks HTTP/HTTPS redirect destinations before opening them in a browser.
2. **App-to-app launch guard** observes foreground app package changes with an explicitly enabled Android Accessibility service and sends the Android Back action when a blocked app is launched from another app.

## Browser interception

- Registers as an Android HTTP/HTTPS browser handler. The user must select it as the default browser for normal web links to pass through the guard.
- Checks the incoming URL and follows HTTP redirect response headers (301, 302, 303, 307, and 308) manually.
- Checks each redirect destination before requesting it. Built-in Shopee domains and user-added host rules are blocked before the app makes a request to that destination.
- Does not automatically open a link when its destination cannot be verified.
- Lets the user explicitly stay or choose to open an unverified/blocked destination anyway.

## App-to-app launch guard

- Requires the user to enable the Redirect Guard Accessibility service manually in Android Settings.
- Monitors only `TYPE_WINDOW_STATE_CHANGED` events and reads only the event's package name. It does not request access to window contents or screen text.
- Blocks the built-in Shopee Thailand package `com.shopee.th` and user-entered package IDs.
- Exempts launches whose recorded source is the device's resolved Home/launcher package, so launching a blocked app directly from Home is allowed.
- When a blocked app is detected from another app, the service performs Android's global Back action and shows a short confirmation toast.
- The rule is deterministic and based on the user's explicit block list. The service does not store or transmit event data.

### Important limitations

This is a **reactive** app-switch guard, not a pre-launch Intent firewall. Android starts the destination activity before it delivers the window-state event to an Accessibility service. The destination may therefore appear briefly before Back is performed. Android does not expose a public API for ordinary third-party apps to intercept every explicit Intent before another app starts.

The service cannot reliably distinguish every manual launch from every app-triggered launch. Home-screen launches are excluded when Android reports the resolved launcher package, but notifications, recents, OEM launchers, split-screen, work profiles, and manufacturer-specific behavior may vary. Unknown source packages fail open to avoid blocking without context. The service is not guaranteed to stop every app-to-app path.

Google Play restricts Accessibility API use. This project does not mark itself as an accessibility tool. A Play Store release would require accurate Accessibility API declarations, a prominent in-app disclosure and affirmative consent, plus Play review. The service must not be described as a disability accessibility tool.

## Privacy and network behavior

Settings are stored locally with Android SharedPreferences. The app does not store a browsing log or Accessibility events. The App-to-app service requests only window-state events, does not request screen content, and does not upload event data.

The browser redirect inspector makes a minimal network request to the source URL so it can read the redirect response. It does not intentionally attach app cookies, authentication headers, or a referrer. The request can include the original URL query because it is part of the source link. If a redirect points to a blocked Shopee host, the inspector checks the Location header and stops before making a request to that Shopee destination. Browser inspection is not offline and requires the Android INTERNET permission.

## Build

Requirements:
- JDK 17
- Android SDK Platform 36
- Gradle 8.11.1 (the Gradle wrapper is included)

Run tests and build:
- Windows: `gradlew.bat testDebugUnitTest assembleDebug`
- macOS/Linux: `./gradlew testDebugUnitTest assembleDebug`

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions runs unit tests and a debug build and uploads the APK as a workflow artifact.

## Install and use

1. Install the debug APK on Android 10 or later.
2. Open Redirect Guard and set it as the default browser for web-link interception.
3. In the App-to-app section, enable the feature and accept the disclosure.
4. In Android Accessibility settings, enable Redirect Guard's service.
5. Keep the Shopee app block enabled, or add other app package IDs to the block list.

## Platform

- Minimum supported Android: 10 (API 29)
- Compile/target SDK: Android 16 (API 36)
- Language: Kotlin
- Version: 0.2.0