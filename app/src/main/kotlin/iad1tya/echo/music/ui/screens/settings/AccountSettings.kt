package iad1tya.echo.music.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.echo.innertube.YouTube
import com.echo.innertube.utils.parseCookieString
import android.widget.Toast
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.auth.WavynAuthDialog
import iad1tya.echo.music.auth.WavynFirebaseAuthManager
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AccountChannelHandleKey
import iad1tya.echo.music.constants.AccountEmailKey
import iad1tya.echo.music.constants.AccountNameKey
import iad1tya.echo.music.constants.DataSyncIdKey
import iad1tya.echo.music.constants.InnerTubeCookieKey
import iad1tya.echo.music.constants.UseLoginForBrowse
import iad1tya.echo.music.constants.VisitorDataKey
import iad1tya.echo.music.constants.YtmSyncKey
import iad1tya.echo.music.constants.YtmSyncLibraryContentKey
import iad1tya.echo.music.constants.YtmSyncPlaylistsKey
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.ui.component.AccountSwitcherDropdown
import iad1tya.echo.music.ui.component.InfoLabel
import iad1tya.echo.music.ui.component.TextFieldDialog
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.AccountSettingsViewModel
import iad1tya.echo.music.viewmodels.HomeViewModel
import kotlinx.coroutines.launch

private val SpotifyGreen = Color(0xFF1DB954)

