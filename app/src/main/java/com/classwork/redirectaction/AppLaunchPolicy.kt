package com.classwork.redirectaction

internal object AppLaunchPolicy {
    const val SHOPEE_TH_PACKAGE = "com.shopee.th"

    private val packageNamePattern = Regex("^[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+$")

    fun normalizePackageNames(values: Collection<String>): Set<String> =
        values.map { it.trim() }
            .filter { it.isNotEmpty() && packageNamePattern.matches(it) }
            .toSet()

    fun blockedPackages(
        blockShopeeApp: Boolean,
        customPackages: Collection<String>
    ): Set<String> = buildSet {
        if (blockShopeeApp) add(SHOPEE_TH_PACKAGE)
        addAll(normalizePackageNames(customPackages))
    }

    /**
     * This is a reactive guard: AccessibilityService reports the foreground
     * window after Android has started switching to it. It cannot prevent the
     * target Activity from starting before the event is delivered.
     */
    fun shouldBlockLaunch(
        targetPackage: String?,
        sourcePackage: String?,
        blockedPackages: Set<String>,
        ownPackage: String,
        homePackages: Set<String>,
        transientSystemPackages: Set<String>
    ): Boolean {
        val target = targetPackage?.trim().orEmpty()
        val source = sourcePackage?.trim().orEmpty()

        if (target.isEmpty() || source.isEmpty()) return false
        if (target == ownPackage || target == source) return false
        if (target !in blockedPackages) return false
        if (source == ownPackage) return false
        if (source in homePackages || source in transientSystemPackages) return false
        return true
    }
}