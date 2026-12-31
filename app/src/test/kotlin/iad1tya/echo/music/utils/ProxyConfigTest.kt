package iad1tya.echo.music.utils

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI

class ProxyConfigTest {

    @Before
    fun setUp() {
        resetRouter()
    }

    @After
    fun tearDown() {
        resetRouter()
    }

    @Test
    fun parse_hostAndPort_usesExplicitTypeOrDefaultsToHttpWhenEnabled() {
        val http = ProxyConfig.parse(
            enabled = true,
            typeName = "HTTP",
            rawUrl = "127.0.0.1:8080",
            failClosed = false,
        )
        assertTrue(http.enabled)
        assertEquals(ProxyKind.HTTP, http.kind)
        assertEquals("127.0.0.1", http.host)
        assertEquals(8080, http.port)
        assertEquals("", http.username)
        assertEquals("", http.password)
        assertTrue(http.isValid)

        val defaulted = ProxyConfig.parse(
            enabled = true,
            typeName = null,
            rawUrl = "proxy.example.com:3128",
            failClosed = true,
        )
        assertEquals(ProxyKind.HTTP, defaulted.kind)
        assertEquals("proxy.example.com", defaulted.host)
        assertEquals(3128, defaulted.port)
        assertTrue(defaulted.failClosed)
        assertTrue(defaulted.isValid)

        val socks = ProxyConfig.parse(
            enabled = true,
            typeName = "SOCKS5",
            rawUrl = "127.0.0.1:1080",
            failClosed = false,
        )
        assertEquals(ProxyKind.SOCKS, socks.kind)
        assertEquals("127.0.0.1", socks.host)
        assertEquals(1080, socks.port)
        assertTrue(socks.isValid)
    }

    @Test
    fun parse_httpUrlWithCredentials_decodesUserAndPassAndOverridesFallback() {
        val parsed = ProxyConfig.parse(
            enabled = true,
            typeName = "SOCKS5",
            rawUrl = "http://user:pass@proxy.example.com:8080",
            failClosed = false,
            fallbackUsername = "fallbackUser",
            fallbackPassword = "fallbackPass",
        )
        assertEquals(ProxyKind.HTTP, parsed.kind)
        assertEquals("proxy.example.com", parsed.host)
        assertEquals(8080, parsed.port)
        assertEquals("user", parsed.username)
        assertEquals("pass", parsed.password)
        assertTrue(parsed.isValid)

        val encoded = ProxyConfig.parse(
            enabled = true,
            typeName = null,
            rawUrl = "http://alice%40example.com:p%40ss%3Aword@proxy.example.com:3128",
            failClosed = false,
        )
        assertEquals("alice@example.com", encoded.username)
        assertEquals("p@ss:word", encoded.password)
        assertTrue(encoded.isValid)

        val fallback = ProxyConfig.parse(
            enabled = true,
            typeName = "HTTP",
            rawUrl = "http://proxy.example.com:3128",
            failClosed = false,
            fallbackUsername = "  bob  ",
            fallbackPassword = "secret",
        )
        assertEquals("bob", fallback.username)
        assertEquals("secret", fallback.password)
    }

    @Test
    fun parse_socksSchemes_resolveToSocksKind() {
        for (scheme in listOf("socks", "socks4", "socks4a", "socks5", "socks5h")) {
            val parsed = ProxyConfig.parse(
                enabled = true,
                typeName = "HTTP",
                rawUrl = "$scheme://127.0.0.1:1080",
                failClosed = false,
            )
            assertEquals("Expected SOCKS for scheme $scheme", ProxyKind.SOCKS, parsed.kind)
            assertEquals("127.0.0.1", parsed.host)
            assertEquals(1080, parsed.port)
            assertTrue(parsed.isValid)
        }
    }

    @Test
    fun parse_ipv6BracketedHost_normalizesBracketsAndValidates() {
        val bare = ProxyConfig.parse(
            enabled = true,
            typeName = "SOCKS5",
            rawUrl = "[::1]:1080",
            failClosed = false,
        )
        assertEquals(ProxyKind.SOCKS, bare.kind)
        assertEquals("::1", bare.host)
        assertEquals(1080, bare.port)
        assertTrue(bare.isValid)

        val withSchemeAndAuth = ProxyConfig.parse(
            enabled = true,
            typeName = null,
            rawUrl = "socks5://u:p@[2001:db8::1]:9050",
            failClosed = false,
        )
        assertEquals(ProxyKind.SOCKS, withSchemeAndAuth.kind)
        assertEquals("2001:db8::1", withSchemeAndAuth.host)
        assertEquals(9050, withSchemeAndAuth.port)
        assertEquals("u", withSchemeAndAuth.username)
        assertEquals("p", withSchemeAndAuth.password)
        assertTrue(withSchemeAndAuth.isValid)

        val missingPort = ProxyConfig.parse(
            enabled = true,
            typeName = "SOCKS5",
            rawUrl = "::1",
            failClosed = false,
        )
        assertEquals("::1", missingPort.host)
        assertEquals(0, missingPort.port)
        assertFalse(missingPort.isValid)
    }

