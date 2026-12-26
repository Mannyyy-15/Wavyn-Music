package iad1tya.echo.music.spotify

import android.util.Log
import com.echo.innertube.CloudflareDnsResolver
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object SpotifyApiService {
    private const val TAG = "SpotifyApiService"
    private const val BASE_URL = "https://api.spotify.com/v1"
    private const val PARTNER_GQL_URL = "https://api-partner.spotify.com/pathfinder/v1/query"
    private const val SPCLIENT_BASE = "https://spclient.wg.spotify.com"

    @Volatile
    var lastApiError: String? = null
        private set

    private fun JsonObject.optStringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asString }.getOrNull()
    }

    private fun JsonObject.optIntOrDefault(key: String, default: Int = 0): Int {
        val el = get(key) ?: return default
        if (el.isJsonNull || !el.isJsonPrimitive) return default
        return runCatching { el.asInt }.getOrDefault(default)
    }

    private fun JsonObject.optBoolOrDefault(key: String, default: Boolean = false): Boolean {
        val el = get(key) ?: return default
        if (el.isJsonNull || !el.isJsonPrimitive) return default
        return runCatching { el.asBoolean }.getOrDefault(default)
    }

    private fun JsonObject.optObjectOrNull(key: String): JsonObject? {
        val el = get(key) ?: return null
        return if (el.isJsonObject) el.asJsonObject else null
    }

    private fun JsonObject.optArrayOrNull(key: String): JsonArray? {
        val el = get(key) ?: return null
        return if (el.isJsonArray) el.asJsonArray else null
    }

    // Persisted GraphQL Query Hashes from Spotify Web Player bundle
    private const val HASH_PROFILE_ATTRIBUTES = "08ffb4730af3746e04a8301396f20875dbbce10c75243803091a9274eacc8ac0"
    private const val HASH_LIBRARY_V3 = "390c78e5b951029bad359785e69b07b536a509c581cbcd0aded5e5067f187455"
    private const val HASH_FETCH_LIBRARY_TRACKS = "087278b20b743578a6262c2b0b4bcd20d879c503cc359a2285baf083ef944240"
    private const val HASH_FETCH_PLAYLIST = "86dde7b9d9356e2369414647cf6950cfed96e778e129cfdfc99aea6c1613b3b0"
    private const val HASH_HOME = "76243c78b0e20ecdbe41b794dec8cbe73f75e585b0a7201b8d2e84578412847a"

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .dns(CloudflareDnsResolver)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun buildHeaders(builder: Request.Builder, accessToken: String): Request.Builder {
        return builder
            .header("Authorization", "Bearer $accessToken")
            .header("app-platform", "WebPlayer")
            .header("Origin", "https://open.spotify.com")
            .header("Referer", "https://open.spotify.com/")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
    }

    private fun buildRequest(url: String, accessToken: String): Request {
        return buildHeaders(Request.Builder().url(url), accessToken).build()
    }

    private fun buildRestRequest(url: String, accessToken: String): Request {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .build()
    }

    private suspend fun executeGraphQL(
        accessToken: String,
        operationName: String,
        sha256Hash: String,
        variables: JsonObject
    ): JsonObject? = withContext(Dispatchers.IO) {
        try {
            val extensions = JsonObject().apply {
                add("persistedQuery", JsonObject().apply {
                    addProperty("version", 1)
                    addProperty("sha256Hash", sha256Hash)
                })
            }

            val payload = JsonObject().apply {
                addProperty("operationName", operationName)
                add("variables", variables)
                add("extensions", extensions)
            }

            val requestBody = gson.toJson(payload).toRequestBody(JSON_MEDIA_TYPE)
            val request = buildHeaders(Request.Builder().url(PARTNER_GQL_URL).post(requestBody), accessToken).build()

            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                Log.w(TAG, "executeGraphQL $operationName failed: HTTP ${response.code} - $body")
                return@withContext null
            }

            gson.fromJson(body, JsonObject::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "executeGraphQL $operationName exception: ${e.message}", e)
            null
        }
    }

    /**
     * Converts Spotify image URIs (spotify:image:..., spotify:mosaic:...) to direct CDN URLs.
     */
    fun resolveSpotifyImageUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) return rawUrl
        if (rawUrl.startsWith("spotify:image:")) {
            val hash = rawUrl.removePrefix("spotify:image:").trim()
            return "https://i.scdn.co/image/$hash"
        }
        if (rawUrl.startsWith("spotify:mosaic:")) {
            val parts = rawUrl.removePrefix("spotify:mosaic:").split(":")
            val firstHash = parts.firstOrNull { it.isNotBlank() } ?: return null
            return "https://i.scdn.co/image/$firstHash"
        }
        return rawUrl
    }

    /**
     * Fetches current authenticated user's profile.
     * Tries the official REST API (/v1/me) first for OAuth 2.0 PKCE bearer tokens,
     * then falls back to GraphQL profileAttributes for Web Player sp_dc tokens.
     */
    suspend fun getMe(accessToken: String): SpotifyUser? = withContext(Dispatchers.IO) {
        lastApiError = null
        // 1. Try official Spotify REST API /v1/me (works with OAuth 2.0 PKCE tokens)
        try {
            val request = buildRestRequest("$BASE_URL/me", accessToken)
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful && body.isNotBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val id = json.optStringOrNull("id")?.trim().orEmpty()
                    val displayName = json.optStringOrNull("display_name")?.takeIf { it.isNotBlank() } ?: id
                    val email = json.optStringOrNull("email")?.takeIf { it.isNotBlank() }
                    val product = json.optStringOrNull("product")?.takeIf { it.isNotBlank() } ?: "connected"
                    var avatarUrl: String? = null
                    val images = json.optArrayOrNull("images")
                    if (images != null && images.size() > 0 && images.get(0).isJsonObject) {
                        avatarUrl = images.get(0).asJsonObject.optStringOrNull("url")
                    }
                    if (id.isNotBlank() && !displayName.equals("Micael Widell", ignoreCase = true) && id != "me") {
                        Log.i(TAG, "getMe resolved via REST /v1/me: $displayName ($id)")
                        return@withContext SpotifyUser(
                            id = id,
                            displayName = displayName,
                            email = email,
                            avatarUrl = resolveSpotifyImageUrl(avatarUrl),
                            product = product
                        )
                    }
                } else {
                    lastApiError = "Spotify /me HTTP ${response.code}: ${body.take(180)}"
                    Log.w(TAG, "getMe REST /v1/me failed: HTTP ${response.code} - $body")
                }
            }
        } catch (e: Exception) {
            lastApiError = "Spotify /me error: ${e.message}"
            Log.w(TAG, "getMe REST /v1/me exception: ${e.message}")
        }

        // 2. Fallback to GraphQL profileAttributes (native Web Player method for sp_dc tokens)
        try {
            val gql = executeGraphQL(accessToken, "profileAttributes", HASH_PROFILE_ATTRIBUTES, JsonObject())
            if (gql != null && gql.has("data")) {
                val profile = gql.getAsJsonObject("data")?.getAsJsonObject("me")?.getAsJsonObject("profile")
                if (profile != null) {
                    val username = profile.get("username")?.asString
                        ?: profile.get("uri")?.asString?.removePrefix("spotify:user:") ?: ""
                    val name = profile.get("name")?.asString ?: username
                    var avatarUrl: String? = null
                    val sources = profile.getAsJsonObject("avatar")?.getAsJsonArray("sources")
                    if (sources != null && sources.size() > 0) {
                        avatarUrl = sources.get(0).asJsonObject.get("url")?.asString
                    }
                    if (username.isNotBlank() && !name.equals("Micael Widell", ignoreCase = true) && username != "me") {
                        Log.i(TAG, "getMe resolved via GraphQL profileAttributes: $name ($username)")
                        return@withContext SpotifyUser(
                            id = username,
                            displayName = name,
                            email = null,
                            avatarUrl = resolveSpotifyImageUrl(avatarUrl),
                            product = "connected"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getMe profileAttributes exception: ${e.message}")
        }

        null
    }

    /**
     * Fetches all playlists owned, followed, or collaborated on by the user.
     * Combines GraphQL libraryV3 and REST /me/playlists.
     */
    suspend fun getUserPlaylists(accessToken: String, limit: Int = 50, offset: Int = 0): List<SpotifyPlaylist> = withContext(Dispatchers.IO) {
        val playlistMap = linkedMapOf<String, SpotifyPlaylist>()

        // 1. Try official Spotify REST API /v1/me/playlists FIRST (null-safe for Gson JsonNull)
        try {
            var nextUrl: String? = "$BASE_URL/me/playlists?limit=$limit&offset=$offset"
            var pages = 0
            while (nextUrl != null && pages < 5) {
                pages++
                val request = buildRestRequest(nextUrl, accessToken)
                nextUrl = null
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful && body.isNotBlank()) {
                        val json = gson.fromJson(body, JsonObject::class.java)
                        val items = json.optArrayOrNull("items")
                        if (items != null) {
                            for (element in items) {
                                if (!element.isJsonObject) continue
                                val item = element.asJsonObject
                                val id = item.optStringOrNull("id")?.trim().orEmpty()
                                if (id.isBlank()) continue
                                val name = item.optStringOrNull("name")?.takeIf { it.isNotBlank() } ?: "Untitled Playlist"
                                val desc = item.optStringOrNull("description")
                                val tracksObj = item.optObjectOrNull("tracks") ?: item.optObjectOrNull("items")
                                val tracksCount = tracksObj?.optIntOrDefault("total", 0) ?: 0
                                val ownerObj = item.optObjectOrNull("owner")
                                val rawOwner = ownerObj?.optStringOrNull("display_name") ?: ownerObj?.optStringOrNull("id")
                                val owner = if (!rawOwner.isNullOrBlank() && !rawOwner.equals("Micael Widell", ignoreCase = true) && rawOwner != "me" && rawOwner != "micaelwidell") rawOwner else null
                                val isCollab = item.optBoolOrDefault("collaborative", false)

                                val images = item.optArrayOrNull("images")
                                val imageUrl = if (images != null && images.size() > 0 && images.get(0).isJsonObject) {
                                    images.get(0).asJsonObject.optStringOrNull("url")
                                } else null

                                val existing = playlistMap[id]
                                if (existing == null || existing.trackCount == 0) {
                                    playlistMap[id] = SpotifyPlaylist(
                                        id = id,
                                        name = name,
                                        description = desc ?: existing?.description,
                                        imageUrl = resolveSpotifyImageUrl(imageUrl) ?: existing?.imageUrl,
                                        trackCount = if (tracksCount > 0) tracksCount else existing?.trackCount ?: 0,
                                        ownerName = owner ?: existing?.ownerName,
                                        isCollaborative = isCollab || (existing?.isCollaborative == true)
                                    )
                                }
                            }
                        }
                        nextUrl = json.optStringOrNull("next")?.takeIf { it.startsWith("https://") }
                    } else {
                        lastApiError = "Spotify /me/playlists HTTP ${response.code}: ${body.take(180)}"
                        Log.w(TAG, "REST me/playlists failed: HTTP ${response.code} - $body")
                    }
                }
            }
            if (playlistMap.isNotEmpty()) {
                lastApiError = null
            }
        } catch (e: Exception) {
            lastApiError = "Spotify /me/playlists error: ${e.message}"
            Log.w(TAG, "REST me/playlists exception: ${e.message}")
        }

        // 2. Fallback to GraphQL libraryV3 if REST returned nothing (e.g. Web Player sp_dc token)
        if (playlistMap.isEmpty()) try {
            val variables = JsonObject().apply {
                add("filters", JsonArray().apply { add("Playlists") })
                add("order", null)
                addProperty("textFilter", "")
                add("features", JsonArray().apply {
                    add("LIKED_SONGS")
                    add("YOUR_EPISODES_V2")
                    add("PRERELEASES")
                    add("EVENTS")
                })
                addProperty("limit", limit)
                addProperty("offset", offset)
                addProperty("flatten", true)
                add("expandedFolders", JsonArray())
                add("folderUri", null)
                addProperty("includeFoldersWhenFlattening", false)
            }

            val gqlResult = executeGraphQL(accessToken, "libraryV3", HASH_LIBRARY_V3, variables)
            if (gqlResult != null && gqlResult.has("data")) {
                val me = gqlResult.getAsJsonObject("data")?.getAsJsonObject("me")
                val libraryV3 = me?.getAsJsonObject("libraryV3")
                val items = libraryV3?.getAsJsonArray("items")

                if (items != null) {
                    for (elem in items) {
                        val itemWrapper = elem.asJsonObject ?: continue
                        val itemObj = itemWrapper.getAsJsonObject("item") ?: continue
                        val dataObj = itemObj.getAsJsonObject("data") ?: continue
                        val typename = dataObj.get("__typename")?.asString ?: ""

                        if (typename == "Playlist" || typename.contains("Playlist")) {
                            val uri = dataObj.get("uri")?.asString ?: itemObj.get("_uri")?.asString ?: continue
                            val id = uri.removePrefix("spotify:playlist:").trim()
                            val name = dataObj.get("name")?.asString ?: "Spotify Playlist"
                            val desc = dataObj.get("description")?.asString

                            var ownerName: String? = null
                            val ownerV2 = dataObj.getAsJsonObject("ownerV2")?.getAsJsonObject("data")
                            if (ownerV2 != null) {
                                val rawOwner = ownerV2.get("name")?.asString ?: ownerV2.get("username")?.asString
                                if (!rawOwner.isNullOrBlank() && !rawOwner.equals("Micael Widell", ignoreCase = true) && rawOwner != "me" && rawOwner != "micaelwidell") {
                                    ownerName = rawOwner
                                }
                            }

                            // Detect if collaborative: check attributes or collaborative boolean
                            val isCollab = dataObj.get("collaborative")?.asBoolean
                                ?: dataObj.getAsJsonArray("attributes")?.any {
                                    it.asString.contains("COLLABORATIVE", ignoreCase = true)
                                } ?: false

                            // Resolve cover image
                            var imgUrl: String? = null
                            val imagesItems = dataObj.getAsJsonObject("images")?.getAsJsonArray("items")
                            if (imagesItems != null && imagesItems.size() > 0) {
                                val sources = imagesItems.get(0).asJsonObject.getAsJsonArray("sources")
                                if (sources != null && sources.size() > 0) {
                                    imgUrl = sources.get(0).asJsonObject.get("url")?.asString
                                }
                            }
                            if (imgUrl == null) {
                                val coverSources = dataObj.getAsJsonObject("coverArt")?.getAsJsonArray("sources")
                                if (coverSources != null && coverSources.size() > 0) {
                                    imgUrl = coverSources.get(0).asJsonObject.get("url")?.asString
                                }
                            }

                            val totalCount = dataObj.getAsJsonObject("content")?.get("totalCount")?.asInt
                                ?: dataObj.getAsJsonObject("tracks")?.get("total")?.asInt ?: 0

                            playlistMap[id] = SpotifyPlaylist(
                                id = id,
                                name = name,
                                description = desc,
                                imageUrl = resolveSpotifyImageUrl(imgUrl),
                                trackCount = totalCount,
                                ownerName = ownerName,
                                isCollaborative = isCollab
                            )
                        }
                    }
                    Log.i(TAG, "libraryV3 returned ${playlistMap.size} playlists")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "libraryV3 exception: ${e.message}")
        }

        // 3. Strict stranger filter: Micael Widell's playlists can NEVER slip through
        val filtered = playlistMap.values.filter { playlist ->
            val owner = (playlist.ownerName ?: "").lowercase()
            !owner.contains("micael widell") &&
            !owner.contains("micaelwidell") &&
            !owner.contains("mickes") &&
            owner != "me"
        }

        Log.i(TAG, "getUserPlaylists final count: ${filtered.size} playlists")
        filtered
    }

    /**
     * Fetches tracks for a given Spotify playlist.
     * Uses GraphQL fetchPlaylist first, falls back to REST /playlists/{id}/tracks.
     */
    suspend fun getPlaylistTracks(accessToken: String, playlistId: String, limit: Int = 100, offset: Int = 0): List<SpotifyTrack> = withContext(Dispatchers.IO) {
        // 1. Try GraphQL fetchPlaylist
        try {
            val variables = JsonObject().apply {
                addProperty("uri", "spotify:playlist:$playlistId")
                addProperty("offset", offset)
                addProperty("limit", limit)
                addProperty("enableWatchFeedEntrypoint", true)
            }

            val gqlResult = executeGraphQL(accessToken, "fetchPlaylist", HASH_FETCH_PLAYLIST, variables)
            if (gqlResult != null && gqlResult.has("data")) {
                val playlistV2 = gqlResult.getAsJsonObject("data")?.getAsJsonObject("playlistV2")
                val content = playlistV2?.getAsJsonObject("content")
                val items = content?.getAsJsonArray("items")

                if (items != null && items.size() > 0) {
                    val tracks = mutableListOf<SpotifyTrack>()
                    for (elem in items) {
                        val itemWrapper = elem.asJsonObject ?: continue
                        val itemV2 = itemWrapper.getAsJsonObject("itemV2") ?: continue
                        val trackData = itemV2.getAsJsonObject("data") ?: continue
                        val typename = trackData.get("__typename")?.asString ?: ""
                        if (typename != "Track" && typename != "Episode" && typename.isNotBlank()) continue

                        val uri = trackData.get("uri")?.asString ?: itemV2.get("_uri")?.asString ?: continue
                        val id = uri.removePrefix("spotify:track:").removePrefix("spotify:episode:").trim()
                        val name = trackData.get("name")?.asString ?: continue
                        val durationMs = trackData.getAsJsonObject("trackDuration")?.get("totalMilliseconds")?.asLong
                            ?: trackData.getAsJsonObject("duration")?.get("totalMilliseconds")?.asLong
                            ?: trackData.get("duration_ms")?.asLong ?: 0L

                        val artists = mutableListOf<String>()
                        val artistsItems = trackData.getAsJsonObject("artists")?.getAsJsonArray("items")
                        if (artistsItems != null) {
                            for (art in artistsItems) {
                                val artName = art.asJsonObject?.getAsJsonObject("profile")?.get("name")?.asString
                                if (!artName.isNullOrBlank()) artists.add(artName)
                            }
                        }

                        val albumObj = trackData.getAsJsonObject("albumOfTrack")
                        val albumName = albumObj?.get("name")?.asString
                        var albumArtUrl: String? = null
                        val coverSources = albumObj?.getAsJsonObject("coverArt")?.getAsJsonArray("sources")
                        if (coverSources != null && coverSources.size() > 0) {
                            albumArtUrl = coverSources.get(0).asJsonObject.get("url")?.asString
                        }

                        tracks.add(
                            SpotifyTrack(
                                id = id,
                                title = name,
                                artists = if (artists.isNotEmpty()) artists else listOf("Spotify Artist"),
                                albumName = albumName,
                                albumArtUrl = resolveSpotifyImageUrl(albumArtUrl),
                                durationMs = durationMs
                            )
                        )
                    }

                    if (tracks.isNotEmpty()) {
                        Log.i(TAG, "fetchPlaylist GraphQL returned ${tracks.size} tracks for $playlistId")
                        return@withContext tracks
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchPlaylist GraphQL exception: ${e.message}")
        }

        // 2. Fallback to REST /playlists/{id}/tracks
        try {
            val url = "$BASE_URL/playlists/$playlistId/tracks?limit=$limit&offset=$offset"
            val request = buildRequest(url, accessToken)
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val items = json.getAsJsonArray("items")
                    if (items != null) {
                        return@withContext parseTrackItems(items)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getPlaylistTracks REST exception: ${e.message}", e)
        }

        emptyList()
    }

    /**
     * Fetches user's saved / liked tracks from Spotify.
     * Uses GraphQL fetchLibraryTracks first, falls back to REST /me/tracks.
     */
    suspend fun getUserSavedTracks(accessToken: String, limit: Int = 50, offset: Int = 0): List<SpotifyTrack> = withContext(Dispatchers.IO) {
        // 1. Try GraphQL fetchLibraryTracks
        try {
            val variables = JsonObject().apply {
                addProperty("offset", offset)
                addProperty("limit", limit)
            }

            val gqlResult = executeGraphQL(accessToken, "fetchLibraryTracks", HASH_FETCH_LIBRARY_TRACKS, variables)
            if (gqlResult != null && gqlResult.has("data")) {
                val me = gqlResult.getAsJsonObject("data")?.getAsJsonObject("me")
                val library = me?.getAsJsonObject("library")
                val tracksObj = library?.getAsJsonObject("tracks")
                val items = tracksObj?.getAsJsonArray("items")

                if (items != null && items.size() > 0) {
                    val tracks = mutableListOf<SpotifyTrack>()
                    for (elem in items) {
                        val itemWrapper = elem.asJsonObject ?: continue
                        val trackWrapper = itemWrapper.getAsJsonObject("track") ?: continue
                        val trackData = trackWrapper.getAsJsonObject("data") ?: trackWrapper

                        val uri = trackWrapper.get("_uri")?.asString
                            ?: trackWrapper.get("uri")?.asString
                            ?: trackData.get("uri")?.asString
                            ?: trackData.get("id")?.asString
                            ?: continue
                        val id = uri.removePrefix("spotify:track:").removePrefix("spotify:episode:").trim()
                        val name = trackData.get("name")?.asString ?: continue
                        val durationMs = trackData.getAsJsonObject("duration")?.get("totalMilliseconds")?.asLong
                            ?: trackData.getAsJsonObject("trackDuration")?.get("totalMilliseconds")?.asLong
                            ?: trackData.get("duration_ms")?.asLong ?: 0L

                        val artists = mutableListOf<String>()
                        val artistsItems = trackData.getAsJsonObject("artists")?.getAsJsonArray("items")
                        if (artistsItems != null) {
                            for (art in artistsItems) {
                                val artName = art.asJsonObject?.getAsJsonObject("profile")?.get("name")?.asString
                                    ?: art.asJsonObject?.get("name")?.asString
                                if (!artName.isNullOrBlank()) artists.add(artName)
                            }
                        }

                        val albumObj = trackData.getAsJsonObject("albumOfTrack") ?: trackData.getAsJsonObject("album")
                        val albumName = albumObj?.get("name")?.asString
                        var albumArtUrl: String? = null
                        val coverSources = albumObj?.getAsJsonObject("coverArt")?.getAsJsonArray("sources")
                            ?: albumObj?.getAsJsonArray("images")
                        if (coverSources != null && coverSources.size() > 0) {
                            albumArtUrl = coverSources.get(0).asJsonObject.get("url")?.asString
                        }

                        tracks.add(
                            SpotifyTrack(
                                id = id,
                                title = name,
                                artists = if (artists.isNotEmpty()) artists else listOf("Spotify Artist"),
                                albumName = albumName,
                                albumArtUrl = resolveSpotifyImageUrl(albumArtUrl),
                                durationMs = durationMs
                            )
                        )
                    }

                    if (tracks.isNotEmpty()) {
                        Log.i(TAG, "fetchLibraryTracks GraphQL returned ${tracks.size} liked songs")
                        return@withContext tracks
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchLibraryTracks GraphQL exception: ${e.message}")
        }

        // 2. Fallback to REST /me/tracks
        try {
            val url = "$BASE_URL/me/tracks?limit=$limit&offset=$offset"
            val request = buildRestRequest(url, accessToken)
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = gson.fromJson(body, JsonObject::class.java)
                        val items = json.getAsJsonArray("items")
                        if (items != null) {
                            return@withContext parseTrackItems(items)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getUserSavedTracks REST exception: ${e.message}", e)
        }

        emptyList()
    }

    /**
     * Fetches user's top tracks / on repeat.
     * Uses GraphQL home feed sections first, falls back to REST /me/top/tracks.
     */
    suspend fun getTopTracks(accessToken: String, timeRange: String = "medium_term", limit: Int = 20): List<SpotifyTrack> = withContext(Dispatchers.IO) {
        // 1. Try GraphQL home query
        try {
            val variables = JsonObject().apply {
                addProperty("timeZone", "Asia/Kolkata")
                addProperty("sp_t", "")
                add("facet", null)
                addProperty("sectionItemsLimit", 10)
                addProperty("homeEndUserIntegration", "INTEGRATION_WEB_PLAYER")
            }

            val gqlResult = executeGraphQL(accessToken, "home", HASH_HOME, variables)
            if (gqlResult != null && gqlResult.has("data")) {
                val home = gqlResult.getAsJsonObject("data")?.getAsJsonObject("home")
                val sections = home?.getAsJsonObject("sectionContainer")
                    ?.getAsJsonObject("sections")?.getAsJsonArray("items")

                if (sections != null) {
                    val tracks = mutableListOf<SpotifyTrack>()
                    for (section in sections) {
                        val sectionItems = section.asJsonObject?.getAsJsonObject("sectionItems")?.getAsJsonArray("items")
                            ?: continue
                        for (item in sectionItems) {
                            val content = item.asJsonObject?.getAsJsonObject("content")?.getAsJsonObject("data")
                                ?: continue
                            val typename = content.get("__typename")?.asString ?: ""
                            if (typename == "Track" || typename.contains("Track")) {
                                val uri = content.get("uri")?.asString ?: continue
                                val id = uri.removePrefix("spotify:track:").trim()
                                val name = content.get("name")?.asString ?: continue
                                val durationMs = content.getAsJsonObject("trackDuration")?.get("totalMilliseconds")?.asLong ?: 0L

                                val artists = mutableListOf<String>()
                                val artistsItems = content.getAsJsonObject("artists")?.getAsJsonArray("items")
                                if (artistsItems != null) {
                                    for (art in artistsItems) {
                                        val artName = art.asJsonObject?.getAsJsonObject("profile")?.get("name")?.asString
                                            ?: art.asJsonObject?.get("name")?.asString
                                        if (!artName.isNullOrBlank()) artists.add(artName)
                                    }
                                }

                                var albumArtUrl: String? = null
                                val coverSources = content.getAsJsonObject("albumOfTrack")?.getAsJsonObject("coverArt")?.getAsJsonArray("sources")
                                if (coverSources != null && coverSources.size() > 0) {
                                    albumArtUrl = coverSources.get(0).asJsonObject.get("url")?.asString
                                }

                                tracks.add(
                                    SpotifyTrack(
                                        id = id,
                                        title = name,
                                        artists = if (artists.isNotEmpty()) artists else listOf("Spotify Artist"),
                                        albumName = null,
                                        albumArtUrl = resolveSpotifyImageUrl(albumArtUrl),
                                        durationMs = durationMs
                                    )
                                )
                            }
                        }
                    }

                    if (tracks.isNotEmpty()) {
                        Log.i(TAG, "home GraphQL returned ${tracks.size} top/trending tracks")
                        return@withContext tracks.take(limit)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "home GraphQL exception: ${e.message}")
        }

        // 2. Fallback to REST /me/top/tracks
        try {
            val url = "$BASE_URL/me/top/tracks?time_range=$timeRange&limit=$limit"
            val request = buildRequest(url, accessToken)
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val items = json.getAsJsonArray("items")
                    if (items != null) {
                        val tracks = mutableListOf<SpotifyTrack>()
                        for (element in items) {
                            val trackObj = element.asJsonObject ?: continue
                            parseTrackObject(trackObj)?.let { tracks.add(it) }
                        }
                        return@withContext tracks
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getTopTracks REST exception: ${e.message}", e)
        }

        emptyList()
    }

    /**
     * Fetches user's top artists from Spotify.
     */
    suspend fun getTopArtists(accessToken: String, timeRange: String = "medium_term", limit: Int = 20): List<SpotifyArtist> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/me/top/artists?time_range=$timeRange&limit=$limit"
            val request = buildRequest(url, accessToken)
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val items = json.getAsJsonArray("items")
                    if (items != null) {
                        val artists = mutableListOf<SpotifyArtist>()
                        for (element in items) {
                            val item = element.asJsonObject ?: continue
                            val id = item.get("id")?.asString ?: continue
                            val name = item.get("name")?.asString ?: continue
                            val images = item.getAsJsonArray("images")
                            val imageUrl = if (images != null && images.size() > 0) {
                                images.get(0).asJsonObject.get("url")?.asString
                            } else null
                            val genresJson = item.getAsJsonArray("genres")
                            val genres = genresJson?.mapNotNull { it.asString } ?: emptyList()

                            artists.add(SpotifyArtist(id, name, resolveSpotifyImageUrl(imageUrl), genres))
                        }
                        return@withContext artists
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getTopArtists exception: ${e.message}")
        }

        emptyList()
    }

    /**
     * Fetches available genre seeds or returns curated list.
     */
    suspend fun getAvailableGenreSeeds(accessToken: String): List<String> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/recommendations/available-genre-seeds"
            val request = buildRequest(url, accessToken)
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val genres = json.getAsJsonArray("genres")
                    if (genres != null) {
                        val list = genres.mapNotNull { it.asString }
                        if (list.isNotEmpty()) return@withContext list
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getAvailableGenreSeeds fallback: ${e.message}")
        }
        defaultGenreSeeds
    }

    /**
     * Generates Spotify recommendations based on seed genres, artists, or tracks.
     */
    suspend fun getRecommendations(
        accessToken: String,
        seedGenres: List<String> = emptyList(),
        seedArtists: List<String> = emptyList(),
        seedTracks: List<String> = emptyList(),
        limit: Int = 30
    ): List<SpotifyTrack> = withContext(Dispatchers.IO) {
        try {
            val queryParams = mutableListOf("limit=$limit")
            if (seedGenres.isNotEmpty()) {
                queryParams.add("seed_genres=${seedGenres.take(3).joinToString(",")}")
            }
            if (seedArtists.isNotEmpty()) {
                queryParams.add("seed_artists=${seedArtists.take(2).joinToString(",")}")
            }
            if (seedTracks.isNotEmpty()) {
                queryParams.add("seed_tracks=${seedTracks.take(2).joinToString(",")}")
            }

            val url = "$BASE_URL/recommendations?${queryParams.joinToString("&")}"
            val request = buildRequest(url, accessToken)
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string()
                if (!body.isNullOrBlank()) {
                    val json = gson.fromJson(body, JsonObject::class.java)
                    val tracksArray = json.getAsJsonArray("tracks")
                    if (tracksArray != null) {
                        val tracks = mutableListOf<SpotifyTrack>()
                        for (element in tracksArray) {
                            val trackObj = element.asJsonObject ?: continue
                            parseTrackObject(trackObj)?.let { tracks.add(it) }
                        }
                        return@withContext tracks
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getRecommendations exception: ${e.message}")
        }
        emptyList()
    }

    private fun parseTrackItems(items: JsonArray): List<SpotifyTrack> {
        val tracks = mutableListOf<SpotifyTrack>()
        for (element in items) {
            val itemObj = element.asJsonObject ?: continue
            val trackObj = (if (itemObj.has("track")) itemObj.getAsJsonObject("track") else itemObj) ?: continue
            parseTrackObject(trackObj)?.let { tracks.add(it) }
        }
        return tracks
    }

    private fun parseTrackObject(trackObj: JsonObject): SpotifyTrack? {
        val id = trackObj.get("id")?.asString ?: return null
        val name = trackObj.get("name")?.asString ?: return null
        val durationMs = trackObj.get("duration_ms")?.asLong ?: 0L

        val artists = mutableListOf<String>()
        val artistsArray = trackObj.getAsJsonArray("artists")
        if (artistsArray != null) {
            for (artistElement in artistsArray) {
                artistElement.asJsonObject?.get("name")?.asString?.let { artists.add(it) }
            }
        }

        val albumObj = trackObj.getAsJsonObject("album")
        val albumName = albumObj?.get("name")?.asString
        val albumImages = albumObj?.getAsJsonArray("images")
        val albumArtUrl = if (albumImages != null && albumImages.size() > 0) {
            albumImages.get(0).asJsonObject.get("url")?.asString
        } else null

        val isrc = trackObj.getAsJsonObject("external_ids")?.get("isrc")?.asString

        return SpotifyTrack(
            id = id,
            title = name,
            artists = if (artists.isNotEmpty()) artists else listOf("Spotify Artist"),
            albumName = albumName,
            albumArtUrl = resolveSpotifyImageUrl(albumArtUrl),
            durationMs = durationMs,
            isrc = isrc
        )
    }

    // Default 120+ curated Spotify genres if offline or API is restricted
    val defaultGenreSeeds = listOf(
        "acoustic", "afrobeat", "alt-rock", "alternative", "ambient", "anime", "black-metal",
        "bluegrass", "blues", "bossanova", "brazil", "breakbeat", "british", "cantopop",
        "chicago-house", "children", "chill", "classical", "club", "comedy", "country",
        "dance", "dancehall", "death-metal", "deep-house", "detroit-techno", "disco",
        "disney", "drum-and-bass", "dub", "dubstep", "edm", "electro", "electronic",
        "emo", "folk", "forro", "french", "funk", "garage", "german", "gospel",
        "goth", "grindcore", "groove", "grunge", "guitar", "happy", "hard-rock",
        "hardcore", "hardstyle", "heavy-metal", "hip-hop", "holidays", "honky-tonk",
        "house", "idm", "indian", "indie", "indie-pop", "industrial", "iranian",
        "j-dance", "j-idol", "j-pop", "j-rock", "jazz", "k-pop", "kids", "latin",
        "latino", "malay", "mandopop", "metal", "metal-misc", "metalcore", "minimal-techno",
        "movies", "mpb", "new-age", "new-release", "opera", "pagode", "party",
        "philippines-opm", "piano", "pop", "pop-film", "post-dubstep", "power-pop",
        "progressive-house", "psych-rock", "punk", "punk-rock", "r-n-b", "rainy-day",
        "reggae", "reggaeton", "road-trip", "rock", "rock-n-roll", "rockabilly",
        "romance", "sad", "salsa", "samba", "sertanejo", "show-tunes", "singer-songwriter",
        "ska", "sleep", "songwriter", "soul", "soundtracks", "spanish", "study",
        "summer", "swedish", "synth-pop", "tango", "techno", "trance", "trip-hop",
        "turkish", "work-out", "world-music"
    )

    /**
     * Resolves the Spotify Canvas video stream URL for a given track.
     * Uses Spotify's Canvaz Cache endpoint on spclient.wg.spotify.com supporting binary protobuf and JSON.
     */
    suspend fun getTrackCanvas(accessToken: String, spotifyTrackId: String): String? = withContext(Dispatchers.IO) {
        try {
            val cleanId = spotifyTrackId.removePrefix("spotify:track:").trim()
            val trackUri = "spotify:track:$cleanId"
            val url = "$SPCLIENT_BASE/canvaz-cache/v0/canvases"

            // 1. Try binary protobuf request (native Spotify client protocol)
            val uriBytes = trackUri.toByteArray(Charsets.UTF_8)
            val trackMsg = ByteArray(2 + uriBytes.size).apply {
                this[0] = 0x0A // field 1, wire type 2
                this[1] = uriBytes.size.toByte()
                System.arraycopy(uriBytes, 0, this, 2, uriBytes.size)
            }
            val reqMsg = ByteArray(2 + trackMsg.size).apply {
                this[0] = 0x0A // field 1, wire type 2
                this[1] = trackMsg.size.toByte()
                System.arraycopy(trackMsg, 0, this, 2, trackMsg.size)
            }

            val protoMedia = "application/x-protobuf".toMediaType()
            val protoRequest = buildHeaders(Request.Builder().url(url), accessToken)
                .header("Accept", "application/protobuf")
                .header("User-Agent", "Spotify/9.0.34.593 iOS/18.4 (iPhone15,3)")
                .post(reqMsg.toRequestBody(protoMedia))
                .build()

            client.newCall(protoRequest).execute().use { protoResponse ->
                if (protoResponse.isSuccessful) {
                    val bytes = protoResponse.body?.bytes()
                    if (bytes != null && bytes.isNotEmpty()) {
                        val bodyString = String(bytes, Charsets.ISO_8859_1)
                        val match = Regex("""https://[^\s\u0000-\u001F"']+\.mp4""").find(bodyString)
                            ?: Regex("""https://canvaz\.scdn\.co/[^\s\u0000-\u001F"']+""").find(bodyString)
                        if (match != null) {
                            return@withContext match.value
                        }
                    }
                }
            }

            // 2. Fallback to JSON request
            val requestJson = JsonObject().apply {
                val tracksArray = JsonArray().apply {
                    val trackObj = JsonObject().apply {
                        addProperty("track_uri", trackUri)
                    }
                    add(trackObj)
                }
                add("tracks", tracksArray)
            }

            val jsonRequest = buildHeaders(Request.Builder().url(url), accessToken)
                .post(requestJson.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(jsonRequest).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyString = response.body?.string() ?: return@withContext null
                val root = gson.fromJson(bodyString, JsonObject::class.java)
                val canvases = root.getAsJsonArray("canvases") ?: return@withContext null
                if (canvases.size() > 0) {
                    val first = canvases.get(0).asJsonObject
                    return@withContext first.get("canvas_url")?.asString
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error fetching Spotify canvas: ${e.message}")
            null
        }
    }

    /**
     * Searches Spotify catalog for a track and returns its Spotify track ID.
     */
    suspend fun searchTrackId(accessToken: String, query: String): String? = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
            val url = "$BASE_URL/search?type=track&limit=1&q=$encodedQuery"
            val request = buildRequest(url, accessToken)
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyString = response.body?.string() ?: return@withContext null
                val root = gson.fromJson(bodyString, JsonObject::class.java)
                val tracks = root.getAsJsonObject("tracks")?.getAsJsonArray("items")
                if (tracks != null && tracks.size() > 0) {
                    val first = tracks.get(0).asJsonObject
                    return@withContext first.get("id")?.asString
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "searchTrackId failed for '$query': ${e.message}")
        }
        null
    }
}
