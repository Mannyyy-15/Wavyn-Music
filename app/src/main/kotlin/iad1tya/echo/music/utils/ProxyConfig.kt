package iad1tya.echo.music.utils

import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class ProxyKind {
    DIRECT,
    HTTP,
    SOCKS,
}

data class ProxySettings(
    val enabled: Boolean,
    val kind: ProxyKind,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val failClosed: Boolean = false,
) {
    val isValid: Boolean
        get() = ProxyConfig.validate(this) == null

    fun normalized(): ProxySettings = copy(
        host = ProxyConfig.normalizeHost(host),
        username = username.trim(),
    )

    fun toJavaProxy(): Proxy {
        if (!enabled || kind == ProxyKind.DIRECT) return Proxy.NO_PROXY
        val javaType = when (kind) {
            ProxyKind.HTTP -> Proxy.Type.HTTP
            ProxyKind.SOCKS -> Proxy.Type.SOCKS
            ProxyKind.DIRECT -> Proxy.Type.DIRECT
        }
        return Proxy(javaType, InetSocketAddress.createUnresolved(ProxyConfig.normalizeHost(host), port))
    }

    override fun toString(): String =
        "ProxySettings(enabled=$enabled, kind=$kind, host=$host, port=$port, " +
            "username=${if (username.isEmpty()) "" else "***"}, " +
            "password=${if (password.isEmpty()) "" else "***"}, " +
            "failClosed=$failClosed)"
}

/**
 * Pure-JVM parser and validator for HTTP and SOCKS5 proxy settings.
 */
object ProxyConfig {

    private const val INVALID_SCHEME_PREFIX = "invalid-scheme:"

    fun parse(
        enabled: Boolean,
        typeName: String?,
        rawUrl: String?,
        failClosed: Boolean,
    ): ProxySettings = parse(
        enabled = enabled,
        typeName = typeName,
        rawUrl = rawUrl,
        failClosed = failClosed,
        fallbackUsername = "",
        fallbackPassword = "",
    )

    fun parse(
        enabled: Boolean,
        typeName: String?,
        rawUrl: String?,
        failClosed: Boolean,
        fallbackUsername: String,
        fallbackPassword: String,
    ): ProxySettings {
        val trimmedUrl = rawUrl?.trim().orEmpty()
        val typeKind = parseKind(typeName)

        if (trimmedUrl.isEmpty()) {
            return ProxySettings(
                enabled = enabled,
                kind = if (enabled) typeKind ?: ProxyKind.HTTP else ProxyKind.DIRECT,
                host = "",
                port = 0,
                username = fallbackUsername.trim(),
                password = fallbackPassword,
                failClosed = failClosed,
            )
        }

        val schemeMatch = SCHEME_REGEX.find(trimmedUrl)
        val explicitScheme = schemeMatch?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        val schemeKind = when (explicitScheme) {
            "http", "https" -> ProxyKind.HTTP
            "socks", "socks4", "socks4a", "socks5", "socks5h" -> ProxyKind.SOCKS
            null -> null
            else -> null
        }
        val unknownScheme = explicitScheme != null && schemeKind == null

        val resolvedKind = when {
            unknownScheme -> typeKind ?: ProxyKind.HTTP
            schemeKind != null -> schemeKind
            typeKind != null -> typeKind
            enabled -> ProxyKind.HTTP
            else -> ProxyKind.DIRECT
        }

        if (unknownScheme) {
            return ProxySettings(
                enabled = enabled,
                kind = resolvedKind,
                host = "$INVALID_SCHEME_PREFIX$explicitScheme",
                port = 0,
                username = fallbackUsername.trim(),
                password = fallbackPassword,
                failClosed = failClosed,
            )
        }

        val authorityParsed = parseAuthority(trimmedUrl, hasScheme = explicitScheme != null)
        val user = authorityParsed.username ?: fallbackUsername.trim()
        val pass = authorityParsed.password ?: fallbackPassword

        return ProxySettings(
            enabled = enabled,
            kind = resolvedKind,
            host = normalizeHost(authorityParsed.host),
            port = authorityParsed.port,
            username = user,
            password = pass,
            failClosed = failClosed,
        )
    }

