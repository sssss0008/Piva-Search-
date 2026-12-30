package com.example.ui

import java.util.Locale

/**
 * OAuth & Cloud Sign-In Compatibility Helper for Piva's In-App Browser:
 * Ensures Google / Gmail OAuth flows on cloud sites (Claude.ai, Google Cloud, Gmail,
 * ChatGPT, Auth0, GitHub, Microsoft, Apple) succeed cleanly without tracker-blocker,
 * query-param stripping, cookie-banner JS, or WebView `; wv` User-Agent interference.
 */
object PivaOAuthWebSupport {

    /**
     * Clean modern Chrome Mobile User-Agent (explicitly free of `; wv` so Google OAuth
     * never blocks sign-in with `403 disallowed_useragent`).
     */
    const val CLEAN_CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.200 Mobile Safari/537.36"

    private val AUTH_AND_CLOUD_HOST_SUFFIXES = listOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "apis.google.com",
        "gstatic.com",
        "googleusercontent.com",
        "myaccount.google.com",
        "mail.google.com",
        "cloud.google.com",
        "console.cloud.google.com",
        "console.firebase.google.com",
        "firebaseapp.com",
        "identitytoolkit.googleapis.com",
        "securetoken.googleapis.com",
        "claude.ai",
        "anthropic.com",
        "console.anthropic.com",
        "chatgpt.com",
        "auth.openai.com",
        "openai.com",
        "auth0.com",
        "login.microsoftonline.com",
        "login.live.com",
        "appleid.apple.com",
        "idmsa.apple.com",
        "github.com",
        "okta.com",
        "clerk.accounts.dev",
        "cloudflare.com",
        "challenges.cloudflare.com"
    )

    fun extractHost(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val afterScheme = rawUrl.trim().substringAfter("://", "")
        if (afterScheme.isBlank()) return ""
        return afterScheme
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .lowercase(Locale.US)
            .removePrefix("www.")
    }

    /**
     * Returns true if the URL belongs to an OAuth provider, Gmail/Google Cloud sign-in flow,
     * Claude/Anthropic login, Cloudflare verification, or standard SSO callback.
     */
    fun isAuthOrCloudLoginUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val lower = rawUrl.trim().lowercase(Locale.US)
        val host = extractHost(lower)
        if (host.isNotBlank() && AUTH_AND_CLOUD_HOST_SUFFIXES.any { suffix ->
                host == suffix || host.endsWith(".$suffix")
            }
        ) {
            return true
        }
        return lower.contains("/oauth") ||
            lower.contains("/o/oauth2") ||
            lower.contains("/signin") ||
            lower.contains("/sign-in") ||
            lower.contains("/login") ||
            lower.contains("auth/callback") ||
            lower.contains("gsi/client") ||
            lower.contains("accounts.google.com")
    }

    /**
     * Returns true if privacy scripts (farbling, cookie-auto-reject, cosmetic ad-block, URL param stripping)
     * MUST be bypassed for this URL so OAuth tokens, Cloudflare Turnstile, and Google Sign-In never break.
     */
    fun shouldBypassPrivacyRewritesForAuth(rawUrl: String?): Boolean = isAuthOrCloudLoginUrl(rawUrl)
}
