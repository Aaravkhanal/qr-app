package com.ritikqrscanner.app.domain.qr

import java.net.IDN
import java.net.URI
import java.util.Locale

object UrlSafetyChecker {
    enum class Warning { NON_HTTPS, SHORTENER, LOOKALIKE }

    data class Assessment(val valid: Boolean, val warnings: Set<Warning> = emptySet())

    private val shorteners = setOf("bit.ly", "t.co", "tinyurl.com", "goo.gl", "ow.ly", "is.gd", "rb.gy", "cutt.ly", "buff.ly")
    private val brands = setOf("google", "paypal", "microsoft", "apple", "amazon", "instagram", "whatsapp")

    fun assess(url: String): Assessment {
        val invalid = Assessment(false)
        if (url.any { it.isWhitespace() || it.isISOControl() || it == '\\' ||
                Character.getType(it) == Character.FORMAT.toInt() }) return invalid
        val uri = runCatching { URI(url) }.getOrNull() ?: return invalid
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return invalid
        if (scheme !in setOf("http", "https") || uri.rawAuthority.isNullOrEmpty() || '@' in uri.rawAuthority) return invalid
        val authority = uri.rawAuthority
        val rawHost = uri.host ?: authority.substringBeforeLast(':', authority).takeIf {
            ':' !in authority || authority.substringAfterLast(':').toIntOrNull() in 1..65535
        } ?: return invalid
        val host = if (rawHost.startsWith('[') && rawHost.endsWith(']')) rawHost else
            runCatching { IDN.toASCII(rawHost, IDN.USE_STD3_ASCII_RULES) }.getOrNull() ?: return invalid
        if (host.isBlank() || uri.port > 65535) return invalid
        val normalized = host.lowercase(Locale.ROOT).trimEnd('.')
        if (normalized.isBlank()) return invalid
        val labels = normalized.split('.')
        return Assessment(true, buildSet {
            if (scheme != "https") add(Warning.NON_HTTPS)
            if (shorteners.any { normalized == it || normalized.endsWith(".$it") }) add(Warning.SHORTENER)
            if (rawHost.any { it.code > 127 } || labels.any { it.startsWith("xn--") } ||
                labels.any { label ->
                    val similar = label.replace('0', 'o').replace('1', 'l').replace('3', 'e')
                    similar != label && similar in brands
                } || labels.dropLast(2).any { it in brands } && labels.getOrNull(labels.size - 2) !in brands
            ) add(Warning.LOOKALIKE)
        })
    }
}
