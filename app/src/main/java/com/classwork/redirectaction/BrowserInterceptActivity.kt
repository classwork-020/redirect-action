package com.classwork.redirectaction

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import java.net.URI

class BrowserInterceptActivity : Activity() {
    private val knownBrowsers = listOf(
        "com.android.chrome",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.vivaldi.browser",
        "com.duckduckgo.mobile.android",
        "com.huawei.browser",
        "com.mi.globalbrowser",
        "com.miui.browser"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raw = intent?.dataString
        val uri = runCatching { raw?.let { URI(it) } }.getOrNull()
        if (uri == null || uri.scheme?.lowercase() !in setOf("http", "https")) {
            showMessage(
                Texts.get(this, "ลิงก์ไม่รองรับ", "Unsupported link"),
                Texts.get(this, "Redirect Guard รองรับเฉพาะลิงก์ HTTP/HTTPS", "Redirect Guard only supports HTTP/HTTPS links."),
                null
            )
            return
        }

        if (!AppPrefs.isEnabled(this)) {
            openInBrowser(uri)
            return
        }

        Thread {
            val result = RedirectInspector.inspect(
                uri,
                AppPrefs.blocksShopee(this),
                DestinationPolicy.normalizeCustomHosts(AppPrefs.customHosts(this))
            )
            runOnUiThread { handleResult(result) }
        }.start()
    }

    private fun handleResult(result: InspectionResult) {
        when (result) {
            is InspectionResult.Clear -> openInBrowser(result.destination)
            is InspectionResult.Blocked -> {
                val host = result.destination.host.orEmpty()
                showMessage(
                    Texts.get(this, "บล็อกลิงก์แล้ว", "Redirect blocked"),
                    Texts.get(
                        this,
                        "ปลายทาง $host ถูกบล็อกก่อนส่งลิงก์ไปยังแอปปลายทาง",
                        "Destination $host was blocked before the link was handed to the destination app."
                    ),
                    result.destination
                )
            }
            is InspectionResult.Unverified -> {
                showMessage(
                    Texts.get(this, "ตรวจสอบปลายทางไม่ได้", "Destination not verified"),
                    Texts.get(
                        this,
                        "ไม่สามารถยืนยันปลายทางได้: ${result.reason}\nระบบจะไม่เปิดลิงก์ให้อัตโนมัติ",
                        "The destination could not be verified: ${result.reason}\nThe link will not be opened automatically."
                    ),
                    result.at
                )
            }
        }
    }

    private fun showMessage(title: String, message: String, openAnyway: URI?) {
        val builder = AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(Texts.get(this, "อยู่หน้านี้", "Stay here")) { _, _ -> finish() }
        if (openAnyway != null) {
            builder.setNegativeButton(Texts.get(this, "เปิดต่อเอง", "Open anyway")) { _, _ ->
                openInBrowser(openAnyway)
            }
        }
        builder.setOnCancelListener { finish() }.show()
    }

    private fun openInBrowser(uri: URI) {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val queryIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            .addCategory(Intent.CATEGORY_BROWSABLE)

        val installed = try {
            packageManager.queryIntentActivities(
                queryIntent, PackageManager.MATCH_DEFAULT_ONLY
            ).mapNotNull { it.activityInfo?.packageName }.toSet()
        } catch (_: Exception) {
            emptySet()
        }

        val targetPackage = knownBrowsers.firstOrNull { it in installed }
        if (targetPackage == null) {
            showMessage(
                Texts.get(this, "ไม่พบเบราว์เซอร์", "No browser found"),
                Texts.get(
                    this,
                    "ติดตั้ง Chrome, Firefox หรือเบราว์เซอร์ที่รองรับก่อนเปิดลิงก์",
                    "Install Chrome, Firefox, or another supported browser before opening this link."
                ),
                null
            )
            return
        }

        browserIntent.setPackage(targetPackage)
        try {
            startActivity(browserIntent)
            finish()
        } catch (_: Exception) {
            showMessage(
                Texts.get(this, "เปิดเบราว์เซอร์ไม่ได้", "Could not open browser"),
                Texts.get(this, "ไม่สามารถส่งลิงก์ไปยังเบราว์เซอร์ได้", "The link could not be handed to the browser."),
                null
            )
        }
    }
}