# Redirect Guard

## Download for Android

**[⬇ Download Redirect Guard v0.3.0 APK](https://github.com/classwork-020/redirect-action/raw/refs/heads/main/downloads/Redirect-Guard-v0.3.0.apk)**

Android 10+ · Debug build · 2.45 MB

Install the APK manually. Android may ask you to allow installation from your browser or file manager. This is a test build, not a Play Store release.


Redirect Guard provides three complementary protections for Android 10+:

1. **Browser interception** checks HTTP/HTTPS redirect destinations before opening them in a browser.
2. **App-to-app launch guard** observes foreground app package changes with an explicitly enabled Android Accessibility service and sends Android Back when a blocked app is launched.
3. **DNS network protection** uses Android VpnService to filter ordinary IPv4 UDP DNS queries locally before a blocked hostname is resolved.

## Browser interception

- Registers as an Android HTTP/HTTPS browser handler. The user must select it as the default browser for normal web links to pass through the guard.
- Checks the incoming URL and follows HTTP redirect response headers (301, 302, 303, 307, and 308) manually.
- Checks each redirect destination before requesting it. Built-in Shopee domains and user-added host rules are blocked before making a request to that redirect destination.
- Does not automatically open a link when its destination cannot be verified.
- Lets the user explicitly stay or choose to open an unverified/blocked destination anyway.

## DNS network protection

- Uses Android's user-approved VpnService and routes only DNS traffic addressed to its local DNS endpoint into the VPN interface; ordinary application data traffic is not tunneled by this implementation.
- Parses IPv4 UDP DNS questions locally. A blocked Shopee/custom hostname receives a synthetic NXDOMAIN response, so that DNS question is not forwarded to the upstream resolver.
- Allowed DNS questions are forwarded through a socket protected from the VPN to DNS servers advertised by the underlying non-VPN network. If no such DNS server responds, the request fails closed with SERVFAIL; the app does not silently switch to a public resolver.
- The service displays an ongoing Android notification while active. The user can stop it from the notification or the app.
- DNS question names are processed in memory only; the service does not keep a query log.

### Important DNS limitations

This is a **DNS hostname filter**, not an HTTPS content inspector or a universal network firewall.

- It filters ordinary IPv4 UDP DNS only. DNS-over-HTTPS, DNS-over-TLS, DNS-over-TCP, direct IP connections, cached DNS answers, and app-specific encrypted resolvers may bypass it or fail in ways this version cannot inspect.
- It blocks configured hostnames, not URL paths, query strings, or search terms inside HTTPS. It cannot inspect the actual search phrase sent to Shopee.
- A DNS block can prevent a fresh connection to a known blocked hostname before the app reaches that server. It cannot undo a request already sent, clear search history, or guarantee that every Shopee endpoint is covered.
- A large DNS response that requires TCP fallback may not resolve correctly in this version. The service intentionally does not claim complete DNS protocol coverage.
- Allowed hostnames are sent only to DNS servers advertised by the underlying network. If they cannot answer, the app returns SERVFAIL instead of silently switching to a third-party public resolver. The network DNS provider can observe the hostnames it resolves.
- Android permits only one active VPN service per user/profile. Enabling Redirect Guard's VPN may replace another VPN.

## App-to-app launch guard

- Requires the user to enable the Redirect Guard Accessibility service manually in Android Settings.
- Monitors only `TYPE_WINDOW_STATE_CHANGED` events and reads only the event's package name. It does not request access to window contents or screen text.
- Blocks the built-in Shopee Thailand package `com.shopee.th` and user-entered package IDs.
- Exempts launches whose recorded source is the device's resolved Home/launcher package, so launching a blocked app directly from Home is allowed.
- When a blocked app is detected from another app, the service performs Android's global Back action and shows a short confirmation toast.
- The rule is deterministic and based on the user's explicit block list. The service does not store or transmit event data.

### Important App-to-app limitations

This is a **reactive** app-switch guard, not a pre-launch Intent firewall. Android starts the destination activity before it delivers the window-state event to an Accessibility service. The destination may therefore appear briefly before Back is performed. Android does not expose a public API for ordinary third-party apps to intercept every explicit Intent before another app starts.

The service cannot reliably distinguish every manual launch from every app-triggered launch. Home-screen launches are excluded when Android reports the resolved launcher package, but notifications, recents, OEM launchers, split-screen, work profiles, and manufacturer-specific behavior may vary. Unknown source packages fail open to avoid blocking without context. The service is not guaranteed to stop every app-to-app path.

Google Play restricts Accessibility API use. This project does not mark itself as an accessibility tool. A Play Store release would require accurate Accessibility API declarations, a prominent in-app disclosure and affirmative consent, plus Play review. The service must not be described as a disability accessibility tool.

## Privacy and network behavior

Settings are stored locally with Android SharedPreferences. The app does not store a browsing log or Accessibility events. The App-to-app service requests only window-state events, does not request screen content, and does not upload event data.

The DNS VPN reads DNS question names in memory to apply the block list. It does not record query history. Allowed hostnames are forwarded only to DNS servers advertised by the underlying non-VPN network. If none responds, the app returns SERVFAIL rather than silently switching to a third-party resolver. DNS providers can observe the hostnames they resolve. The VPN does not decrypt HTTPS or inspect search terms, page paths, or app payloads.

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
3. Enable DNS filtering VPN and approve Android's VPN permission dialog. Keep the persistent notification visible while active.
4. In the App-to-app section, enable the feature and accept the disclosure.
5. In Android Accessibility settings, enable Redirect Guard's service.
6. Keep Shopee web/app blocking enabled, or add other domains and package IDs to the block lists.

## Platform

- Minimum supported Android: 10 (API 29)
- Compile/target SDK: Android 16 (API 36)
- Language: Kotlin
- Version: 0.3.0
