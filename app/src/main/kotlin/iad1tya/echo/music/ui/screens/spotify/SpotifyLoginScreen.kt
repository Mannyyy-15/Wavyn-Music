package iad1tya.echo.music.ui.screens.spotify

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.webkit.*
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.spotify.SpotifyOAuthHelper
import iad1tya.echo.music.spotify.SpotifyUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private const val SPOTIFY_LOGIN_URL = "https://accounts.spotify.com/en/login"

private val SpotifyGreen = Color(0xFF1DB954)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var useWebViewMode by remember { mutableStateOf(false) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadProgress by remember { mutableFloatStateOf(0.1f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isAuthenticating by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualSpDc by remember { mutableStateOf("") }
    var showWebViewTip by remember { mutableStateOf(true) }

    val tokenFetchStarted = remember { AtomicBoolean(false) }

    BackHandler(enabled = useWebViewMode) {
        if (webViewInstance?.canGoBack() == true) {
            webViewInstance?.goBack()
        } else {
            useWebViewMode = false
            errorMessage = null
        }
    }

    // Enable WebView debugging only in debug builds when WebView mode is active.
    LaunchedEffect(useWebViewMode) {
        if (useWebViewMode && BuildConfig.DEBUG) {
            try {
                WebView.setWebContentsDebuggingEnabled(true)
            } catch (_: Exception) {}
        }
    }

    // Cookie poller runs ONLY when the user explicitly opts into WebView mode.
    LaunchedEffect(useWebViewMode) {
        if (!useWebViewMode) return@LaunchedEffect
        tokenFetchStarted.set(false)
        while (true) {
            delay(1000)
            if (tokenFetchStarted.get()) continue
            val spDc = extractCookie("sp_dc")
            val spKey = extractCookie("sp_key") ?: ""
            if (!spDc.isNullOrBlank() && tokenFetchStarted.compareAndSet(false, true)) {
                isAuthenticating = true
                webViewInstance?.stopLoading()
                webViewInstance?.loadUrl("about:blank")
                coroutineScope.launch {
                    var lastError: Throwable? = null
                    var successUser: SpotifyUser? = null
                    for (attempt in 1..3) {
                        val result = SpotifyAuthManager.saveSession(spDc, spKey)
                        if (result.isSuccess) {
                            successUser = result.getOrNull()
                            break
                        } else {
                            lastError = result.exceptionOrNull()
                            if (attempt < 3) delay(1000)
                        }
                    }

                    if (successUser != null) {
                        Toast.makeText(
                            context,
                            "Connected as ${successUser.displayName}!",
                            Toast.LENGTH_SHORT
                        ).show()
                        navController.navigate("spotify_hub") {
                            popUpTo("spotify_login") { inclusive = true }
                            launchSingleTop = true
                        }
                    } else {
                        isAuthenticating = false
                        val errorDesc = lastError?.message ?: "Could not authenticate"
                        errorMessage = "Login failed: $errorDesc. Tap Retry to try again."
                        Toast.makeText(
                            context,
                            "Failed to connect: $errorDesc",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                            tint = SpotifyGreen
                        )
                        Text(
                            text = if (useWebViewMode) "Spotify Login" else "Connect Spotify",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (useWebViewMode) {
                                useWebViewMode = false
                                errorMessage = null
                            } else {
                                navController.navigateUp()
                            }
                        }
                    ) {
                        Icon(
                            painter = rememberVectorPainter(Icons.AutoMirrored.Rounded.ArrowBack),
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (useWebViewMode) {
                        IconButton(
                            onClick = {
                                try {
                                    SpotifyOAuthHelper.launchLogin(context)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not open browser: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(
                                painter = rememberVectorPainter(Icons.AutoMirrored.Rounded.OpenInNew),
                                contentDescription = "Open in external browser"
                            )
                        }

                        IconButton(
                            onClick = {
                                errorMessage = null
                                tokenFetchStarted.set(false)
                                isLoading = true
                                webViewInstance?.loadUrl(SPOTIFY_LOGIN_URL)
                            }
                        ) {
                            Icon(
                                painter = rememberVectorPainter(Icons.Rounded.Refresh),
                                contentDescription = "Reload"
                            )
                        }
                    }

                    // Manual Cookie Entry
                    IconButton(onClick = { showManualDialog = true }) {
                        Icon(
                            painter = rememberVectorPainter(Icons.Rounded.Key),
                            contentDescription = "Enter cookie manually"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
    ) { innerPadding ->
        val bottomInset = LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(bottom = bottomInset)
                .background(if (useWebViewMode) Color(0xFF121212) else MaterialTheme.colorScheme.surface)
        ) {
            if (!useWebViewMode) {
                // Clean Spotify Connect Landing View (OAuth 2.0 PKCE primary flow)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(SpotifyGreen.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = "Spotify",
                            modifier = Modifier.size(52.dp),
                            tint = SpotifyGreen
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Connect your Spotify",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Sign in via the free Web Player to sync your playlists, liked songs, and top tracks in Wavyn Music.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            showWebViewTip = true
                            tokenFetchStarted.set(false)
                            useWebViewMode = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SpotifyGreen,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = Color.Black
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Sign in with Spotify (Free)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = { showManualDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(
                            painter = rememberVectorPainter(Icons.Rounded.Key),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Paste sp_dc cookie from Chrome",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    TextButton(
                        onClick = {
                            errorMessage = null
                            try {
                                SpotifyOAuthHelper.launchLogin(context)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Could not open browser: ${e.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    ) {
                        Text(
                            text = "OAuth Login (Premium dev accounts only)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                // Embedded WebView (only created when user explicitly switches to WebView mode)
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)

                        WebView(ctx).apply {
                            layoutParams = android.view.ViewGroup.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            webViewInstance = this
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            setBackgroundColor(android.graphics.Color.parseColor("#121212"))

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                javaScriptCanOpenWindowsAutomatically = true
                                @Suppress("DEPRECATION")
                                setSupportMultipleWindows(false)
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    loadProgress = (newProgress / 100f).coerceIn(0.1f, 1f)
                                    if (newProgress >= 100) {
                                        isLoading = false
                                    }
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    isLoading = true
                                    errorMessage = null
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    isLoading = false
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                    handler?.proceed()
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        errorMessage = error?.description?.toString() ?: "Failed to connect to Spotify"
                                    }
                                }

                                @Suppress("OVERRIDE_DEPRECATION")
                                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                    return false
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    return false
                                }
                            }

                            loadUrl(SPOTIFY_LOGIN_URL)
                        }
                    }
                )

                // Progress bar
                if (isLoading && !isAuthenticating) {
                    LinearProgressIndicator(
                        progress = { loadProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        color = SpotifyGreen
                    )
                }

                // Subtle dismissible tip bar at bottom
                if (showWebViewTip && !isAuthenticating) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "If Spotify shows an error, try 'Enter cookie' (key icon) after logging in on Chrome.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { showWebViewTip = false },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    painter = rememberVectorPainter(Icons.Rounded.Close),
                                    contentDescription = "Dismiss tip",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Error Card
                if (errorMessage != null && !isAuthenticating) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                            .align(Alignment.Center),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Connection Issue",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = errorMessage ?: "Could not reach Spotify servers. Please check your internet connection.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        errorMessage = null
                                        tokenFetchStarted.set(false)
                                        isLoading = true
                                        webViewInstance?.loadUrl(SPOTIFY_LOGIN_URL)
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Retry Login")
                                }
                                OutlinedButton(
                                    onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SPOTIFY_LOGIN_URL))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Open in Browser")
                                }
                            }
                        }
                    }
                }
            }

            // Authenticating Overlay
            if (isAuthenticating) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SpotifyGreen,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Syncing your Spotify account...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = {
                Text(
                    "Manual Spotify Login",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You can log in to Spotify on your browser and paste your 'sp_dc' cookie below, or use it directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SPOTIFY_LOGIN_URL))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Spotify in Web Browser")
                    }

                    OutlinedTextField(
                        value = manualSpDc,
                        onValueChange = { manualSpDc = it },
                        label = { Text("sp_dc Cookie Value") },
                        placeholder = { Text("AQB...") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cookie = manualSpDc.trim()
                        if (cookie.isNotBlank()) {
                            showManualDialog = false
                            isAuthenticating = true
                            tokenFetchStarted.set(true)
                            coroutineScope.launch {
                                val result = SpotifyAuthManager.saveSession(cookie, "")
                                result.onSuccess { user ->
                                    Toast.makeText(
                                        context,
                                        "Connected as ${user.displayName}!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    navController.navigate("spotify_hub") {
                                        popUpTo("spotify_login") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }.onFailure { err ->
                                    isAuthenticating = false
                                    errorMessage = "Manual connect failed: ${err.message}"
                                    Toast.makeText(
                                        context,
                                        "Failed: ${err.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    },
                    enabled = manualSpDc.isNotBlank()
                ) {
                    Text("Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Searches the cookie jar across all Spotify domains for a cookie by [name].
 */
private fun extractCookie(name: String): String? {
    val cookieManager = CookieManager.getInstance()
    val domains = listOf(
        "https://open.spotify.com",
        "https://accounts.spotify.com",
        "https://spotify.com",
    )
    for (domain in domains) {
        val allCookies = cookieManager.getCookie(domain) ?: continue
        val match = allCookies.split(";")
            .mapNotNull {
                val parts = it.trim().split("=", limit = 2)
                if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
            }
            .firstOrNull { it.first == name && it.second.isNotBlank() }
            ?.second
        if (!match.isNullOrBlank()) {
            return match
        }
    }
    return null
}
