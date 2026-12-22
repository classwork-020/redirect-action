package com.classwork.redirectaction

import android.app.Activity
import android.app.role.RoleManager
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

class MainActivity : Activity() {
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
            text = Texts.get(this@MainActivity, "บล็อกปลายทาง Shopee", "Block Shopee destinations")
            textSize = 16f
            isChecked = AppPrefs.blocksShopee(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> AppPrefs.setBlocksShopee(this@MainActivity, checked) }
        }, marginParams(top = 8, bottom = 16))

        content.addView(text(
            Texts.get(this, "โดเมนที่ต้องการบล็อกเพิ่มเติม", "Additional blocked domains"),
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

        content.addView(button(
            if (AppPrefs.language(this) == "th") "Switch to English" else "เปลี่ยนเป็นภาษาไทย"
        ) {
            AppPrefs.setLanguage(this, if (AppPrefs.language(this) == "th") "en" else "th")
            render()
        }.apply { setPadding(0, dp(18), 0, dp(8)) })

        content.addView(text(
            Texts.get(
                this,
                "ข้อจำกัด: ตรวจจับลิงก์เว็บ HTTP/HTTPS ที่ Android ส่งเข้ามายังแอปนี้เท่านั้น ลิงก์ที่เปิดแอปผ่าน package intent หรือ custom scheme โดยตรงอาจข้ามตัวกรองได้ และการเปลี่ยนเส้นทางด้วย JavaScript ยังไม่ถูกตรวจสอบ",
                "Limitations: This checks HTTP/HTTPS links routed through this app. Explicit package intents or custom schemes may bypass it, and JavaScript-based redirects are not inspected."
            ),
            13, muted, false
        ).apply { setPadding(0, dp(24), 0, 0) })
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