@Composable
fun AccountSettings(
    navController: NavController,
    onClose: () -> Unit,
    latestVersionName: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme

    val (accountNamePref, onAccountNameChange) = rememberPreference(AccountNameKey, "")
    val (accountEmail, onAccountEmailChange) = rememberPreference(AccountEmailKey, "")
    val (accountChannelHandle, onAccountChannelHandleChange) = rememberPreference(AccountChannelHandleKey, "")
    val (innerTubeCookie, onInnerTubeCookieChange) = rememberPreference(InnerTubeCookieKey, "")
    val (visitorData, onVisitorDataChange) = rememberPreference(VisitorDataKey, "")
    val (dataSyncId, onDataSyncIdChange) = rememberPreference(DataSyncIdKey, "")

    val isLoggedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }
    val (useLoginForBrowse, onUseLoginForBrowseChange) = rememberPreference(UseLoginForBrowse, true)
    val (ytmSync, onYtmSyncChange) = rememberPreference(YtmSyncKey, true)
    val (ytmSyncLibraryContent, onYtmSyncLibraryContentChange) = rememberPreference(YtmSyncLibraryContentKey, true)
    val (ytmSyncPlaylists, onYtmSyncPlaylistsChange) = rememberPreference(YtmSyncPlaylistsKey, true)

    val homeViewModel: HomeViewModel = hiltViewModel()
    val accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel()
    val accountName by homeViewModel.accountName.collectAsState()
    val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
    val allAccounts by accountSettingsViewModel.allAccounts.collectAsState()
    val activeAccount by accountSettingsViewModel.activeAccount.collectAsState()

    val isSpotifyLoggedIn by SpotifyAuthManager.isLoggedIn.collectAsState()
    val currentSpotifyUser by SpotifyAuthManager.currentUser.collectAsState()
    val firebaseUser by WavynFirebaseAuthManager.currentUser.collectAsState()

    var showTokenEditor by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showWavynAuthDialog by remember { mutableStateOf(false) }
    val hasUpdate = latestVersionName != BuildConfig.VERSION_NAME

    Column(
        modifier = modifier
            .background(colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Profile",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                    fontWeight = FontWeight.Bold,
                ),
                color = colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceContainerHigh),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 1. Hero Profile Card
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = if (showAccountSwitcher) {
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                } else {
                    RoundedCornerShape(20.dp)
                },
                color = colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
            ) {
                Column {
                    val resolvedAvatarUrl = when {
                        firebaseUser?.photoUrl != null -> firebaseUser?.photoUrl.toString()
                        isSpotifyLoggedIn && !currentSpotifyUser?.avatarUrl.isNullOrBlank() ->
                            currentSpotifyUser?.avatarUrl
                        isLoggedIn && !accountImageUrl.isNullOrBlank() -> accountImageUrl
                        else -> null
                    }
                    val accentColor = if (isSpotifyLoggedIn) SpotifyGreen else colorScheme.primary
                    val headerName = when {
                        !firebaseUser?.displayName.isNullOrBlank() -> firebaseUser?.displayName!!
                        !firebaseUser?.email.isNullOrBlank() -> firebaseUser?.email!!.substringBefore("@")
                        !firebaseUser?.phoneNumber.isNullOrBlank() -> firebaseUser?.phoneNumber!!
                        isSpotifyLoggedIn &&
                            !currentSpotifyUser?.displayName.isNullOrBlank() &&
                            !currentSpotifyUser?.displayName.equals("Spotify User", ignoreCase = true) ->
                            currentSpotifyUser?.displayName!!
                        isSpotifyLoggedIn -> "Spotify User"
                        isLoggedIn && accountName.isNotBlank() -> accountName
                        else -> "Sign in to Wavyn"
                    }
                    val headerSubtitle = when {
                        firebaseUser != null -> firebaseUser?.email
                            ?: firebaseUser?.phoneNumber
                            ?: "Wavyn account connected"
                        isSpotifyLoggedIn -> "Connected with Spotify"
                        isLoggedIn && allAccounts.size > 1 ->
                            stringResource(R.string.accounts_count, allAccounts.size)
                        isLoggedIn -> accountEmail.ifBlank { "Google account connected" }
                        else -> "Choose your phone account or Email/Phone"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                when {
                                    isSpotifyLoggedIn -> {
                                        onClose()
                                        navController.navigate("spotify_hub")
                                    }
                                    isLoggedIn -> showAccountSwitcher = !showAccountSwitcher
                                    else -> {
                                        onClose()
                                        navController.navigate("login")
                                    }
                                }
                            }
                            .padding(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(1.5.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                resolvedAvatarUrl != null -> AsyncImage(
                                    model = resolvedAvatarUrl,
                                    contentDescription = headerName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape),
                                )
                                isSpotifyLoggedIn -> Icon(
                                    painter = painterResource(R.drawable.ic_spotify),
                                    contentDescription = "Spotify",
                                    tint = SpotifyGreen,
                                    modifier = Modifier.size(26.dp),
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Profile",
                                    tint = accentColor,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = headerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when {
                            isSpotifyLoggedIn -> {
                                Button(
                                    onClick = {
                                        onClose()
                                        navController.navigate("spotify_hub")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Spotify Hub", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { coroutineScope.launch { SpotifyAuthManager.logout() } },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        stringResource(R.string.action_logout),
                                        color = colorScheme.error,
                                    )
                                }
                            }
                            isLoggedIn -> {
                                OutlinedButton(
                                    onClick = {
                                        showAccountSwitcher = false
                                        onClose()
                                        navController.navigate("account")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Manage")
                                }
                                OutlinedButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            activeAccount?.let { account ->
                                                accountSettingsViewModel.logoutAccount(
                                                    context = context,
                                                    accountId = account.id,
                                                    onCookieChange = onInnerTubeCookieChange,
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        stringResource(R.string.action_logout),
                                        color = colorScheme.error,
                                    )
                                }
                            }
                            firebaseUser != null -> {
                                OutlinedButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            WavynFirebaseAuthManager.signOut(context)
                                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        stringResource(R.string.action_logout),
                                        color = colorScheme.error,
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = {
                                        coroutineScope.launch {
                                            WavynFirebaseAuthManager.signInWithGoogle(context)
                                                .onSuccess { user ->
                                                    Toast.makeText(
                                                        context,
                                                        "Welcome, ${user.displayName ?: user.email ?: "Listener"}!",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                                .onFailure { err ->
                                                    Toast.makeText(
                                                        context,
                                                        err.message ?: "Google sign-in cancelled",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Google", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { showWavynAuthDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Email / Phone")
                                }
                            }
                        }
                    }
                }
            }

            if (!isLoggedIn) {
                CardDivider()
                DrawerActionRow(
                    icon = rememberVectorPainter(Icons.Rounded.MusicNote),
                    title = "Connect YouTube Music",
                    subtitle = "Sync YTM playlists & likes",
                    onClick = {
                        onClose()
                        navController.navigate("login")
                    },
                )
            }
            if (!isSpotifyLoggedIn) {
                AccountSwitcherDropdown(
                    expanded = showAccountSwitcher,
                    accounts = allAccounts,
                    activeAccountId = activeAccount?.id,
                    onSwitchAccount = { accountId ->
                        coroutineScope.launch {
                            accountSettingsViewModel.switchAccount(accountId)
                            showAccountSwitcher = false
                        }
                    },
                    onAddAccount = {
                        showAccountSwitcher = false
                        onClose()
                        navController.navigate("login")
                    },
                    onManageAccounts = {
                        showAccountSwitcher = false
                        onClose()
                        navController.navigate("account")
                    },
                )
            }
        }

        // 2. Listening Activity (Priority Navigation)
        SectionLabel("Listening")
        GroupedCard {
            DrawerActionRow(
                icon = painterResource(R.drawable.history),
                title = stringResource(R.string.history),
                subtitle = "Recently played songs",
                onClick = {
                    onClose()
                    navController.navigate("history")
                },
            )
            CardDivider()
            DrawerActionRow(
                icon = painterResource(R.drawable.stats),
                title = stringResource(R.string.stats),
                subtitle = "Top artists, songs & time",
                onClick = {
                    onClose()
                    navController.navigate("stats")
                },
            )
            if (!isLoggedIn) {
                CardDivider()
                DrawerActionRow(
                    icon = rememberVectorPainter(Icons.Rounded.MusicNote),
                    title = "Connect YouTube Music",
                    subtitle = "Sync YTM playlists & likes",
                    onClick = {
                        onClose()
                        navController.navigate("login")
                    },
                )
            }
            if (!isSpotifyLoggedIn) {
                CardDivider()
                DrawerActionRow(
                    icon = painterResource(R.drawable.ic_spotify),
                    iconTint = SpotifyGreen,
                    title = "Connect Spotify",
                    subtitle = "Import playlists & mixes",
                    onClick = {
                        onClose()
                        navController.navigate("spotify_login")
                    },
                )
            }
        }

        // 3. Sync & Library (Only when Google logged in)
        if (isLoggedIn) {
            SectionLabel("Sync")
            GroupedCard {
                DrawerSwitchRow(
                    icon = rememberVectorPainter(Icons.Rounded.AddCircleOutline),
                    title = stringResource(R.string.more_content),
                    checked = useLoginForBrowse,
                    onCheckedChange = {
                        YouTube.useLoginForBrowse = it
                        onUseLoginForBrowseChange(it)
                    },
                )
                CardDivider()
                DrawerSwitchRow(
                    icon = rememberVectorPainter(Icons.Rounded.Cached),
                    title = stringResource(R.string.yt_sync),
                    checked = ytmSync,
                    onCheckedChange = onYtmSyncChange,
                )
                CardDivider()
                DrawerSwitchRow(
                    icon = rememberVectorPainter(Icons.Rounded.MusicNote),
                    title = stringResource(R.string.yt_sync_library_content),
                    checked = ytmSync && ytmSyncLibraryContent,
                    enabled = ytmSync,
                    onCheckedChange = onYtmSyncLibraryContentChange,
                )
                CardDivider()
                DrawerSwitchRow(
                    icon = rememberVectorPainter(Icons.AutoMirrored.Rounded.PlaylistAdd),
                    title = stringResource(R.string.yt_sync_playlists),
                    checked = ytmSync && ytmSyncPlaylists,
                    enabled = ytmSync,
                    onCheckedChange = onYtmSyncPlaylistsChange,
                )
            }
        }

        // 4. App Settings
        SectionLabel("App")
        GroupedCard {
            DrawerActionRow(
                icon = rememberVectorPainter(Icons.Rounded.Settings),
                title = stringResource(R.string.settings),
                subtitle = if (hasUpdate) "Update available (v$latestVersionName)" else "Audio, theme, downloads & more",
                showBadge = hasUpdate,
                onClick = {
                    onClose()
                    navController.navigate("settings")
                },
            )
            if (isLoggedIn) {
                CardDivider()
                DrawerActionRow(
                    icon = rememberVectorPainter(Icons.Rounded.ManageAccounts),
                    title = "Manage accounts",
                    subtitle = "Switch or edit account token",
                    onClick = {
                        onClose()
                        navController.navigate("account")
                    },
                )
            } else {
                CardDivider()
                DrawerActionRow(
                    icon = rememberVectorPainter(Icons.Rounded.Key),
                    title = stringResource(R.string.advanced_login),
                    subtitle = "Sign in with cookie token",
                    onClick = { showTokenEditor = true },
                )
            }
        }

        Text(
            text = "Wavyn Music v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp),
        )
    }

    if (showWavynAuthDialog) {
        WavynAuthDialog(
            onDismiss = { showWavynAuthDialog = false },
            onSuccess = { showWavynAuthDialog = false },
        )
    }

    if (showTokenEditor) {
        val text = """
            ***INNERTUBE COOKIE*** =$innerTubeCookie
            ***VISITOR DATA*** =$visitorData
            ***DATASYNC ID*** =$dataSyncId
            ***ACCOUNT NAME*** =$accountNamePref
            ***ACCOUNT EMAIL*** =$accountEmail
            ***ACCOUNT CHANNEL HANDLE*** =$accountChannelHandle
        """.trimIndent()

        TextFieldDialog(
            initialTextFieldValue = TextFieldValue(text),
            onDone = { data ->
                data.split("\n").forEach {
                    when {
                        it.startsWith("***INNERTUBE COOKIE*** =") ->
                            onInnerTubeCookieChange(it.substringAfter("="))
                        it.startsWith("***VISITOR DATA*** =") ->
                            onVisitorDataChange(it.substringAfter("="))
                        it.startsWith("***DATASYNC ID*** =") ->
                            onDataSyncIdChange(it.substringAfter("="))
                        it.startsWith("***ACCOUNT NAME*** =") ->
                            onAccountNameChange(it.substringAfter("="))
                        it.startsWith("***ACCOUNT EMAIL*** =") ->
                            onAccountEmailChange(it.substringAfter("="))
                        it.startsWith("***ACCOUNT CHANNEL HANDLE*** =") ->
                            onAccountChannelHandleChange(it.substringAfter("="))
                    }
                }
            },
            onDismiss = { showTokenEditor = false },
            singleLine = false,
            maxLines = 20,
            isInputValid = {
                it.isNotEmpty() && "SAPISID" in parseCookieString(it)
            },
            extraContent = {
                InfoLabel(text = stringResource(R.string.token_adv_login_description))
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
    )
}

@Composable
private fun GroupedCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    )
}

@Composable
private fun DrawerActionRow(
    icon: Painter,
    title: String,
    subtitle: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    showBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BadgedBox(
            badge = {
                if (showBadge) {
                    Badge(containerColor = colorScheme.error)
                }
            },
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (showBadge) colorScheme.error else colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DrawerSwitchRow(
    icon: Painter,
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
