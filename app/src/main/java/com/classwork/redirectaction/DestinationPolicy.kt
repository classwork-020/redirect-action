package com.classwork.redirectaction

import java.net.InetAddress
import java.net.URI

internal object DestinationPolicy {
    private val shopeeDomains = setOf(
        "shopee.co.th", "shopee.com", "shopee.sg", "shopee.com.my",
        "shopee.ph", "shopee.vn", "shopee.tw", "shopee.co.id",
        "shopee.com.br", "shopee.pl", "shopee.cl", "shopee.com.mx",
        "shopee.com.co", "shopee.com.ar", "shopee.com.tr", "shopee.es"
    )

    fun normalizeHost(raw: String?): String? {
        val value = raw?.trim()?.lowercase()?.trimEnd('.') ?: return null
        if (value.isBlank()) return null
        return value.removePrefix("*.")
    }

    fun normalizeCustomHosts(values: Collection<String>): Set<String> =
        values.mapNotNull { raw ->
            val candidate = raw.trim()
            val host = runCatching {
                if (candidate.contains("://")) URI(candidate).host
                else candidate.removePrefix("*.").substringBefore('/').substringBefore(':')
            }.getOrNull()
            normalizeHost(host)
        }.toSet()

    fun isBlocked(uri: URI, blockShopee: Boolean, customHosts: Set<String>): Boolean {
        val host = normalizeHost(uri.host) ?: return false
        return isBlockedHost(host, blockShopee, customHosts)
    }

    fun isBlockedHost(rawHost: String, blockShopee: Boolean, customHosts: Set<String>): Boolean {
        val host = normalizeHost(rawHost) ?: return false
        val builtInMatch = blockShopee && shopeeDomains.any { matchesDomain(host, it) }
        val customMatch = customHosts.any { matchesDomain(host, it) }
        return builtInMatch || customMatch
    }

    fun matchesDomain(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")

    fun isSafeToProbe(uri: URI): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false
        if (uri.userInfo != null) return false
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) return false
        val host = normalizeHost(uri.host) ?: return false
        if (!host.contains('.') || host.endsWith(".local") ||
            host.endsWith(".localhost") || host.endsWith(".internal") ||
            host == "localhost"
        ) return false
        return try {
            val addresses = InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.all { address ->
                !address.isAnyLocalAddress && !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress && !address.isSiteLocalAddress &&
                    !address.isMulticastAddress
            }
        } catch (_: Exception) {
            false
        }
    }
}