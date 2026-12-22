package com.classwork.redirectaction

import java.net.URI
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestinationPolicyTest {
    @Test
    fun blocksShopeeRootAndSubdomains() {
        assertTrue(DestinationPolicy.isBlocked(
            URI("https://shopee.co.th/search?keyword=test"), true, emptySet()
        ))
        assertTrue(DestinationPolicy.isBlocked(
            URI("https://mall.shopee.co.th/product/123"), true, emptySet()
        ))
    }

    @Test
    fun doesNotBlockLookalikeDomains() {
        assertFalse(DestinationPolicy.isBlocked(
            URI("https://shopee.co.th.attacker.example/path"), true, emptySet()
        ))
    }

    @Test
    fun customRulesMatchSubdomainsButNotLookalikes() {
        val custom = DestinationPolicy.normalizeCustomHosts(listOf("ads.example.com"))
        assertTrue(DestinationPolicy.isBlocked(
            URI("https://cdn.ads.example.com/banner"), false, custom
        ))
        assertFalse(DestinationPolicy.isBlocked(
            URI("https://notexample.com/"), false, custom
        ))
    }

    @Test
    fun disablingShopeeRuleDoesNotBlockShopeeByDefault() {
        assertFalse(DestinationPolicy.isBlocked(
            URI("https://shopee.co.th/"), false, emptySet()
        ))
    }
}