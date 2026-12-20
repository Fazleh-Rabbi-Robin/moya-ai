package com.robin.moya.domain.usecases

import java.net.URI

object SafeUrl {
    /** Returns a clean https URL, or null if it is not a plain web address. */
    fun normalize(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() || it.isISOControl() }) return null
        return try {
            val uri = URI(text)
            val host = uri.host
            if (uri.scheme?.lowercase() != "https" || host.isNullOrBlank() || !host.contains('.')) {
                null
            } else if (uri.userInfo != null) {
                null
            } else {
                text
            }
        } catch (e: Exception) {
            null
        }
    }
}
