package iad1tya.echo.music.spotify

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.browser.customtabs.CustomTabsIntent
import com.echo.innertube.CloudflareDnsResolver
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * Spotify OAuth 2.0 Authorization Code Flow with PKCE via Chrome Custom Tabs.
 * Reuses the device's Chrome session / autofill / account picker — no Client Secret needed.
 */
object SpotifyOAuthHelper {
    private const val TAG = "SpotifyOAuthHelper"
    const val CLIENT_ID = "67568f064de84acbb190aa77494aa277"
    const val REDIRECT_URI = "wavynmusic://spotify-callback"
    const val CALLBACK_SCHEME = "wavynmusic"
    const val CALLBACK_HOST = "spotify-callback"

    private const val AUTHORIZE_URL = "https://accounts.spotify.com/authorize"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val PREFS_NAME = "spotify_oauth_pkce"
    private const val KEY_CODE_VERIFIER = "code_verifier"
    private const val KEY_STATE = "oauth_state"

    private const val SCOPES =
        "user-read-private user-read-email user-library-read user-top-read user-read-recently-played playlist-read-private playlist-read-collaborative"

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .dns(CloudflareDnsResolver)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    data class TokenResult(
        val accessToken: String,
        val refreshToken: String?,
        val expiresAtMs: Long,
    )

    fun launchLogin(context: Context, showDialog: Boolean = false) {
        val codeVerifier = generateRandomBase64(32)
        val codeChallenge = generateCodeChallenge(codeVerifier)
        val state = generateRandomBase64(16)

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CODE_VERIFIER, codeVerifier)
            .putString(KEY_STATE, state)
            .apply()

        val authUri = Uri.parse(AUTHORIZE_URL)
            .buildUpon()
            .appendQueryParameter("client_id", CLIENT_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .apply {
                if (showDialog) {
                    appendQueryParameter("show_dialog", "true")
                }
            }
            .build()

        try {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, authUri)
        } catch (e: Exception) {
            Log.w(TAG, "Custom Tabs unavailable, falling back to browser intent: ${e.message}")
            val browserIntent = Intent(Intent.ACTION_VIEW, authUri).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(browserIntent)
        }
    }

    fun isCallbackUri(uri: Uri): Boolean =
        uri.scheme == CALLBACK_SCHEME && uri.host == CALLBACK_HOST

    suspend fun handleCallback(context: Context, uri: Uri): Result<TokenResult> =
        withContext(Dispatchers.IO) {
            val error = uri.getQueryParameter("error")
            if (!error.isNullOrBlank()) {
                return@withContext Result.failure(Exception("Spotify login cancelled: $error"))
            }

            val code = uri.getQueryParameter("code")
                ?: return@withContext Result.failure(Exception("Missing authorization code"))

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedState = prefs.getString(KEY_STATE, null)
            val returnedState = uri.getQueryParameter("state")
            if (savedState.isNullOrBlank() || savedState != returnedState) {
                return@withContext Result.failure(Exception("Invalid OAuth state"))
            }

            val codeVerifier = prefs.getString(KEY_CODE_VERIFIER, null)
                ?: return@withContext Result.failure(Exception("Missing PKCE verifier"))

            prefs.edit().remove(KEY_CODE_VERIFIER).remove(KEY_STATE).apply()

            val formBody = FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("code_verifier", codeVerifier)
                .build()

            exchangeToken(formBody)
        }

    suspend fun refreshToken(refreshToken: String): TokenResult? = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("client_id", CLIENT_ID)
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        exchangeToken(formBody).getOrNull()
    }

    private fun exchangeToken(formBody: FormBody): Result<TokenResult> {
        return try {
            val request = Request.Builder()
                .url(TOKEN_URL)
                .post(formBody)
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errorDetail = runCatching {
                        val errJson = gson.fromJson(body, JsonObject::class.java)
                        errJson?.get("error_description")?.asString?.takeIf { it.isNotBlank() }
                            ?: errJson?.get("error")?.asString?.takeIf { it.isNotBlank() }
                    }.getOrNull()
                    Log.e(TAG, "Spotify token exchange failed (${response.code}): $body")
                    val message = if (!errorDetail.isNullOrBlank()) {
                        "Spotify token error (HTTP ${response.code}): $errorDetail"
                    } else {
                        "Spotify token error (HTTP ${response.code})"
                    }
                    return Result.failure(Exception(message))
                }

                val json = gson.fromJson(body, JsonObject::class.java)
                val accessToken = json.get("access_token")?.asString
                    ?: return Result.failure(Exception("Missing access_token in response"))
                val refreshToken = json.get("refresh_token")?.asString
                val expiresInSec = json.get("expires_in")?.asLong ?: 3600L

                Result.success(
                    TokenResult(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAtMs = System.currentTimeMillis() + (expiresInSec * 1000L),
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Spotify token exchange exception: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun generateRandomBase64(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
