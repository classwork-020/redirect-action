package com.classwork.redirectaction

import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.net.VpnService
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {\n    companion object { private const val REQUEST_DNS_VPN = 1002 }
    private val blue = Color.rgb(37, 99, 235)
    private val dark = Color.rgb(15, 23, 42)
    private val muted = Color.rgb(100, 116, 139)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isFinishing) render()
    }

    private fun render() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(248, 250, 252))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(32))
        }
        scroll.addView(content)
        setContentView(scroll)

        content.addView(text("Redirect Guard", 30, dark, true))
        content.addView(text(
            Texts.get(this, "ลิงก์ต้องผ่านการตรวจสอบก่อนเปิด", "Check web redirects before opening"),
            15, muted, false
        ).apply { setPadding(0, dp(4), 0, dp(20)) })

        val isDefault = isDefaultBrowser()
        content.addView(text(
            if (isDefault) Texts.get(this, "สถานะ: เป็นเบราว์เซอร์เริ่มต้นแล้ว", "Status: Set as default browser")
            else Texts.get(this, "สถานะ: ยังไม่ได้เป็นเบราว์เซอร์เริ่มต้น", "Status: Not the default browser"),
            16, if (isDefault) Color.rgb(21, 128, 61) else dark, true
        ))
        content.addView(button(Texts.get(this, "ตั้งเป็นเบราว์เซอร์เริ่มต้น", "Set as default browser")) {
            requestDefaultBrowserRole()
        }.apply { setPadding(0, dp(8), 0, dp(16)) })

        content.addView(Switch(this@MainActivity).apply {
            text = Texts.get(this@MainActivity, "เปิดการป้องกันลิงก์", "Enable redirect protection")
            textSize = 16f
            isChecked = AppPrefs.isEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> AppPrefs.setEnabled(this@MainActivity, checked) }
        }, marginParams(top = 12, bottom = 12))

        content.addView(Switch(this@MainActivity).apply {
            text = Texts.get(this@MainActivity, "บล็อกปลายทาง Shopee บนเว็บ", "Block Shopee web destinations")
            textSize = 16f
            isChecked = AppPrefs.blocksShopee(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> AppPrefs.setBlocksShopee(this@MainActivity, checked) }
        }, marginParams(top = 8, bottom = 16))

        content.addView(text(
            Texts.get(this, "โดเมนเว็บที่ต้องการบล็อกเพิ่มเติม", "Additional blocked web domains"),
            16, dark, true
        ))
        content.addView(text(
            Texts.get(this, "ใส่ชื่อโดเมน คั่นด้วยจุลภาค เช่น example.com", "Enter hostnames separated by commas, for example example.com"),
            13, muted, false
        ).apply { setPadding(0, dp(4), 0, dp(8)) })

        val hosts = EditText(this).apply {
            setText(AppPrefs.customHosts(this@MainActivity).joinToString(", "))
            hint = "example.com, ads.example.net"
            minLines = 2
            maxLines = 4
            textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.WHITE)
        }
        content.addView(hosts, marginParams(bottom = 8))
        content.addView(button(Texts.get(this, "บันทึกโดเมน", "Save domains")) {
            AppPrefs.setCustomHosts(this, hosts.text.toString())
            hosts.clearFocus()
        })

        content.addView(text(
            Texts.get(this, "การป้องกันระดับเครือข่าย (DNS VPN)", "Network-level protection (DNS VPN)"),
            18, dark, true
        ).apply { setPadding(0, dp(28), 0, dp(4)) })
        content.addView(text(
            Texts.get(
                this,
                "กรองคำขอ DNS บนเครื่องก่อนแอปเชื่อมต่อไปยังโดเมนที่ถูกบล็อก ต้องอนุญาต VPN จาก Android และจะแสดงการแจ้งเตือนขณะทำงาน ชื่อโดเมนที่อนุญาตจะส่งต่อไปยัง DNS ของเครือข่าย หรือ DNS สาธารณะสำรองเมื่อจำเป็น",
                "Filters DNS requests on this device before apps connect to blocked domains. Android VPN approval is required and a persistent notification is shown while active. Allowed hostnames are sent to the network DNS resolver, with public DNS fallback if needed."
            ),
            13, muted, false
        ).apply { setPadding(0, dp(2), 0, dp(8)) })

        content.addView(Switch(this@MainActivity).apply {
            text = Texts.get(this@MainActivity, "เปิดการกรอง DNS ผ่าน VPN", "Enable DNS filtering VPN")
            textSize = 16f
            isChecked = AppPrefs.isDnsVpnEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                if (checked) requestDnsVpnPermission()
                else stopDnsVpn()
            }
        }, marginParams(top = 8, bottom = 8))
        content.addView(text(
            Texts.get(
                this,
                "ข้อจำกัด: กรองได้เฉพาะชื่อโดเมนที่ส่งผ่าน DNS ปกติ ไม่เห็น URL path หรือคำค้นหาใน HTTPS และอาจหลบได้ด้วย DNS-over-HTTPS, IP ที่แคชไว้ หรือการเชื่อมต่อที่ไม่ใช้ DNS",
                "Limitations: Filters hostnames sent through ordinary DNS only. It cannot see HTTPS paths or search terms, and can be bypassed by DNS-over-HTTPS, cached IPs, or connections that do not use DNS."
            ),
            12, muted, false
        ).apply { setPadding(0, dp(4), 0, dp(8)) })

        content.addView(text(
            Texts.get(this, "การป้องกันการเปิดแอปข้ามแอป", "App-to-app launch protection"),
            18, dark, true
        ).apply { setPadding(0, dp(28), 0, dp(4)) })
        content.addView(text(
            Texts.get(
                this,
                "ตรวจจับเมื่อแอปอื่นพยายามเปิดแอปที่อยู่ในรายการบล็อก แล้วสั่งย้อนกลับทันที ฟีเจอร์นี้ต้องเปิด Accessibility ด้วยตนเอง",
                "Detects when another app opens an app on the block list, then immediately sends Android Back. You must enable the Accessibility service yourself."
            ),
            13, muted, false
        ).apply { setPadding(0, dp(2), 0, dp(8)) })

        content.addView(Switch(this@MainActivity).apply {
            text = Texts.get(this@MainActivity, "เปิดการป้องกัน App-to-app", "Enable app-to-app protection")
            textSize = 16f
            isChecked = AppPrefs.isAppToAppEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    if (!AppPrefs.hasAcceptedAppToAppDisclosure(this@MainActivity)) {
                        showAppToAppDisclosure()
                    } else {
                        AppPrefs.setAppToAppEnabled(this@MainActivity, true)
                        render()
                        if (!isAppLaunchGuardServiceEnabled()) openAccessibilitySettings()
                    }
                } else {
                    AppPrefs.setAppToAppEnabled(this@MainActivity, false)
                    render()
                }
            }
        }, marginParams(top = 8, bottom = 8))

        val serviceEnabled = isAppLaunchGuardServiceEnabled()
        val appGuardEnabled = AppPrefs.isAppToAppEnabled(this)
        val status = when {
            !appGuardEnabled -> Texts.get(this, "สถานะ: ปิดการป้องกัน App-to-app", "Status: App-to-app protection is off")
            serviceEnabled -> Texts.get(this, "สถานะ: เปิด Accessibility service แล้ว", "Status: Accessibility service is enabled")
            else -> Texts.get(this, "สถานะ: ยังไม่ได้เปิด Accessibility service", "Status: Accessibility service is not enabled")
        }
        content.addView(text(
            status, 14, if (appGuardEnabled && serviceEnabled) Color.rgb(21, 128, 61) else muted, true
        ).apply { setPadding(0, dp(4), 0, dp(8)) })

        content.addView(button(
            Texts.get(this, "เปิดการตั้งค่า Accessibility ของ Android", "Open Android Accessibility settings")
        ) { openAccessibilitySettings() }.apply { setPadding(0, dp(4), 0, dp(12)) })

        content.addView(Switch(this@MainActivity).apply {
            text = Texts.get(this@MainActivity, "บล็อกการเปิดแอป Shopee", "Block launches into the Shopee app")
            textSize = 16f
            isChecked = AppPrefs.blocksShopeeApp(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                AppPrefs.setBlocksShopeeApp(this@MainActivity, checked)
            }
        }, marginParams(top = 4, bottom = 8))

        content.addView(text(
            Texts.get(this, "Package ID ของแอปอื่นที่ต้องการบล็อก", "Package IDs of other apps to block"),
            16, dark, true
        ))
        content.addView(text(
            Texts.get(
                this,
                "ใส่ Package ID คั่นด้วยจุลภาค เช่น com.example.app โดยดูค่าได้จากส่วน id= ใน URL ของ Google Play",
                "Enter package IDs separated by commas, for example com.example.app. You can find one after id= in a Google Play URL."
            ),
            13, muted, false
        ).apply { setPadding(0, dp(4), 0, dp(8)) })

        val packages = EditText(this).apply {
            setText(AppPrefs.customBlockedPackages(this@MainActivity).joinToString(", "))
            hint = "com.example.app, com.other.app"
            minLines = 2
            maxLines = 4
            textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(Color.WHITE)
        }
        content.addView(packages, marginParams(bottom = 8))
        content.addView(button(Texts.get(this, "บันทึก Package ID", "Save package IDs")) {
            AppPrefs.setCustomBlockedPackages(this, packages.text.toString())
            packages.clearFocus()
            render()
        })

        content.addView(text(
            Texts.get(
                this,
                "ข้อจำกัด App-to-app: Android เริ่มเปิดแอปปลายทางก่อนส่งเหตุการณ์ให้ Accessibility Service จึงอาจเห็นแอปปลายทางแวบหนึ่ง การเปิดแอปเองจากหน้า Home จะไม่ถูกบล็อก แต่การเปิดจาก notification หรือบาง launcher อาจแยกจากการ redirect ไม่ได้ และการทำงานขึ้นกับผู้ผลิตอุปกรณ์",
                "App-to-app limitation: Android starts the destination before notifying the Accessibility service, so the destination may briefly appear. Launches from the Home screen are exempt, but notification launches and some launchers may not be distinguishable from redirects. Behavior can vary by device."
            ),
            13, muted, false
        ).apply { setPadding(0, dp(20), 0, 0) })

        content.addView(button(
            if (AppPrefs.language(this) == "th") "Switch to English" else "เปลี่ยนเป็นภาษาไทย"
        ) {
            AppPrefs.setLanguage(this, if (AppPrefs.language(this) == "th") "en" else "th")
            render()
        }.apply { setPadding(0, dp(18), 0, dp(8)) })
    }

    private fun requestDnsVpnPermission() {
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) {
            startDnsVpnService()
        } else {
            startActivityForResult(prepareIntent, REQUEST_DNS_VPN)
        }
    }

    private fun startDnsVpnService() {
        val serviceIntent = Intent(this, DnsFilterVpnService::class.java)
            .setAction(DnsFilterVpnService.ACTION_START)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(serviceIntent)
            else startService(serviceIntent)
            AppPrefs.setDnsVpnEnabled(this, true)
        } catch (_: Exception) {
            AppPrefs.setDnsVpnEnabled(this, false)
            render()
        }
    }

    private fun stopDnsVpn() {
        AppPrefs.setDnsVpnEnabled(this, false)
        startService(
            Intent(this, DnsFilterVpnService::class.java)
                .setAction(DnsFilterVpnService.ACTION_STOP)
        )
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with the current activity flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_DNS_VPN) {
            if (resultCode == RESULT_OK) startDnsVpnService()
            else AppPrefs.setDnsVpnEnabled(this, false)
            render()
        }
    }

    private fun showAppToAppDisclosure() {
        AlertDialog.Builder(this)
            .setTitle(Texts.get(this, "การอนุญาต Accessibility", "Accessibility permission disclosure"))
            .setMessage(
                Texts.get(
                    this,
                    "Redirect Guard จะใช้ Accessibility Service เพื่ออ่านเฉพาะชื่อ Package ของหน้าต่างแอปที่อยู่ด้านหน้า เมื่อแอปจากรายการบล็อกถูกเปิดจากแอปอื่น ระบบจะสั่งปุ่ม Back เพื่อย้อนกลับ\n\nแอปจะไม่อ่านข้อความ รูปภาพ รหัสผ่าน หรือเนื้อหาบนหน้าจอ และไม่ส่งหรือบันทึกเหตุการณ์นี้ไปที่เซิร์ฟเวอร์\n\nข้อควรทราบ: Android เริ่มเปิดแอปเป้าหมายก่อนที่เราจะตรวจพบ จึงอาจเห็นแอปนั้นแวบหนึ่ง การบล็อกไม่รับประกันกับทุกอุปกรณ์หรือทุกวิธีเปิดแอป",
                    "Redirect Guard uses an Accessibility service to read only the package name of the foreground app window. When an app on your block list is opened from another app, it sends Android Back to return to the previous app.\n\nIt does not read screen text, images, passwords, or other on-screen content, and it does not upload or store these events.\n\nImportant: Android starts the target app before this service can detect it, so the target may briefly appear. Blocking is not guaranteed for every device or launch method."
                )
            )
            .setNegativeButton(Texts.get(this, "ยกเลิก", "Cancel")) { _, _ -> render() }
            .setPositiveButton(Texts.get(this, "ยอมรับและไปตั้งค่า", "Accept and open settings")) { _, _ ->
                AppPrefs.setAcceptedAppToAppDisclosure(this, true)
                AppPrefs.setAppToAppEnabled(this, true)
                render()
                openAccessibilitySettings()
            }
            .setOnCancelListener { render() }
            .show()
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun isAppLaunchGuardServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val expected = ComponentName(this, AppLaunchGuardService::class.java)
        return enabledServices.split(':').any { value ->
            ComponentName.unflattenFromString(value) == expected
        }
    }

    private fun isDefaultBrowser(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
            roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
    }

    private fun requestDefaultBrowserRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_BROWSER) == true) {
                startActivityForResult(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER), 1001
                )
                return
            }
        }
        startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun button(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun marginParams(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}