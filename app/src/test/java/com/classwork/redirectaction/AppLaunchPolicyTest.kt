package com.classwork.redirectaction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLaunchPolicyTest {
    private val homePackages = setOf("com.android.launcher3")
    private val systemPackages = setOf("com.android.systemui")

    @Test
    fun buildsShopeeAndCustomBlockList() {
        val blocked = AppLaunchPolicy.blockedPackages(
            blockShopeeApp = true,
            customPackages = listOf(" com.example.store ", "invalid-package")
        )

        assertEquals(setOf("com.shopee.th", "com.example.store"), blocked)
    }

    @Test
    fun blocksTargetOpenedByAnotherApp() {
        assertTrue(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.shopee.th",
            sourcePackage = "com.example.video",
            blockedPackages = setOf("com.shopee.th"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
    }

    @Test
    fun allowsUserLaunchFromHomeScreen() {
        assertFalse(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.shopee.th",
            sourcePackage = "com.android.launcher3",
            blockedPackages = setOf("com.shopee.th"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
    }

    @Test
    fun failsOpenWhenSourceIsUnknownOrSystemUi() {
        assertFalse(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.shopee.th",
            sourcePackage = null,
            blockedPackages = setOf("com.shopee.th"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
        assertFalse(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.shopee.th",
            sourcePackage = "com.android.systemui",
            blockedPackages = setOf("com.shopee.th"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
    }

    @Test
    fun ignoresAppsNotInTheBlockListAndOwnPackage() {
        assertFalse(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.example.other",
            sourcePackage = "com.example.video",
            blockedPackages = setOf("com.shopee.th"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
        assertFalse(AppLaunchPolicy.shouldBlockLaunch(
            targetPackage = "com.classwork.redirectaction",
            sourcePackage = "com.example.video",
            blockedPackages = setOf("com.classwork.redirectaction"),
            ownPackage = "com.classwork.redirectaction",
            homePackages = homePackages,
            transientSystemPackages = systemPackages
        ))
    }

    @Test
    fun normalizesOnlyValidPackageNames() {
        assertEquals(
            setOf("com.valid.app", "org.example_1.client"),
            AppLaunchPolicy.normalizePackageNames(
                listOf("com.valid.app", "not-a-package", "org.example_1.client", "")
            )
        )
    }
}