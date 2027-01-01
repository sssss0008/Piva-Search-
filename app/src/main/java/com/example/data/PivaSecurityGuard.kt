package com.example.data

import android.util.Log
import com.example.BuildConfig
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.Locale

/**
 * Centralized security, privacy, SSRF protection, and log redaction guard for Piva Search.
 *
 * Guarantees:
 * 1. Never exposes critical user PII (emails, UIDs, OAuth/JWT tokens, API keys, passwords,
 *    or sensitive query strings) to public logs, crash dumps, or error messages.
 * 2. Strictly validates outbound URLs before crawling/scraping/fetching so private LAN,
 *    loopback, link-local, cloud metadata (`169.254.169.254`), and unsafe schemes
 *    (`file://`, `content://`, `javascript:`, `data:`) are always blocked.
 */
object PivaSecurityGuard {

    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val BEARER_OR_JWT_REGEX = Regex("""(?i)\b(Bearer\s+[A-Za-z0-9\-._~+/]+=*|eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,})""")
    private val API_KEY_REGEX = Regex("""\b(AIza[0-9A-Za-z_\-]{20,}|ya29\.[0-9A-Za-z_\-]{20,}|sk-[0-9A-Za-z]{16,}|ghp_[0-9A-Za-z]{20,}|AKIA[0-9A-Z]{16})\b""")
    private val SENSITIVE_QUERY_PARAM_REGEX = Regex(
        """(?i)([?&](?:token|access_token|id_token|refresh_token|api_key|apikey|key|secret|password|passwd|auth|authorization|session|cookie|sig|signature)=)([^&#\s]+)"""
    )
    private val USER_UID_PATH_REGEX = Regex("""(/users/)([^/\s]+)""")

    private val BLOCKED_HOST_SUFFIXES = listOf(
        ".local", ".localhost", ".internal", ".intranet", ".lan", ".home.arpa", ".corp"
    )

    private val BLOCKED_EXACT_HOSTS = setOf(
        "localhost",
        "ip6-localhost",
        "ip6-loopback",
        "metadata.google.internal",
        "metadata.goog",
        "instance-data",
        "0.0.0.0",
        "::1",
        "::"
    )

    /**
     * Redacts emails, tokens, API keys, sensitive query parameters, and user UIDs from any
     * diagnostic string before it can ever reach Logcat or user-visible error text.
     */
    fun redactSensitiveText(input: String?): String {
        if (input.isNullOrBlank()) return ""
        var out = input
        out = BEARER_OR_JWT_REGEX.replace(out, "[REDACTED_TOKEN]")
        out = API_KEY_REGEX.replace(out, "[REDACTED_KEY]")
        out = SENSITIVE_QUERY_PARAM_REGEX.replace(out, "$1[REDACTED]")
        out = EMAIL_REGEX.replace(out, "[REDACTED_EMAIL]")
        out = USER_UID_PATH_REGEX.replace(out, "$1[REDACTED_UID]")
        return out
    }

    /**
     * Masks user UIDs in Firestore or file paths for safe diagnostics.
     */
    fun sanitizePathForDiagnostics(path: String?): String {
        if (path.isNullOrBlank()) return "unknown"
        return redactSensitiveText(path)
    }

    /**
     * Validates that a URL is strictly a public `http://` or `https://` web endpoint and NOT a
     * private/loopback/link-local/metadata address or dangerous local scheme.
     */
    fun isSafePublicHttpUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.length < 8 || trimmed.length > 4096) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
        if (scheme != "https" && scheme != "http") return false
        // Reject embedded userinfo credentials like https://user:pass@host
        if (!uri.rawUserInfo.isNullOrBlank()) return false
        val host = uri.host?.lowercase(Locale.US)?.trimEnd('.') ?: return false
        if (host.isBlank() || !host.contains(".")) {
            // Single-label hosts like "localhost" or "searxng" or raw integer IPv4 are never public web hosts
            if (host.startsWith("[") && host.endsWith("]")) {
                return !isPrivateOrReservedIpLiteral(host.removePrefix("[").removeSuffix("]"))
            }
            return false
        }
        if (host in BLOCKED_EXACT_HOSTS) return false
        if (BLOCKED_HOST_SUFFIXES.any { host.endsWith(it) }) return false
        if (isPrivateOrReservedIpLiteral(host)) return false
        return true
    }

    /**
     * Checks whether a host literal is an IPv4/IPv6 loopback, RFC1918 private, link-local,
     * CGNAT (`100.64.0.0/10`), multicast, or unspecified address.
     */
    fun isPrivateOrReservedIpLiteral(hostRaw: String): Boolean {
        val host = hostRaw.trim().removePrefix("[").removeSuffix("]")
        // Quick IPv4 numeric check (also handles standard dotted quad)
        val ipv4Parts = host.split(".")
        if (ipv4Parts.size == 4 && ipv4Parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            return when {
                a == 0 -> true                                // 0.0.0.0/8
                a == 10 -> true                               // 10.0.0.0/8 (RFC1918)
                a == 127 -> true                              // 127.0.0.0/8 (Loopback)
                a == 169 && b == 254 -> true                  // 169.254.0.0/16 (Link-local / Cloud Metadata)
                a == 172 && b in 16..31 -> true               // 172.16.0.0/12 (RFC1918)
                a == 192 && b == 168 -> true                  // 192.168.0.0/16 (RFC1918)
                a == 100 && b in 64..127 -> true              // 100.64.0.0/10 (CGNAT)
                a >= 224 -> true                              // Multicast / Reserved
                else -> false
            }
        }
        // IPv6 literal check (only when string contains ':')
        if (host.contains(":")) {
            val lower = host.lowercase(Locale.US)
            if (lower == "::1" || lower == "::" || lower.startsWith("fe80:") ||
                lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("::ffff:")
            ) {
                return true
            }
            return runCatching {
                val addr = InetAddress.getByName(host)
                isPrivateInetAddress(addr)
            }.getOrDefault(true)
        }
        return false
    }

    fun isPrivateInetAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress || addr.isMulticastAddress
        ) {
            return true
        }
        if (addr is Inet4Address) {
            val bytes = addr.address
            val a = bytes[0].toInt() and 0xFF
            val b = bytes[1].toInt() and 0xFF
            if (a == 0 || a == 10 || a == 127 || (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
                (a == 100 && b in 64..127) || a >= 224
            ) {
                return true
            }
        } else if (addr is Inet6Address) {
            val firstByte = addr.address[0].toInt() and 0xFF
            // Unique local fc00::/7 or link-local fe80::/10
            if ((firstByte and 0xFE) == 0xFC || firstByte == 0xFE) return true
        }
        return false
    }

    fun safeLogDebug(tag: String, message: String) {
        if (!BuildConfig.DEBUG) return
        runCatching { Log.d(tag, redactSensitiveText(message)) }
    }

    fun safeLogWarn(tag: String, message: String, error: Throwable? = null) {
        if (!BuildConfig.DEBUG) return
        val cleanMsg = redactSensitiveText(message)
        runCatching {
            if (error != null) Log.w(tag, "$cleanMsg (${error.javaClass.simpleName})")
            else Log.w(tag, cleanMsg)
        }
    }

    fun safeLogError(tag: String, message: String, error: Throwable? = null) {
        if (!BuildConfig.DEBUG) return
        val cleanMsg = redactSensitiveText(message)
        runCatching {
            if (error != null) Log.e(tag, "$cleanMsg (${error.javaClass.simpleName})")
            else Log.e(tag, cleanMsg)
        }
    }
}
