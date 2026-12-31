package iad1tya.echo.music.utils.potoken

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import androidx.collection.ArrayMap
import iad1tya.echo.music.utils.YTPlayerUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Headers.Companion.toHeaders
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class PoTokenWebView private constructor(
    context: Context,
    private val continuation: Continuation<PoTokenWebView>,
) : PoTokenMinter {
    private val webView = WebView(context)
    private val scope = MainScope()
    private val initResumed = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)
    private val requestCounter = AtomicLong(0L)

    @Volatile
    override var isDead: Boolean = false
        private set

    private val poTokenContinuations =
        Collections.synchronizedMap(ArrayMap<String, Continuation<String>>())

    private val exceptionHandler = CoroutineExceptionHandler { _, t ->
        onInitializationErrorCloseAndCancel(t)
    }

    @Volatile
    private var expirationInstant: Instant? = null

    init {
        val webViewSettings = webView.settings
        @Suppress("SetJavaScriptEnabled")
        webViewSettings.javaScriptEnabled = true
        webViewSettings.userAgentString = USER_AGENT
        webViewSettings.blockNetworkLoads = true
        webViewSettings.domStorageEnabled = true // BotGuard may use localStorage for signals
        // Keep hardware rendering enabled so WebGL and Canvas 2D fingerprints stay intact.
        @Suppress("WrongThread")
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        webView.addJavascriptInterface(this, JS_INTERFACE)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                val msg = m.message()
                when (m.messageLevel()) {
                    ConsoleMessage.MessageLevel.ERROR -> Timber.tag(TAG).e("JS: $msg")
                    ConsoleMessage.MessageLevel.WARNING -> Timber.tag(TAG).w("JS: $msg")
                    else -> Timber.tag(TAG).d("JS: $msg")
                }

                if (msg.contains("Uncaught")) {
                    val fmt = "\"$msg\", source: ${m.sourceId()} (${m.lineNumber()})"
                    if (initResumed.get()) {
                        // Post-init errors come from remote BotGuard JS, not a broken WebView engine.
                        Timber.tag(TAG).e("Uncaught JS error after init: $fmt")
                        isDead = true
                        val exception = PoTokenException(fmt)
                        closeWithError(exception)
                    } else {
                        val exception = BadWebViewException(fmt)
                        Timber.tag(TAG).e("WebView failed during init: $fmt")
                        onInitializationErrorCloseAndCancel(exception)
                    }
                }
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            @RequiresApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                val didCrash = runCatching { detail.didCrash() }.getOrNull()
                Timber.tag(TAG).e("PoToken WebView render process gone (didCrash=$didCrash)")
                isDead = true
                // Transient (OOM/pressure kill), not a permanently broken WebView implementation.
                val exception = PoTokenException("WebView render process gone (didCrash=$didCrash)")
                onInitializationErrorCloseAndCancel(exception)
                return true
            }
        }
    }

    private fun loadHtmlAndObtainBotguard() {
        Timber.tag(TAG).d("loadHtmlAndObtainBotguard() called")

        scope.launch(exceptionHandler) {
            val html = withContext(Dispatchers.IO) {
                runCatching {
                    webView.context.assets.open("po_token.html").bufferedReader().use { it.readText() }
                }.getOrElse {
                    FALLBACK_PO_TOKEN_HTML
                }
            }

            val data = html.replaceFirst("</script>", "\n$JS_INTERFACE.downloadAndRunBotguard()</script>")
            webView.loadDataWithBaseURL("https://www.youtube.com", data, "text/html", "utf-8", null)
        }
    }

    @JavascriptInterface
    fun downloadAndRunBotguard() {
        Timber.tag(TAG).d("downloadAndRunBotguard() called")

        makeBotguardServiceRequest(
            "https://www.youtube.com/api/jnn/v1/Create",
            "[ \"$REQUEST_KEY\" ]",
        ) { responseBody ->
            val parsedChallengeData = parseChallengeData(responseBody)
            webView.evaluateJavascript(
                """try {
                    var data = $parsedChallengeData;
                    runBotGuard(data).then(function (result) {
                        window.webPoSignalOutput = result.webPoSignalOutput;
                        $JS_INTERFACE.onRunBotguardResult(result.botguardResponse);
                    }, function (error) {
                        $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''));
                    });
                } catch (error) {
                    $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''));
                }""",
                null,
            )
        }
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        Timber.tag(TAG).e("Initialization error from JavaScript: $error")
        onInitializationErrorCloseAndCancel(buildExceptionForJsError(error))
    }

    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        Timber.tag(TAG).d("botguardResponse received")
        makeBotguardServiceRequest(
            "https://www.youtube.com/api/jnn/v1/GenerateIT",
            "[ \"$REQUEST_KEY\", \"$botguardResponse\" ]",
        ) { responseBody ->
            try {
                val (integrityToken, expirationTimeInSeconds) = parseIntegrityTokenData(responseBody)
                expirationInstant = Instant.now()
                    .plusSeconds(expirationTimeInSeconds)
                    .minus(10, ChronoUnit.MINUTES)

                webView.evaluateJavascript(
                    """try {
                        window.integrityToken = $integrityToken;
                        createPoTokenMinter(window.webPoSignalOutput, window.integrityToken).then(function() {
                            $JS_INTERFACE.onMinterCreated();
                        }).catch(function(error) {
                            $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''));
                        });
                    } catch (error) {
                        $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''));
                    }""",
                    null,
                )
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to parse integrity token data")
                onInitializationErrorCloseAndCancel(
                    PoTokenException("parseIntegrityTokenData failed: ${e.message}")
                )
            }
        }
    }

    @JavascriptInterface
    fun onMinterCreated() {
        Timber.tag(TAG).d("poToken minter created successfully")
        if (initResumed.compareAndSet(false, true)) {
            runCatching { continuation.resume(this) }
        }
    }

    override suspend fun generatePoToken(identifier: String): String {
        if (isDead || isClosed.get()) {
            throw PoTokenException("PoToken WebView is dead or closed")
        }
        val requestKey = "$identifier#${requestCounter.incrementAndGet()}"
        return try {
            withTimeout(GENERATE_TIMEOUT_MS) {
                generatePoTokenInternal(identifier, requestKey)
            }
        } catch (_: TimeoutCancellationException) {
            isDead = true
            popPoTokenContinuation(requestKey)
            Timber.tag(TAG).e("PO token generation timed out after ${GENERATE_TIMEOUT_MS}ms")
            throw PoTokenException("poToken generation timed out after ${GENERATE_TIMEOUT_MS}ms")
        }
    }

    private suspend fun generatePoTokenInternal(identifier: String, requestKey: String): String {
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                if (isDead || isClosed.get()) {
                    cont.resumeWithException(PoTokenException("PoToken WebView is dead or closed"))
                    return@suspendCancellableCoroutine
                }
                Timber.tag(TAG).d("generatePoToken() called: $requestKey")
                addPoTokenEmitter(requestKey, cont)
                cont.invokeOnCancellation {
                    popPoTokenContinuation(requestKey)
                }
                val quotedRequestKey = JsonPrimitive(requestKey).toString()
                webView.evaluateJavascript(
                    """(function() {
                        var requestKey = $quotedRequestKey;
                        try {
                            var u8Identifier = ${stringToU8(identifier)};
                            obtainPoToken(u8Identifier).then(function(poTokenU8) {
                                $JS_INTERFACE.onObtainPoTokenResult(requestKey, poTokenU8.join(","));
                            }).catch(function(error) {
                                $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + (error.stack || ''));
                            });
                        } catch (error) {
                            $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + (error.stack || ''));
                        }
                    })();""",
                    null,
                )
            }
        }
    }

    @JavascriptInterface
    fun onObtainPoTokenError(requestKey: String, error: String) {
        Timber.tag(TAG).e("obtainPoToken error: $error")
        // Post-init errors are transient; avoid permanently disabling PoTokens via BadWebViewException.
        popPoTokenContinuation(requestKey)?.let { cont ->
            runCatching { cont.resumeWithException(PoTokenException(error)) }
        }
    }

    @JavascriptInterface
    fun onObtainPoTokenResult(requestKey: String, poTokenU8: String) {
        val poToken = try {
            u8ToBase64(poTokenU8)
        } catch (t: Throwable) {
            popPoTokenContinuation(requestKey)?.let { cont ->
                runCatching { cont.resumeWithException(t) }
            }
            return
        }
        Timber.tag(TAG).d("Generated poToken for: $requestKey")
        popPoTokenContinuation(requestKey)?.let { cont ->
            runCatching { cont.resume(poToken) }
        }
    }

    override val isExpired: Boolean
        get() = expirationInstant?.let { Instant.now().isAfter(it) } ?: false

    private fun addPoTokenEmitter(requestKey: String, continuation: Continuation<String>) {
        poTokenContinuations[requestKey] = continuation
    }

    private fun popPoTokenContinuation(requestKey: String): Continuation<String>? {
        return poTokenContinuations.remove(requestKey)
    }

    private fun popAllPoTokenContinuations(): Map<String, Continuation<String>> {
        synchronized(poTokenContinuations) {
            val result = poTokenContinuations.toMap()
            poTokenContinuations.clear()
            return result
        }
    }

    private fun failAllPoTokenContinuations(error: Throwable) {
        popAllPoTokenContinuations().forEach { (_, cont) ->
            runCatching { cont.resumeWithException(error) }
        }
    }

    private fun makeBotguardServiceRequest(
        url: String,
        data: String,
        handleResponseBody: (String) -> Unit,
    ) {
        scope.launch(exceptionHandler) {
            val requestBuilder = okhttp3.Request.Builder()
                .post(data.toRequestBody())
                .headers(
                    mapOf(
                        "User-Agent" to USER_AGENT,
                        "Accept" to "application/json",
                        "Content-Type" to "application/json+protobuf",
                        "x-goog-api-key" to GOOGLE_API_KEY,
                        "x-user-agent" to "grpc-web-javascript/0.1",
                    ).toHeaders()
                )
                .url(url)

            val (httpCode, body) = withContext(Dispatchers.IO) {
                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    response.code to if (response.code == 200) response.body?.string() else null
                }
            }
            if (body.isNullOrEmpty()) {
                onInitializationErrorCloseAndCancel(
                    PoTokenException("Invalid botguard response (code=$httpCode, empty body)")
                )
            } else {
                handleResponseBody(body)
            }
        }
    }

    private fun onInitializationErrorCloseAndCancel(error: Throwable) {
        closeWithError(error)
        if (initResumed.compareAndSet(false, true)) {
            runCatching { continuation.resumeWithException(error) }
        }
    }

    override fun close() {
        closeWithError(PoTokenException("PoTokenWebView closed"))
    }

    private fun closeWithError(error: Throwable) {
        if (!isClosed.compareAndSet(false, true)) return
        scope.cancel()
        failAllPoTokenContinuations(error)

        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyWebView()
        } else {
            Handler(Looper.getMainLooper()).post { destroyWebView() }
        }
    }

    @MainThread
    private fun destroyWebView() {
        runCatching {
            webView.clearHistory()
            webView.clearCache(true)
            webView.loadUrl("about:blank")
            webView.onPause()
            webView.removeAllViews()
            webView.destroy()
        }.onFailure {
            Timber.tag(TAG).w(it, "PoTokenWebView teardown failed")
        }
    }

    companion object {
        private const val TAG = "PoTokenWebView"
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.3"
        private const val JS_INTERFACE = "PoTokenWebView"

        const val INIT_TIMEOUT_MS: Long = 45_000L
        const val GENERATE_TIMEOUT_MS: Long = 15_000L

        private val httpClient: OkHttpClient
            get() = YTPlayerUtils.currentHttpClient()

        private const val FALLBACK_PO_TOKEN_HTML = """<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><title></title><script>
var activeMinter = null;

function runBotGuard(challenge) {
  var script = challenge.interpreterJavascript &&
    challenge.interpreterJavascript.privateDoNotAccessOrElseSafeScriptWrappedValue;
  if (!script) {
    return Promise.reject(new Error('BotGuard interpreter script missing'));
  }
  new Function(script)();
  var vm = window[challenge.globalName];
  if (!vm || !vm.a) {
    return Promise.reject(new Error('BotGuard VM unavailable'));
  }
  var signalOutput = [];
  return new Promise(function (resolve, reject) {
    var snapshotFn = null;
    try {
      vm.a(
        challenge.program,
        function (asyncSnapshot) { snapshotFn = asyncSnapshot; },
        true,
        undefined,
        function () {},
        [[], []]
      );
    } catch (e) {
      reject(new Error('BotGuard program execution failed: ' + e.message));
      return;
    }
    var elapsed = 0;
    var timer = setInterval(function () {
      if (snapshotFn) {
        clearInterval(timer);
        try {
          snapshotFn(
            function (response) {
              resolve({ webPoSignalOutput: signalOutput, botguardResponse: response });
            },
            [undefined, undefined, signalOutput, undefined]
          );
        } catch (err) {
          reject(new Error('BotGuard snapshot failed: ' + err.message));
        }
      } else if (++elapsed >= 10000) {
        clearInterval(timer);
        reject(new Error('BotGuard snapshot function timed out'));
      }
    }, 1);
  });
}

async function createPoTokenMinter(signalOutput, integrityToken) {
  var factory = signalOutput && signalOutput[0];
  if (typeof factory !== 'function') {
    throw new Error('Minter factory missing from signal output');
  }
  var result = factory(integrityToken);
  var callback = (result && typeof result.then === 'function') ? await result : result;
  if (typeof callback !== 'function') {
    throw new Error('Minter callback is not a function');
  }
  activeMinter = callback;
}

async function obtainPoToken(identifier) {
  if (!activeMinter) {
    throw new Error('PoToken minter is not initialized');
  }
  var result = activeMinter(identifier);
  var token = (result && typeof result.then === 'function') ? await result : result;
  if (!(token instanceof Uint8Array)) {
    throw new Error('Expected Uint8Array PO token');
  }
  return token;
}
</script></head><body></body></html>"""

        suspend fun getNewPoTokenGenerator(context: Context): PoTokenWebView {
            var created: PoTokenWebView? = null
            try {
                return withTimeout(INIT_TIMEOUT_MS) {
                    withContext(Dispatchers.Main) {
                        suspendCancellableCoroutine { cont ->
                            val potWv = try {
                                PoTokenWebView(context, cont)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                throw BadWebViewException("WebView creation failed: ${t.message}")
                            }
                            created = potWv
                            potWv.loadHtmlAndObtainBotguard()
                        }
                    }
                }
            } catch (_: TimeoutCancellationException) {
                Timber.tag(TAG).e("PoTokenWebView init timed out after ${INIT_TIMEOUT_MS}ms")
                closeQuietly(created)
                throw PoTokenException("PoTokenWebView init timed out after ${INIT_TIMEOUT_MS}ms")
            } catch (e: CancellationException) {
                closeQuietly(created)
                throw e
            }
        }

        private suspend fun closeQuietly(potWv: PoTokenWebView?) {
            if (potWv == null) return
            withContext(NonCancellable + Dispatchers.Main) {
                potWv.initResumed.set(true)
                potWv.close()
            }
        }
    }
}