    fun validate(settings: ProxySettings): String? {
        if (!settings.enabled || settings.kind == ProxyKind.DIRECT) return null
        val host = normalizeHost(settings.host)
        if (host.startsWith(INVALID_SCHEME_PREFIX)) {
            val scheme = host.removePrefix(INVALID_SCHEME_PREFIX)
            return "Unsupported proxy scheme: $scheme"
        }
        if (host.isBlank()) return "Proxy host is required"
        if (!isValidHost(host)) return "Proxy host is invalid"
        if (settings.port !in 1..65535) return "Proxy port must be between 1 and 65535"
        return null
    }

    internal fun normalizeHost(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length >= 2) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
    }

    internal fun isValidHost(raw: String): Boolean {
        val host = normalizeHost(raw).trimEnd('.')
        if (host.isEmpty() || host.length > 253) return false

        if (host.contains(':')) {
            return runCatching { InetAddress.getByName(host) is Inet6Address }.getOrDefault(false)
        }

        val labels = host.split('.')
        if (labels.any { label ->
                label.isEmpty() ||
                    label.length > 63 ||
                    !label.first().isAsciiAlnum() ||
                    !label.last().isAsciiAlnum() ||
                    label.any { !it.isAsciiAlnum() && it != '-' }
            }
        ) {
            return false
        }

        if (labels.all { label -> label.all(Char::isDigit) }) {
            return labels.size == 4 && labels.all { label ->
                val octet = label.toIntOrNull()
                octet != null && octet in 0..255
            }
        }
        return true
    }

    private fun parseKind(typeName: String?): ProxyKind? =
        when (typeName?.trim()?.uppercase(Locale.ROOT)) {
            "DIRECT", "NONE" -> ProxyKind.DIRECT
            "HTTP", "HTTPS" -> ProxyKind.HTTP
            "SOCKS", "SOCKS4", "SOCKS4A", "SOCKS5", "SOCKS5H" -> ProxyKind.SOCKS
            else -> null
        }

    private data class AuthorityParts(
        val host: String,
        val port: Int,
        val username: String?,
        val password: String?,
    )

    private fun parseAuthority(raw: String, hasScheme: Boolean): AuthorityParts {
        val candidate = if (hasScheme) raw else "http://$raw"
        val uri = runCatching { URI(candidate) }.getOrNull()
        if (uri != null && !uri.host.isNullOrBlank()) {
            val (user, pass) = splitUserInfo(uri.rawUserInfo)
            return AuthorityParts(
                host = uri.host,
                port = if (uri.port > 0) uri.port else 0,
                username = user,
                password = pass,
            )
        }

        // Manual fallback for malformed ports (e.g. host:abc, host:99999) or bare IPv6 literals.
        val withoutScheme = raw.substringAfter("://", raw)
        val authority = withoutScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .trim()

        val atIndex = authority.lastIndexOf('@')
        val userInfo = if (atIndex >= 0) authority.substring(0, atIndex) else null
        val hostPort = if (atIndex >= 0) authority.substring(atIndex + 1) else authority
        val (user, pass) = splitUserInfo(userInfo)

        return if (hostPort.startsWith("[")) {
            val closeBracket = hostPort.indexOf(']')
            if (closeBracket < 0) {
                AuthorityParts(hostPort, 0, user, pass)
            } else {
                val host = hostPort.substring(1, closeBracket)
                val remainder = hostPort.substring(closeBracket + 1)
                val port = if (remainder.startsWith(":")) {
                    parsePortToken(remainder.substring(1))
                } else {
                    0
                }
                AuthorityParts(host, port, user, pass)
            }
        } else {
            val colonCount = hostPort.count { it == ':' }
            if (colonCount == 1) {
                val colon = hostPort.indexOf(':')
                val host = hostPort.substring(0, colon)
                val portToken = hostPort.substring(colon + 1)
                AuthorityParts(host, parsePortToken(portToken), user, pass)
            } else {
                // Zero colons (host only) or multiple colons (bare IPv6 literal).
                AuthorityParts(hostPort, 0, user, pass)
            }
        }
    }

    private fun parsePortToken(token: String): Int {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.toIntOrNull() ?: -1
    }

    private fun splitUserInfo(rawUserInfo: String?): Pair<String?, String?> {
        if (rawUserInfo.isNullOrEmpty()) return null to null
        val colon = rawUserInfo.indexOf(':')
        return if (colon < 0) {
            decodeComponent(rawUserInfo) to ""
        } else {
            decodeComponent(rawUserInfo.substring(0, colon)) to
                decodeComponent(rawUserInfo.substring(colon + 1))
        }
    }

    private fun decodeComponent(value: String): String =
        runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)

    private fun Char.isAsciiAlnum(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    private val SCHEME_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://")
}