    @Test
    fun parse_invalidPorts_failValidation() {
        val portZero = ProxyConfig.parse(
            enabled = true,
            typeName = "HTTP",
            rawUrl = "127.0.0.1:0",
            failClosed = false,
        )
        assertEquals(0, portZero.port)
        assertFalse(portZero.isValid)
        assertEquals("Proxy port must be between 1 and 65535", ProxyConfig.validate(portZero))

        val portTooHigh = ProxyConfig.parse(
            enabled = true,
            typeName = "HTTP",
            rawUrl = "127.0.0.1:70000",
            failClosed = false,
        )
        assertEquals(70000, portTooHigh.port)
        assertFalse(portTooHigh.isValid)
        assertEquals("Proxy port must be between 1 and 65535", ProxyConfig.validate(portTooHigh))

        val nonNumericPort = ProxyConfig.parse(
            enabled = true,
            typeName = "HTTP",
            rawUrl = "127.0.0.1:abc",
            failClosed = false,
        )
        assertEquals(-1, nonNumericPort.port)
        assertFalse(nonNumericPort.isValid)
        assertEquals("Proxy port must be between 1 and 65535", ProxyConfig.validate(nonNumericPort))

        val minValid = ProxyConfig.parse(true, "HTTP", "127.0.0.1:1", false)
        val maxValid = ProxyConfig.parse(true, "HTTP", "127.0.0.1:65535", false)
        assertTrue(minValid.isValid)
        assertTrue(maxValid.isValid)
    }

    @Test
    fun parse_blankOrDisabled_handlesDirectAndRequiredHost() {
        val disabledNull = ProxyConfig.parse(false, null, null, false)
        assertFalse(disabledNull.enabled)
        assertEquals(ProxyKind.DIRECT, disabledNull.kind)
        assertEquals("", disabledNull.host)
        assertEquals(0, disabledNull.port)
        assertTrue(disabledNull.isValid)
        assertEquals(Proxy.NO_PROXY, disabledNull.toJavaProxy())

        val disabledBlank = ProxyConfig.parse(false, "HTTP", "   ", true)
        assertEquals(ProxyKind.DIRECT, disabledBlank.kind)
        assertTrue(disabledBlank.isValid)

        val disabledInvalidUrl = ProxyConfig.parse(false, "SOCKS5", "127.0.0.1:70000", true)
        assertTrue(disabledInvalidUrl.isValid)
        assertNull(ProxyConfig.validate(disabledInvalidUrl))
        assertEquals(Proxy.NO_PROXY, disabledInvalidUrl.toJavaProxy())

        val enabledBlank = ProxyConfig.parse(true, "HTTP", "   ", false)
        assertEquals(ProxyKind.HTTP, enabledBlank.kind)
        assertFalse(enabledBlank.isValid)
        assertEquals("Proxy host is required", ProxyConfig.validate(enabledBlank))
    }

    @Test
    fun parse_unsupportedScheme_reportsValidationError() {
        val parsed = ProxyConfig.parse(true, "HTTP", "ftp://proxy.example.com:21", false)
        assertFalse(parsed.isValid)
        assertEquals("Unsupported proxy scheme: ftp", ProxyConfig.validate(parsed))
    }

    @Test
    fun toString_redactsUsernameAndPassword() {
        val withCreds = ProxySettings(
            enabled = true,
            kind = ProxyKind.HTTP,
            host = "proxy.example.com",
            port = 8080,
            username = "super-secret-user",
            password = "ultra-secret-password",
            failClosed = true,
        )
        val rendered = withCreds.toString()
        assertFalse(rendered.contains("super-secret-user"))
        assertFalse(rendered.contains("ultra-secret-password"))
        assertTrue(rendered.contains("username=***"))
        assertTrue(rendered.contains("password=***"))
        assertTrue(rendered.contains("proxy.example.com"))

        val withoutCreds = ProxySettings(
            enabled = true,
            kind = ProxyKind.HTTP,
            host = "proxy.example.com",
            port = 8080,
        )
        val renderedEmpty = withoutCreds.toString()
        assertTrue(renderedEmpty.contains("username=,"))
        assertTrue(renderedEmpty.contains("password=,"))
    }

