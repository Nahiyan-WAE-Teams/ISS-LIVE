package com.example.core.network

import java.net.URI

object UrlValidator {
    private val allowedSchemes = setOf("https", "http")

    fun isValidStreamUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            scheme in allowedSchemes && host.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun isSecureHttps(rawUrl: String): Boolean {
        return try {
            URI(rawUrl.trim()).scheme?.equals("https", ignoreCase = true) == true
        } catch (_: Exception) {
            false
        }
    }
}
