package com.classwork.redirectaction

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class AppLaunchGuardService : AccessibilityService() {
    private var lastForegroundPackage: String? = null
    private var lastBlockedPackage: String? = null
    private var lastBlockedAtMs: Long = 0L

    private val transientSystemPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        lastForegroundPackage = null
        lastBlockedPackage = null
        lastBlockedAtMs = 0L
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val targetPackage = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (!AppPrefs.isAppToAppEnabled(this)) {
            lastForegroundPackage = null
            return
        }
        if (targetPackage == packageName) {
            lastForegroundPackage = packageName
            return
        }

        // System UI can appear between a user action and the destination app.
        // Clear the source rather than accidentally treating an old app as the caller.
        if (targetPackage in transientSystemPackages) {
            lastForegroundPackage = null
            return
        }

        val blockedPackages = AppLaunchPolicy.blockedPackages(
            blockShopeeApp = AppPrefs.blocksShopeeApp(this),
            customPackages = AppPrefs.customBlockedPackages(this)
        )

        if (targetPackage in blockedPackages) {
            val sourcePackage = lastForegroundPackage
            val homePackages = resolveHomePackages()
            val shouldBlock = AppLaunchPolicy.shouldBlockLaunch(
                targetPackage = targetPackage,
                sourcePackage = sourcePackage,
                blockedPackages = blockedPackages,
                ownPackage = packageName,
                homePackages = homePackages,
                transientSystemPackages = transientSystemPackages
            )

            if (!shouldBlock) {
                // Keep tracking the app after a user launch from the Home screen.
                lastForegroundPackage = targetPackage
                return
            }

            val now = SystemClock.elapsedRealtime()
            if (targetPackage == lastBlockedPackage && now - lastBlockedAtMs < BLOCK_COOLDOWN_MS) {
                return
            }

            lastBlockedPackage = targetPackage
            lastBlockedAtMs = now
            val returnedToSource = performGlobalAction(GLOBAL_ACTION_BACK)
            lastForegroundPackage = if (returnedToSource) sourcePackage else targetPackage

            if (returnedToSource) {
                Toast.makeText(
                    applicationContext,
                    Texts.get(
                        this,
                        "Redirect Guard บล็อกการเปิดแอปปลายทาง",
                        "Redirect Guard blocked this app launch"
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        lastForegroundPackage = targetPackage
    }

    private fun resolveHomePackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return try {
            val resolved = packageManager.resolveActivity(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            setOfNotNull(resolved?.activityInfo?.packageName)
        } catch (_: Exception) {
            emptySet()
        }
    }

    override fun onInterrupt() {
        lastForegroundPackage = null
    }

    companion object {
        private const val BLOCK_COOLDOWN_MS = 1500L
    }
}