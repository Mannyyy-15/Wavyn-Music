package iad1tya.echo.music.utils

import okhttp3.Credentials
import java.io.IOException
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.Locale

/**
 * Runtime HTTP/SOCKS5 proxy router backed by a dynamic [ProxySelector] and
 * JDK [Authenticator]. Pure JVM/OkHttp friendly (no Android dependencies).
 */
object ProxyRouter {

    private const val FAIL_CLOSED_MESSAGE = "Proxy enabled but misconfigured (fail-closed)"
    private const val FAIL_CLOSED_HOST = "proxy-misconfigured.invalid"
    private const val FAIL_CLOSED_PORT = 9

    @Volatile
    var current: ProxySettings = ProxySettings(
        enabled = false,
        kind = ProxyKind.DIRECT,
        host = "",
        port = 0,
    )
        private set

    @Volatile
    private var defaultAuthenticatorInstalled = false

    val authenticator: Authenticator = object : Authenticator() {
        override fun getPasswordAuthentication(): PasswordAuthentication? {
            val settings = current
            if (!settings.enabled || settings.kind == ProxyKind.DIRECT || !settings.isValid) {
                return null
            }
            if (settings.username.isEmpty()) return null
            val requestedHost = requestingHost?.let { ProxyConfig.normalizeHost(it).lowercase(Locale.ROOT) }
                ?: return null
            val configuredHost = ProxyConfig.normalizeHost(settings.host).lowercase(Locale.ROOT)
            if (requestedHost != configuredHost) return null
            if (requestingPort > 0 && requestingPort != settings.port) return null
            return PasswordAuthentication(settings.username, settings.password.toCharArray())
        }
    }

    val selector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> {
            val scheme = uri?.scheme?.lowercase(Locale.ROOT)
            if (scheme == "file" || scheme == "content") {
                return listOf(Proxy.NO_PROXY)
            }
            val settings = current
            if (!settings.enabled || settings.kind == ProxyKind.DIRECT) {
                return listOf(Proxy.NO_PROXY)
            }
            if (!settings.isValid) {
                if (settings.failClosed) {
                    throw IOException(FAIL_CLOSED_MESSAGE)
                }
                return listOf(Proxy.NO_PROXY)
            }
            return listOf(settings.toJavaProxy())
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
    }

    fun apply(settings: ProxySettings) {
        val normalized = settings.normalized()
        current = normalized
        if (normalized.enabled && normalized.isValid && normalized.username.isNotEmpty() && !defaultAuthenticatorInstalled) {
            synchronized(this) {
                if (!defaultAuthenticatorInstalled) {
                    Authenticator.setDefault(authenticator)
                    defaultAuthenticatorInstalled = true
                }
            }
        }
    }

    fun basicProxyAuthHeader(): String? {
        val settings = current
        if (!settings.enabled || settings.kind != ProxyKind.HTTP || !settings.isValid) return null
        if (settings.username.isEmpty()) return null
        return Credentials.basic(settings.username, settings.password)
    }

    fun failClosedProxy(): Proxy =
        Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(FAIL_CLOSED_HOST, FAIL_CLOSED_PORT))
}
