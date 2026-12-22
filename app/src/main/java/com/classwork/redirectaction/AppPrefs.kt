package com.classwork.redirectaction

import android.content.Context

internal object AppPrefs {
    private const val PREFS = "redirect_guard_settings"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_ENABLED = "guard_enabled"
    private const val KEY_SHOPEE = "block_shopee"
    private const val KEY_CUSTOM_HOSTS = "custom_hosts"
    private const val KEY_APP_TO_APP_ENABLED = "app_to_app_enabled"
    private const val KEY_APP_TO_APP_DISCLOSURE = "app_to_app_disclosure_accepted"
    private const val KEY_SHOPEE_APP = "block_shopee_app"
    private const val KEY_CUSTOM_PACKAGES = "custom_blocked_packages"
    private const val KEY_DNS_VPN_ENABLED = "dns_vpn_enabled"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDnsVpnEnabled(context: Context) =
        prefs(context).getBoolean(KEY_DNS_VPN_ENABLED, false)

    fun setDnsVpnEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_DNS_VPN_ENABLED, value).apply()
    }

    fun language(context: Context): String {
        val saved = prefs(context).getString(KEY_LANGUAGE, null)
        if (saved != null) return saved
        return if (context.resources.configuration.locales[0].language == "th") "th" else "en"
    }

    fun setLanguage(context: Context, value: String) {
        prefs(context).edit().putString(KEY_LANGUAGE, if (value == "th") "th" else "en").apply()
    }

    fun isEnabled(context: Context) = prefs(context).getBoolean(KEY_ENABLED, true)
    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun blocksShopee(context: Context) = prefs(context).getBoolean(KEY_SHOPEE, true)
    fun setBlocksShopee(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOPEE, value).apply()
    }

    fun customHosts(context: Context): Set<String> =
        prefs(context).getString(KEY_CUSTOM_HOSTS, "").orEmpty()
            .split(Regex("[,\\s]+"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

    fun setCustomHosts(context: Context, value: String) {
        prefs(context).edit().putString(KEY_CUSTOM_HOSTS, value.trim()).apply()
    }

    fun isAppToAppEnabled(context: Context) =
        prefs(context).getBoolean(KEY_APP_TO_APP_ENABLED, false)

    fun setAppToAppEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_APP_TO_APP_ENABLED, value).apply()
    }

    fun hasAcceptedAppToAppDisclosure(context: Context) =
        prefs(context).getBoolean(KEY_APP_TO_APP_DISCLOSURE, false)

    fun setAcceptedAppToAppDisclosure(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_APP_TO_APP_DISCLOSURE, value).apply()
    }

    fun blocksShopeeApp(context: Context) =
        prefs(context).getBoolean(KEY_SHOPEE_APP, true)

    fun setBlocksShopeeApp(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOPEE_APP, value).apply()
    }

    fun customBlockedPackages(context: Context): Set<String> =
        AppLaunchPolicy.normalizePackageNames(
            prefs(context).getString(KEY_CUSTOM_PACKAGES, "").orEmpty()
                .split(Regex("[,\\s]+"))
        )

    fun setCustomBlockedPackages(context: Context, value: String) {
        prefs(context).edit().putString(KEY_CUSTOM_PACKAGES, value.trim()).apply()
    }
}

internal object Texts {
    fun get(context: Context, thai: String, english: String): String =
        if (AppPrefs.language(context) == "th") thai else english
}