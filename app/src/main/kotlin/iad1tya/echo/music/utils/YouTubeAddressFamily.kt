package iad1tya.echo.music.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import com.echo.innertube.CloudflareDnsResolver
import okhttp3.Dns
import okhttp3.Interceptor
import timber.log.Timber
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Tracks whether YouTube hosts should be reached over IPv4 only, network by network.
 *
 * googlevideo ties a stream URL to the address family of the `player` request that
 * minted it. On dual-stack networks, OkHttp's Happy Eyeballs race can send the player
 * request over IPv6 and the media fetch (`*.googlevideo.com`) over IPv4 (or vice versa),
 * causing HTTP 403 across every client.
 *
 * When a stream link is refused, the current network earns one IPv4-only trial
 * ([beginTrial]). If that link succeeds, the network is persisted across launches.
 * If it is refused too, IPv4 was not the cause and the network cools down for
 * [TRIAL_COOLDOWN_MS].
 *
 * Only YouTube hosts ([isYouTubeHost]) are filtered; everything else resolves normally
 * through [CloudflareDnsResolver] (which honors the app's Cloudflare DoH toggle).
 */
object YouTubeAddressFamily {

    /** Persistence contract for networks that require IPv4-only access to YouTube. */
    interface Store {
        fun read(): String?
        fun write(value: String)
    }

    /**
     * Opaque identifier for the active network. Called on every YouTube DNS lookup,
     * so it must be cheap and non-blocking.
     */
    @Volatile
    var networkKey: () -> String = { UNKNOWN_NETWORK }

    /**
     * Hook invoked when pooled connections should be evicted after pinning/unpinning
     * a network's address family. Wired to the shared OkHttpClient pool in [YTPlayerUtils].
     */
    @Volatile
    var onEvictConnections: () -> Unit = {}

    /**
     * Key for a network that is not yet known (before the first callback or between networks).
     * Never persisted across launches.
     */
    const val UNKNOWN_NETWORK = "unknown"

    @Volatile
    private var store: Store? = null

    @Volatile
    private var androidInstalled = false

    @Volatile
    private var currentAndroidNetworkKey: String = UNKNOWN_NETWORK

    /** Networks pinned to IPv4 (oldest first); active trials are included without being persisted. */
    private val ipv4Networks = LinkedHashSet<String>()

    /** Networks currently undergoing a trial. */
    private val trials = HashSet<String>()

    /** Monotonic timestamps of when an IPv4 trial last failed to help on a network. */
    private val noHelpAt = ConcurrentHashMap<String, Long>()

    fun install(store: Store) {
        this.store = store
        val saved = runCatching { store.read() }.getOrNull().orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && it != UNKNOWN_NETWORK }
            .toList()
        synchronized(this) { ipv4Networks.addAll(saved) }
    }

    /**
     * Idempotent Android installation: wires SharedPreferences persistence and a lightweight
     * default-network callback that maintains a permission-free stable network key.
     */
    fun install(context: Context) {
        if (androidInstalled) return
        synchronized(this) {
            if (androidInstalled) return
            androidInstalled = true
        }

        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        install(
            object : Store {
                override fun read(): String? = prefs.getString(PREFS_KEY_IPV4_NETWORKS, null)
                override fun write(value: String) {
                    prefs.edit().putString(PREFS_KEY_IPV4_NETWORKS, value).apply()
                }
            },
        )

        val connectivity = app.getSystemService(ConnectivityManager::class.java) ?: return
        val telephony = app.getSystemService(TelephonyManager::class.java)

        val callback = object : ConnectivityManager.NetworkCallback() {
            private var caps: NetworkCapabilities? = null
            private var link: LinkProperties? = null

            override fun onAvailable(network: Network) = synchronized(this) {
                caps = null
                link = null
                currentAndroidNetworkKey = UNKNOWN_NETWORK
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
                synchronized(this) {
                    caps = capabilities
                    publish()
                }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
                synchronized(this) {
                    link = linkProperties
                    publish()
                }

            override fun onLost(network: Network) = synchronized(this) {
                caps = null
                link = null
                currentAndroidNetworkKey = UNKNOWN_NETWORK
            }

            private fun publish() {
                val c = caps ?: return
                val l = link ?: return
                currentAndroidNetworkKey = runCatching { keyFor(c, l, telephony) }
                    .getOrDefault(UNKNOWN_NETWORK)
            }
        }

        if (runCatching { connectivity.registerDefaultNetworkCallback(callback) }.isSuccess) {
            networkKey = { currentAndroidNetworkKey }
        }
    }

    /** Whether YouTube should use IPv4 only on the active network. */
    fun ipv4Only(): Boolean {
        val key = networkKey()
        if (key == UNKNOWN_NETWORK) return false
        return synchronized(this) { key in ipv4Networks }
    }

    fun isYouTubeHost(host: String): Boolean {
        val h = host.lowercase()
        return YOUTUBE_DOMAINS.any { h == it || h.endsWith(".$it") }
    }

    /**
     * Wraps [CloudflareDnsResolver], filtering YouTube answers down to IPv4 while [ipv4Only].
     * If a host has no IPv4 addresses, all addresses are returned so resolution still succeeds.
     */
    val dns = Dns { host -> addressesFor(host, CloudflareDnsResolver.lookup(host)) }

    internal fun addressesFor(host: String, all: List<InetAddress>): List<InetAddress> {
        if (!isYouTubeHost(host) || !ipv4Only()) return all
        return all.filter { it is Inet4Address }.ifEmpty { all }
    }

    /**
     * Unpins a network whose IPv4 route cannot connect, preventing a stale pin from breaking
     * every subsequent track on that network.
     */
    val connectGuard = Interceptor { chain ->
        try {
            chain.proceed(chain.request())
        } catch (e: ConnectException) {
            onConnectFailed(chain.request().url.host)
            throw e
        } catch (e: NoRouteToHostException) {
            onConnectFailed(chain.request().url.host)
            throw e
        }
    }

    /**
     * Starts an IPv4-only trial on the active network if one has not already been tried
     * within [TRIAL_COOLDOWN_MS].
     *
     * @return the network key to pass to [endTrial], or null if no trial should run.
     */
    fun beginTrial(): String? {
        val key = networkKey()
        if (key == UNKNOWN_NETWORK) return null
        val now = SystemClock.elapsedRealtime()
        noHelpAt[key]?.let { if (now - it < TRIAL_COOLDOWN_MS) return null }
        synchronized(this) {
            if (key in ipv4Networks) return null
            ipv4Networks += key
            trials += key
        }
        onEvictConnections()
        Timber.tag(TAG).w("link refused; retrying with YouTube on IPv4 only for network (${short(key)})")
        return key
    }

    /** Records the outcome of a trial begun by [beginTrial]. */
    fun endTrial(key: String, played: Boolean) {
        if (key == UNKNOWN_NETWORK) return
        if (played) {
            val saved = synchronized(this) {
                if (!trials.remove(key)) return
                confirmed()
            }
            persist(saved)
            Timber.tag(TAG).w("IPv4 fixed the refusal; keeping YouTube on IPv4 for network (${short(key)})")
        } else {
            synchronized(this) {
                if (!trials.remove(key)) return
                ipv4Networks -= key
            }
            noHelpAt[key] = SystemClock.elapsedRealtime()
            onEvictConnections()
            Timber.tag(TAG).w("refused over IPv4 too; leaving address family alone on network (${short(key)})")
        }
    }

    /** Aborts an active trial without recording a failure cooldown (e.g. unreachable probe or cancellation). */
    fun cancelTrial(key: String) {
        if (key == UNKNOWN_NETWORK) return
        val removed = synchronized(this) {
            if (!trials.remove(key)) return@synchronized false
            ipv4Networks -= key
            true
        }
        if (removed) {
            onEvictConnections()
        }
    }

    private fun onConnectFailed(host: String) {
        if (!isYouTubeHost(host)) return
        val key = networkKey()
        if (key == UNKNOWN_NETWORK) return
        val saved = synchronized(this) {
            if (key !in ipv4Networks) return
            ipv4Networks -= key
            trials -= key
            confirmed()
        }
        persist(saved)
        noHelpAt[key] = SystemClock.elapsedRealtime()
        Timber.tag(TAG).w("IPv4 could not connect to $host; unpinned network (${short(key)})")
    }

    private fun confirmed(): String = (ipv4Networks - trials - UNKNOWN_NETWORK).joinToString("\n")

    private fun persist(joined: String) {
        val kept = joined.lines().filter(String::isNotEmpty).takeLast(MAX_REMEMBERED)
        runCatching { store?.write(kept.joinToString("\n")) }
    }

    private fun short(key: String) = key.hashCode().toUInt().toString(16)

    private fun keyFor(
        caps: NetworkCapabilities,
        link: LinkProperties,
        telephony: TelephonyManager?,
    ): String {
        val identity = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn|" + linkIdentity(link)
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                "cell|" + (carrier(telephony) ?: linkIdentity(link))
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi|" + linkIdentity(link)
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "eth|" + linkIdentity(link)
            else -> "other|" + linkIdentity(link)
        }
        return sha256(identity).take(16)
    }

    private fun carrier(telephony: TelephonyManager?): String? {
        telephony ?: return null
        val dataSim = SubscriptionManager.getDefaultDataSubscriptionId()
        val forData = if (dataSim != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            runCatching { telephony.createForSubscriptionId(dataSim) }.getOrNull()
        } else {
            null
        }
        return (forData ?: telephony).networkOperator?.takeIf { it.isNotBlank() }
    }

    private fun linkIdentity(link: LinkProperties): String {
        val gateways = link.routes.filter { it.isDefaultRoute }
            .mapNotNull { it.gateway?.hostAddress }
            .sorted()
        val dnsServers = link.dnsServers.mapNotNull { it.hostAddress }.sorted()
        return "gw=${gateways.joinToString(",")};dns=${dnsServers.joinToString(",")};domains=${link.domains.orEmpty()}"
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    internal fun reset() {
        synchronized(this) {
            ipv4Networks.clear()
            trials.clear()
        }
        noHelpAt.clear()
        currentAndroidNetworkKey = UNKNOWN_NETWORK
        networkKey = { UNKNOWN_NETWORK }
        onEvictConnections = {}
        store = null
    }

    private const val TAG = "YouTubeIPv4"
    private const val PREFS_NAME = "youtube_address_family"
    private const val PREFS_KEY_IPV4_NETWORKS = "ipv4_networks"
    private const val TRIAL_COOLDOWN_MS = 30 * 60 * 1000L
    private const val MAX_REMEMBERED = 16

    private val YOUTUBE_DOMAINS = listOf(
        "googlevideo.com",
        "youtube.com",
        "youtubei.googleapis.com",
        "youtube-nocookie.com",
    )
}
