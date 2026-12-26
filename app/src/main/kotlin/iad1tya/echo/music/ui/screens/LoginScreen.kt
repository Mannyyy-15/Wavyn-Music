package iad1tya.echo.music.ui.screens

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.echo.innertube.YouTube
import com.echo.innertube.utils.parseCookieString
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.DataSyncIdKey
import iad1tya.echo.music.constants.VisitorDataKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.utils.reportException
import iad1tya.echo.music.viewmodels.LoginViewModel
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    navController: NavController,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var visitorData by rememberPreference(VisitorDataKey, "")
    var dataSyncId by rememberPreference(DataSyncIdKey, "")

    var webView by remember { mutableStateOf<WebView?>(null) }
    var selectedEmail by remember { mutableStateOf<String?>(null) }
    var hasLaunchedPicker by remember { mutableStateOf(false) }
    var isSavingAccount by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun buildLoginUrl(email: String?): String {
        val base = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
        return if (!email.isNullOrBlank()) {
            "$base&Email=${Uri.encode(email)}"
        } else {
            base
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            selectedEmail = email
            errorMessage = null
            isSavingAccount = false
            webView?.loadUrl(buildLoginUrl(email))
        }
    }

    fun launchAccountPicker() {
        runCatching {
            val intent = AccountManager.newChooseAccountIntent(
                null,
                null,
                arrayOf("com.google"),
                null,
                null,
                null,
                null,
            )
            accountPickerLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open device account picker", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasLaunchedPicker) {
            hasLaunchedPicker = true
            launchAccountPicker()
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.login)) },
                    navigationIcon = {
                        IconButton(
                            onClick = navController::navigateUp,
                            onLongClick = navController::backToMain,
                        ) {
                            Icon(
                                painterResource(R.drawable.arrow_back),
                                contentDescription = "Back",
                            )
                        }
                    },
                    actions = {
                        M3IconButton(onClick = { launchAccountPicker() }) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Choose Google account",
                            )
                        }
                    },
                )
                if (loadProgress in 1..99 || isSavingAccount) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom)),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.WHITE)
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    errorMessage = error?.description?.toString()
                                        ?: "Failed to load Google sign-in page"
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?,
                            ): Boolean {
                                errorMessage = "Sign-in renderer crashed. Tap Retry to reload."
                                return true
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                if (url.isNullOrBlank()) return
                                errorMessage = null

                                if (url.startsWith("https://music.youtube.com")) {
                                    view.evaluateJavascript(
                                        "(function(){try{return JSON.stringify({v:window.yt&&window.yt.config_?window.yt.config_.VISITOR_DATA:null,d:window.yt&&window.yt.config_?window.yt.config_.DATASYNC_ID:null});}catch(e){return '{}';}})();"
                                    ) { raw ->
                                        runCatching {
                                            val cleaned = raw?.trim()?.removeSurrounding("\"")?.replace("\\\"", "\"")
                                            if (!cleaned.isNullOrBlank() && cleaned.startsWith("{")) {
                                                val json = org.json.JSONObject(cleaned)
                                                val v = json.optString("v")
                                                val d = json.optString("d")
                                                if (v.isNotBlank() && v != "null") visitorData = v
                                                if (d.isNotBlank() && d != "null") dataSyncId = d.substringBefore("||")
                                            }
                                        }
                                    }

                                    cookieManager.flush()
                                    val newCookie = cookieManager.getCookie(url).orEmpty()
                                    val hasSapisid = "SAPISID" in parseCookieString(newCookie)

                                    if (hasSapisid && !isSavingAccount) {
                                        isSavingAccount = true
                                        coroutineScope.launch {
                                            YouTube.cookie = newCookie
                                            YouTube.visitorData = visitorData
                                            YouTube.dataSyncId = dataSyncId

                                            YouTube.accountInfo().onSuccess {
                                                viewModel.addAccount(
                                                    name = it.name,
                                                    email = it.email.orEmpty(),
                                                    channelHandle = it.channelHandle.orEmpty(),
                                                    thumbnailUrl = it.thumbnailUrl,
                                                    innerTubeCookie = newCookie,
                                                    visitorData = visitorData,
                                                    dataSyncId = dataSyncId,
                                                ).onSuccess {
                                                    Toast.makeText(ctx, "Login successful", Toast.LENGTH_SHORT).show()
                                                    navController.navigateUp()
                                                }.onFailure { err ->
                                                    isSavingAccount = false
                                                    reportException(err)
                                                    Toast.makeText(ctx, "Failed to save account", Toast.LENGTH_SHORT).show()
                                                }
                                            }.onFailure { err ->
                                                isSavingAccount = false
                                                reportException(err)
                                                Toast.makeText(ctx, "Failed to get account info", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onRetrieveVisitorData(newVisitorData: String?) {
                                if (!newVisitorData.isNullOrBlank()) {
                                    visitorData = newVisitorData
                                }
                            }
                            @JavascriptInterface
                            fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                if (!newDataSyncId.isNullOrBlank()) {
                                    dataSyncId = newDataSyncId.substringBefore("||")
                                }
                            }
                        }, "Android")
                        webView = this
                        loadUrl(buildLoginUrl(selectedEmail))
                    }
                },
            )

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            onClick = {
                                errorMessage = null
                                isSavingAccount = false
                                webView?.loadUrl(buildLoginUrl(selectedEmail))
                            },
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }

    BackHandler(enabled = webView?.canGoBack() == true) {
        webView?.goBack()
    }
}
