package iad1tya.echo.music.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.echo.innertube.YouTube
import com.echo.innertube.utils.parseCookieString
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.R
import iad1tya.echo.music.auth.WavynAuthDialog
import iad1tya.echo.music.auth.WavynFirebaseAuthManager
import iad1tya.echo.music.constants.AccountEmailKey
import iad1tya.echo.music.constants.InnerTubeCookieKey
import iad1tya.echo.music.constants.UseLoginForBrowse
import iad1tya.echo.music.constants.YtmSyncKey
import iad1tya.echo.music.constants.YtmSyncLibraryContentKey
import iad1tya.echo.music.constants.YtmSyncPlaylistsKey
import iad1tya.echo.music.spotify.SpotifyAuthManager
import iad1tya.echo.music.ui.component.AccountSwitcherDropdown
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.AccountSettingsViewModel
import iad1tya.echo.music.viewmodels.HomeViewModel
import kotlinx.coroutines.launch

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

    val (accountEmail, _) = rememberPreference(AccountEmailKey, "")
    val (innerTubeCookie, onInnerTubeCookieChange) = rememberPreference(InnerTubeCookieKey, "")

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

    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showWavynAuthDialog by remember { mutableStateOf(false) }
    val hasUpdate = latestVersionName != BuildConfig.VERSION_NAME
    val hasAnySession = isSpotifyLoggedIn || isLoggedIn || firebaseUser != null

    val resolvedAvatarUrl = when {
        firebaseUser?.photoUrl != null -> firebaseUser?.photoUrl.toString()
        isSpotifyLoggedIn && !currentSpotifyUser?.avatarUrl.isNullOrBlank() ->
            currentSpotifyUser?.avatarUrl
        isLoggedIn && !accountImageUrl.isNullOrBlank() -> accountImageUrl
        else -> null
    }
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
        else -> "Sync with Google, Email, or Phone"
    }

    Column(
        modifier = modifier
            .background(colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BcPageTitle(
                text = "Profile",
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .padding(end = 16.dp, bottom = 6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surfaceVariant),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 1. Profile Header Card
        BcSettingsGroup(topSpacing = 2.dp) {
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurface.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        resolvedAvatarUrl != null -> AsyncImage(
                            model = resolvedAvatarUrl,
                            contentDescription = headerName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape),
                        )
                        isSpotifyLoggedIn -> Icon(
                            painter = painterResource(R.drawable.ic_spotify),
                            contentDescription = "Spotify",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(26.dp),
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Profile",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isSpotifyLoggedIn || isLoggedIn) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (!hasAnySession) {
                BcRowDivider(startInset = 16.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.onSurface,
                            contentColor = colorScheme.surface,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Google", fontWeight = FontWeight.SemiBold)
                    }
                    FilledTonalButton(
                        onClick = { showWavynAuthDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.onSurface.copy(alpha = 0.10f),
                            contentColor = colorScheme.onSurface,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Email / Phone", fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        if (!isSpotifyLoggedIn) {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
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

        // Centered red Log out row
        if (hasAnySession) {
            BcSettingsGroup(topSpacing = 12.dp) {
                BcDestructiveRow(
                    label = stringResource(R.string.action_logout),
                    onClick = {
                        when {
                            isSpotifyLoggedIn -> {
                                coroutineScope.launch { SpotifyAuthManager.logout() }
                            }
                            isLoggedIn -> {
                                coroutineScope.launch {
                                    activeAccount?.let { account ->
                                        accountSettingsViewModel.logoutAccount(
                                            context = context,
                                            accountId = account.id,
                                            onCookieChange = onInnerTubeCookieChange,
                                        )
                                    }
                                }
                            }
                            firebaseUser != null -> {
                                coroutineScope.launch {
                                    WavynFirebaseAuthManager.signOut(context)
                                    Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                )
            }
        }

        // 2. Listening Group
        BcSettingsGroup(header = "Listening") {
            BcSettingsRow(
                title = stringResource(R.string.history),
                iconPainter = painterResource(R.drawable.history),
                onClick = {
                    onClose()
                    navController.navigate("history")
                },
            )
            BcRowDivider()
            BcSettingsRow(
                title = stringResource(R.string.stats),
                iconPainter = painterResource(R.drawable.stats),
                onClick = {
                    onClose()
                    navController.navigate("stats")
                },
            )
            if (!isLoggedIn) {
                BcRowDivider()
                BcSettingsRow(
                    title = "Connect YouTube Music",
                    icon = Icons.Rounded.MusicNote,
                    onClick = {
                        onClose()
                        navController.navigate("login")
                    },
                )
            }
            if (!isSpotifyLoggedIn) {
                BcRowDivider()
                BcSettingsRow(
                    title = "Connect Spotify",
                    iconPainter = painterResource(R.drawable.ic_spotify),
                    onClick = {
                        onClose()
                        navController.navigate("spotify_login")
                    },
                )
            }
        }

        // 3. Sync Group (when YTM logged in)
        if (isLoggedIn) {
            BcSettingsGroup(header = "Sync") {
                BcToggleRow(
                    title = stringResource(R.string.more_content),
                    icon = Icons.Rounded.AddCircleOutline,
                    checked = useLoginForBrowse,
                    onCheckedChange = {
                        YouTube.useLoginForBrowse = it
                        onUseLoginForBrowseChange(it)
                    },
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.yt_sync),
                    icon = Icons.Rounded.Cached,
                    checked = ytmSync,
                    onCheckedChange = onYtmSyncChange,
                )
                BcSubToggleRow(
                    title = stringResource(R.string.yt_sync_library_content),
                    checked = ytmSync && ytmSyncLibraryContent,
                    enabled = ytmSync,
                    onCheckedChange = onYtmSyncLibraryContentChange,
                )
                BcSubToggleRow(
                    title = stringResource(R.string.yt_sync_playlists),
                    checked = ytmSync && ytmSyncPlaylists,
                    enabled = ytmSync,
                    onCheckedChange = onYtmSyncPlaylistsChange,
                )
            }
        }

        // 4. App Group
        BcSettingsGroup(header = "App") {
            BcSettingsRow(
                title = stringResource(R.string.settings),
                icon = Icons.Rounded.Settings,
                badge = if (hasUpdate) "Update" else null,
                subtitle = if (hasUpdate) "v$latestVersionName available" else null,
                onClick = {
                    val alreadyFromSettings =
                        navController.previousBackStackEntry?.destination?.route == "settings"
                    onClose()
                    if (!alreadyFromSettings) {
                        navController.navigate("settings") { launchSingleTop = true }
                    }
                },
            )
            BcRowDivider()
            BcSettingsRow(
                title = stringResource(R.string.backup_restore),
                icon = Icons.Rounded.SettingsBackupRestore,
                onClick = {
                    onClose()
                    navController.navigate("settings/backup_restore")
                },
            )
            if (isLoggedIn) {
                BcRowDivider()
                BcSettingsRow(
                    title = "Manage accounts",
                    icon = Icons.Rounded.ManageAccounts,
                    onClick = {
                        onClose()
                        navController.navigate("account")
                    },
                )
            }
        }

        Text(
            text = "Wavyn Music v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 8.dp),
        )
    }

    if (showWavynAuthDialog) {
        WavynAuthDialog(
            onDismiss = { showWavynAuthDialog = false },
            onSuccess = { showWavynAuthDialog = false },
        )
    }
}
