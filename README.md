# Redirect Guard

A fresh Android project focused on checking web redirect destinations before handing a link to a browser.

## What this first build does

- Registers as an Android HTTP/HTTPS browser handler. The user must select it as the default browser for normal web links to pass through the guard.
- Checks the incoming URL and follows HTTP redirect response headers (301, 302, 303, 307, and 308) manually.
- Checks each redirect destination before requesting it. Built-in Shopee domains and user-added host rules are blocked before the app makes a request to that destination.
- Does not automatically open a link when its destination cannot be verified.
- Lets the user explicitly stay or choose to open an unverified/blocked destination anyway.
- Includes Thai and English UI text, local settings, and unit tests for host matching.
- Does not save full URLs, query strings, or browsing history.

## Important scope and limitations

This is a browser-link checkpoint, not a system-wide firewall. It can only inspect HTTP/HTTPS links that Android routes through Redirect Guard. Explicit package-targeted intents, custom app schemes, and app-to-app launches that bypass browser resolution may skip it. JavaScript/meta-refresh redirects are not followed by this first version. A link can also fail verification when the redirect server rejects the minimal check request or is unreachable.

The redirect inspector makes a minimal network request to the source URL so it can read its redirect response. It does not intentionally attach app cookies, authentication headers, or a referrer. The request can include the original URL query because that is part of the source link. If a redirect points to a blocked Shopee host, the inspector checks the Location header and stops before making a request to that Shopee destination. This means this version is not fully offline and requires the Android INTERNET permission.

The app does not claim to stop every way another app can launch Shopee. For stronger system-wide coverage, a later stage would need a separate design (for example, a carefully scoped VPN/DNS filter and explicit handling for app links), plus device testing.

## Build

Requirements:
- JDK 17
- Android SDK Platform 36
- Gradle 8.11.1 (the Gradle wrapper is included)

Build and test:
- Windows: gradlew.bat testDebugUnitTest assembleDebug
- macOS/Linux: ./gradlew testDebugUnitTest assembleDebug

The debug APK is written to app/build/outputs/apk/debug/app-debug.apk.

GitHub Actions also runs unit tests and a debug build on pushes to main and uploads the APK as a workflow artifact.

## Install and use

1. Install the debug APK.
2. Open Redirect Guard.
3. Set Redirect Guard as the default browser in Android's role prompt.
4. Enable redirect protection and the Shopee destination rule.
5. Add any extra blocked hostnames in settings.

## Privacy notes

Settings are stored locally with Android SharedPreferences. The app does not keep a browsing log. Redirect inspection necessarily contacts the URL's source server to read its redirect response; do not treat this first version as an offline app.

## Target platform

- Minimum Android: 8.0 (API 26)
- Compile/target SDK: Android 16 (API 36)
- Language: Kotlin

[executed on device: C409 (5457c303-7427-4629-81ff-677fc027cee6)]