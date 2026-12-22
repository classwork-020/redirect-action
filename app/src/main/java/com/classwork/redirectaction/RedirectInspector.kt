package com.classwork.redirectaction

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

internal sealed class InspectionResult {
    data class Blocked(val destination: URI, val redirects: Int) : InspectionResult()
    data class Clear(val destination: URI, val redirects: Int) : InspectionResult()
    data class Unverified(val at: URI, val reason: String, val redirects: Int) : InspectionResult()
}

internal object RedirectInspector {
    private const val MAX_REDIRECTS = 8
    private const val TIMEOUT_MS = 3000
    private val redirectCodes = setOf(301, 302, 303, 307, 308)

    fun inspect(start: URI, blockShopee: Boolean, customHosts: Set<String>): InspectionResult {
        var current = start
        val visited = mutableSetOf<String>()

        for (redirects in 0..MAX_REDIRECTS) {
            if (DestinationPolicy.isBlocked(current, blockShopee, customHosts)) {
                return InspectionResult.Blocked(current, redirects)
            }
            if (!DestinationPolicy.isSafeToProbe(current)) {
                return InspectionResult.Unverified(
                    current, "The destination could not be safely verified.", redirects
                )
            }
            if (!visited.add(current.normalize().toString())) {
                return InspectionResult.Unverified(current, "A redirect loop was detected.", redirects)
            }

            val response = request(current) ?: return InspectionResult.Unverified(
                current,
                "The server could not be checked. The link was not opened automatically.",
                redirects
            )

            if (response.statusCode in redirectCodes) {
                val location = response.location ?: return InspectionResult.Unverified(
                    current, "The server returned a redirect without a destination.", redirects
                )
                val next = runCatching { current.resolve(location) }.getOrNull()
                    ?: return InspectionResult.Unverified(current, "The redirect destination was invalid.", redirects)
                val scheme = next.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") {
                    return InspectionResult.Unverified(next, "The redirect uses a non-web scheme.", redirects + 1)
                }
                // Inspect the Location before making any request to the next destination.
                if (DestinationPolicy.isBlocked(next, blockShopee, customHosts)) {
                    return InspectionResult.Blocked(next, redirects + 1)
                }
                current = next
                continue
            }

            if (response.statusCode in 200..299) {
                return InspectionResult.Clear(current, redirects)
            }
            return InspectionResult.Unverified(
                current, "The server returned HTTP ${response.statusCode}.", redirects
            )
        }

        return InspectionResult.Unverified(
            current, "The link exceeded the maximum redirect count.", MAX_REDIRECTS
        )
    }

    private data class Response(val statusCode: Int, val location: String?)

    private fun request(uri: URI): Response? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(uri.toString()).openConnection() as? HttpURLConnection ?: return null
            connection.instanceFollowRedirects = false
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.useCaches = false
            connection.setRequestProperty("Range", "bytes=0-0")
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Cache-Control", "no-cache")
            Response(connection.responseCode, connection.getHeaderField("Location"))
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}