    @Test
    fun validate_checksHostsPortsAndDirectBypass() {
        assertNull(
            ProxyConfig.validate(
                ProxySettings(true, ProxyKind.DIRECT, "invalid host", 0),
            ),
        )
        assertNull(
            ProxyConfig.validate(
                ProxySettings(true, ProxyKind.HTTP, "proxy.example.com", 8080),
            ),
        )
        assertNull(
            ProxyConfig.validate(
                ProxySettings(true, ProxyKind.SOCKS, "[::1]", 1080),
            ),
        )
        assertEquals(
            "Proxy host is required",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "   ", 8080)),
        )
        assertEquals(
            "Proxy host is invalid",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "999.1.1.1", 8080)),
        )
        assertEquals(
            "Proxy host is invalid",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "1.2.3", 8080)),
        )
        assertEquals(
            "Proxy host is invalid",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "-bad.example.com", 8080)),
        )
        assertEquals(
            "Proxy host is invalid",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "bad host", 8080)),
        )
        assertEquals(
            "Proxy host is invalid",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "${"a".repeat(64)}.com", 8080)),
        )
        assertEquals(
            "Proxy port must be between 1 and 65535",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "127.0.0.1", 0)),
        )
        assertEquals(
            "Proxy port must be between 1 and 65535",
            ProxyConfig.validate(ProxySettings(true, ProxyKind.HTTP, "127.0.0.1", 70000)),
        )
    }

    @Test
    fun selector_returnsNoProxyForDirectAndDisabled() {
        val httpsUri = URI("https://api.listenbrainz.org/1/submit-listens")
        assertEquals(listOf(Proxy.NO_PROXY), ProxyRouter.selector.select(httpsUri))

        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.DIRECT,
                host = "127.0.0.1",
                port = 8080,
            ),
        )
        assertEquals(listOf(Proxy.NO_PROXY), ProxyRouter.selector.select(httpsUri))
    }

    @Test
    fun selector_returnsHttpAndSocksProxies() {
        val httpsUri = URI("https://api.listenbrainz.org/1/submit-listens")

        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.HTTP,
                host = "127.0.0.1",
                port = 8080,
            ),
        )
        val httpProxy = ProxyRouter.selector.select(httpsUri).single()
        assertEquals(Proxy.Type.HTTP, httpProxy.type())
        val httpAddress = httpProxy.address() as InetSocketAddress
        assertEquals("127.0.0.1", httpAddress.hostString)
        assertEquals(8080, httpAddress.port)
        assertTrue(httpAddress.isUnresolved)

        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.SOCKS,
                host = "[::1]",
                port = 1080,
            ),
        )
        val socksProxy = ProxyRouter.selector.select(httpsUri).single()
        assertEquals(Proxy.Type.SOCKS, socksProxy.type())
        val socksAddress = socksProxy.address() as InetSocketAddress
        assertEquals("::1", socksAddress.hostString)
        assertEquals(1080, socksAddress.port)
        assertTrue(socksAddress.isUnresolved)
    }

    @Test
    fun selector_failClosedThrowsForInvalidHttpsAndBypassesFileAndContent() {
        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.HTTP,
                host = "",
                port = 0,
                failClosed = true,
            ),
        )

        try {
            ProxyRouter.selector.select(URI("https://api.listenbrainz.org/1/submit-listens"))
            fail("Expected IOException for fail-closed invalid proxy")
        } catch (expected: IOException) {
            assertEquals("Proxy enabled but misconfigured (fail-closed)", expected.message)
        }

        try {
            ProxyRouter.selector.select(null)
            fail("Expected IOException for fail-closed invalid proxy with null URI")
        } catch (expected: IOException) {
            assertEquals("Proxy enabled but misconfigured (fail-closed)", expected.message)
        }

        assertEquals(
            listOf(Proxy.NO_PROXY),
            ProxyRouter.selector.select(URI("file:///storage/emulated/0/Music/track.flac")),
        )
        assertEquals(
            listOf(Proxy.NO_PROXY),
            ProxyRouter.selector.select(URI("FILE:///tmp/track.mp3")),
        )
        assertEquals(
            listOf(Proxy.NO_PROXY),
            ProxyRouter.selector.select(URI("content://media/external/audio/media/42")),
        )
    }

    @Test
    fun selector_failOpenFallsBackToNoProxyForInvalidSettings() {
        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.HTTP,
                host = "127.0.0.1",
                port = 70000,
                failClosed = false,
            ),
        )
        assertEquals(
            listOf(Proxy.NO_PROXY),
            ProxyRouter.selector.select(URI("https://api.listenbrainz.org/1/submit-listens")),
        )
    }

    @Test
    fun router_basicProxyAuthHeaderAndFailClosedProxy() {
        assertNull(ProxyRouter.basicProxyAuthHeader())

        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.HTTP,
                host = "127.0.0.1",
                port = 8080,
                username = "alice",
                password = "pw",
            ),
        )
        val header = ProxyRouter.basicProxyAuthHeader()
        assertNotNull(header)
        assertTrue(header!!.startsWith("Basic "))

        ProxyRouter.apply(
            ProxySettings(
                enabled = true,
                kind = ProxyKind.SOCKS,
                host = "127.0.0.1",
                port = 1080,
                username = "alice",
                password = "pw",
            ),
        )
        assertNull(ProxyRouter.basicProxyAuthHeader())

        val failClosed = ProxyRouter.failClosedProxy()
        assertEquals(Proxy.Type.HTTP, failClosed.type())
        val addr = failClosed.address() as InetSocketAddress
        assertEquals("proxy-misconfigured.invalid", addr.hostString)
        assertEquals(9, addr.port)
    }

    private fun resetRouter() {
        ProxyRouter.apply(
            ProxySettings(
                enabled = false,
                kind = ProxyKind.DIRECT,
                host = "",
                port = 0,
            ),
        )
    }
}
