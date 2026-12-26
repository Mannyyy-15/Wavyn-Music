package iad1tya.echo.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.ListenTogetherAutoApprovalKey
import iad1tya.echo.music.constants.ListenTogetherServerUrlKey
import iad1tya.echo.music.constants.ListenTogetherUsernameKey
import iad1tya.echo.music.listentogether.ConnectionState
import iad1tya.echo.music.listentogether.ListenTogetherEvent
import iad1tya.echo.music.listentogether.ListenTogetherServers
import iad1tya.echo.music.listentogether.RoomRole
import iad1tya.echo.music.listentogether.UserInfo
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.ListenTogetherViewModel

private val GlassBorderColor = Color.White.copy(alpha = 0.14f)
private val GlassSubtleBorderColor = Color.White.copy(alpha = 0.09f)
private val GlassInnerFill = Color.White.copy(alpha = 0.06f)
private val LiveGreen = Color(0xFF22C55E)

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ListenTogetherScreen(
    navController: NavController,
    isTab: Boolean = false,
    viewModel: ListenTogetherViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current

    val connectionState by viewModel.connectionState.collectAsState()
    val roomState by viewModel.roomState.collectAsState()
    val role by viewModel.role.collectAsState()
    val currentUserId by viewModel.userId.collectAsState()
    val pendingJoinRequests by viewModel.pendingJoinRequests.collectAsState()
    val bufferingUsers by viewModel.bufferingUsers.collectAsState()

    val localMetadata = playerConnection?.mediaMetadata?.collectAsState()?.value

    val (autoApproveNewUsers, onAutoApproveNewUsersChange) = rememberPreference(
        key = ListenTogetherAutoApprovalKey,
        defaultValue = true,
    )
    val (savedUsername, onSavedUsernameChange) = rememberPreference(
        key = ListenTogetherUsernameKey,
        defaultValue = "",
    )
    val (savedServerUrl, _) = rememberPreference(
        key = ListenTogetherServerUrlKey,
        defaultValue = ListenTogetherServers.defaultServerUrl,
    )

    val activeServer = remember(savedServerUrl) {
        ListenTogetherServers.findByUrl(savedServerUrl)
            ?: ListenTogetherServers.findByUrl(ListenTogetherServers.defaultServerUrl)
    }

    var username by rememberSaveable { mutableStateOf("") }
    var roomCode by rememberSaveable { mutableStateOf("") }
    var joinRequested by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showLeaveDialog by rememberSaveable { mutableStateOf(false) }
    var userToKick by remember { mutableStateOf<UserInfo?>(null) }

    val persistedRoomCode = remember(roomState, connectionState) {
        if (roomState == null && viewModel.hasPersistedSession) {
            viewModel.getPersistedRoomCode()
        } else {
            null
        }
    }

    LaunchedEffect(savedUsername) {
        if (username.isBlank() && savedUsername.isNotBlank()) {
            username = savedUsername
        }
    }

    LaunchedEffect(roomState) {
        if (roomState != null) {
            joinRequested = false
            errorMessage = null
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.Connected -> {
                    errorMessage = null
                }
                is ListenTogetherEvent.ConnectionError -> {
                    errorMessage = event.error
                }
                is ListenTogetherEvent.ServerError -> {
                    joinRequested = false
                    errorMessage = event.message
                }
                is ListenTogetherEvent.RoomCreated -> {
                    errorMessage = null
                    joinRequested = false
                }
                is ListenTogetherEvent.JoinApproved -> {
                    errorMessage = null
                    joinRequested = false
                }
                is ListenTogetherEvent.JoinRejected -> {
                    joinRequested = false
                    errorMessage = event.reason.ifBlank { "Join request declined by host" }
                }
                is ListenTogetherEvent.Kicked -> {
                    joinRequested = false
                    errorMessage = event.reason.ifBlank { "You were removed from the room" }
                }
                is ListenTogetherEvent.UserJoined -> {
                    Toast.makeText(context, "${event.username} joined", Toast.LENGTH_SHORT).show()
                }
                is ListenTogetherEvent.UserLeft -> {
                    Toast.makeText(context, "${event.username} left", Toast.LENGTH_SHORT).show()
                }
                is ListenTogetherEvent.HostChanged -> {
                    Toast.makeText(context, "${event.newHostName} is now host", Toast.LENGTH_SHORT).show()
                }
                else -> Unit
            }
        }
    }

    val shareRoom: (String) -> Unit = { code ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my Wavyn Music party! Open Party and enter code: $code",
            )
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share room code"))
    }

    val copyRoomCode: (String) -> Unit = { code ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Wavyn Party Room Code", code))
        Toast.makeText(context, "Code $code copied", Toast.LENGTH_SHORT).show()
    }

    val pasteRoomCode: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            .orEmpty()
            .filter { it.isLetterOrDigit() }
            .uppercase()
            .take(8)
        if (text.isNotEmpty()) {
            roomCode = text
        } else {
            Toast.makeText(context, "Clipboard has no room code", Toast.LENGTH_SHORT).show()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val statusColor = when (connectionState) {
        ConnectionState.CONNECTED -> LiveGreen
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> colorScheme.primary
        ConnectionState.ERROR -> colorScheme.error
        ConnectionState.DISCONNECTED -> colorScheme.onSurfaceVariant
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Party",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                },
                navigationIcon = {
                    if (!isTab) {
                        IconButton(
                            onClick = navController::navigateUp,
                            onLongClick = navController::backToMain,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = "Back",
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(CircleShape)
                            .clickable {
                                when (connectionState) {
                                    ConnectionState.CONNECTED -> viewModel.disconnect()
                                    ConnectionState.ERROR -> viewModel.forceReconnect()
                                    else -> viewModel.connect()
                                }
                            },
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.36f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (connectionState == ConnectionState.CONNECTING ||
                                connectionState == ConnectionState.RECONNECTING
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(10.dp),
                                    strokeWidth = 1.6.dp,
                                    color = statusColor,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                            }
                            Text(
                                text = connectionStateLabel(connectionState),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    titleContentColor = colorScheme.onBackground,
                ),
            )
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Real error banner (only shown when an actual connection/server/room error happens)
            item(key = "error_banner") {
                AnimatedVisibility(
                    visible = !errorMessage.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    GlassCard(
                        containerColor = colorScheme.errorContainer.copy(alpha = 0.55f),
                        borderColor = colorScheme.error.copy(alpha = 0.45f),
                        cornerRadius = 18.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.error),
                                contentDescription = null,
                                tint = colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            M3IconButton(
                                onClick = { errorMessage = null },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = "Dismiss",
                                    tint = colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (roomState == null) {
                // Subtitle header
                item(key = "landing_subtitle") {
                    Text(
                        text = "Listen in sync with friends in real time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                // Reconnect strip if a real previous session exists
                if (!persistedRoomCode.isNullOrBlank()) {
                    item(key = "persisted_session") {
                        GlassCard(
                            containerColor = colorScheme.primary.copy(alpha = 0.14f),
                            borderColor = colorScheme.primary.copy(alpha = 0.35f),
                            cornerRadius = 18.dp,
                            onClick = {
                                errorMessage = null
                                viewModel.forceReconnect()
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.sync),
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Previous session found",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Tap to reconnect to room ${persistedRoomCode.chunked(4).joinToString(" ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Rejoin",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                // Primary Glass Card: Start a Room
                item(key = "start_room_card") {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colorScheme.primary.copy(alpha = 0.18f))
                                        .border(1.dp, colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.group_outlined),
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Start a room",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Host playback and invite friends with a code",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Display Name input shared by both Host & Join
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Display name") },
                                placeholder = { Text("How friends see you") },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.person),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words
                                ),
                                singleLine = true,
                                colors = glassTextFieldColors(),
                            )

                            // Real preview of the user's current track (only shown when actually loaded)
                            localMetadata?.let { meta ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(GlassInnerFill)
                                        .border(1.dp, GlassSubtleBorderColor, RoundedCornerShape(14.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (!meta.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = meta.thumbnailUrl,
                                            contentDescription = meta.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colorScheme.primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.music_note),
                                                contentDescription = null,
                                                tint = colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "READY TO SYNC",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.6.sp,
                                            color = colorScheme.primary,
                                        )
                                        Text(
                                            text = meta.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val artistText = meta.artists.joinToString(", ") { it.name }
                                        if (artistText.isNotBlank()) {
                                            Text(
                                                text = artistText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }

                            // Auto-approve toggle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GlassInnerFill)
                                    .border(1.dp, GlassSubtleBorderColor, RoundedCornerShape(14.dp))
                                    .clickable { onAutoApproveNewUsersChange(!autoApproveNewUsers) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-approve guests",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Friends with your code join right away",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = autoApproveNewUsers,
                                    onCheckedChange = onAutoApproveNewUsersChange,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = colorScheme.primary,
                                    ),
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanName = username.trim()
                                    onSavedUsernameChange(cleanName)
                                    joinRequested = false
                                    errorMessage = null
                                    viewModel.createRoom(cleanName)
                                },
                                enabled = username.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) {
                                if (connectionState == ConnectionState.CONNECTING ||
                                    connectionState == ConnectionState.RECONNECTING
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(
                                    text = if (localMetadata != null) "Start room with current track" else "Start empty room",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // Secondary Glass Card: Join a Room
                item(key = "join_room_card") {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column {
                                Text(
                                    text = "Join a room",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = "Enter a room code shared by the host",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }

                            OutlinedTextField(
                                value = roomCode,
                                onValueChange = { value ->
                                    roomCode = value
                                        .filter { it.isLetterOrDigit() }
                                        .uppercase()
                                        .take(8)
                                },
                                label = { Text("Room code") },
                                placeholder = { Text("ABCD1234") },
                                trailingIcon = {
                                    M3IconButton(onClick = pasteRoomCode) {
                                        Icon(
                                            painter = painterResource(R.drawable.content_copy),
                                            contentDescription = "Paste room code",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters
                                ),
                                singleLine = true,
                                colors = glassTextFieldColors(),
                            )

                            OutlinedButton(
                                onClick = {
                                    val cleanName = username.trim()
                                    onSavedUsernameChange(cleanName)
                                    errorMessage = null
                                    joinRequested = true
                                    viewModel.joinRoom(roomCode.trim(), cleanName)
                                },
                                enabled = username.isNotBlank() && roomCode.length >= 4,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (username.isNotBlank() && roomCode.length >= 4) {
                                        colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        GlassBorderColor
                                    },
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Text(
                                    text = "Join room",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            AnimatedVisibility(visible = joinRequested) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colorScheme.primary.copy(alpha = 0.14f))
                                        .border(1.dp, colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Waiting for host approval",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Request sent to $roomCode",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = { joinRequested = false }) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact 3-step "How it works" strip (real instructions only)
                item(key = "how_it_works") {
                    GlassCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StepHint(number = "1", label = "Start room", modifier = Modifier.weight(1f))
                            StepHint(number = "2", label = "Share code", modifier = Modifier.weight(1f))
                            StepHint(number = "3", label = "Play in sync", modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Real server info footnote
                activeServer?.let { server ->
                    item(key = "server_info") {
                        Text(
                            text = "Server: ${server.name} (${server.location})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        )
                    }
                }
            } else {
                // =========================================================
                // ACTIVE PARTY STATE (100% real RoomState & actions)
                // =========================================================
                val activeRoom = roomState!!
                val code = activeRoom.roomCode
                val isHost = role == RoomRole.HOST
                val connectedCount = activeRoom.users.count { it.isConnected }

                // Room Code Hero Glass Card
                item(key = "room_hero_card") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        colorScheme.primary.copy(alpha = 0.28f),
                                        colorScheme.surfaceContainerLow.copy(alpha = 0.78f),
                                    )
                                )
                            )
                            .border(1.dp, colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = LiveGreen.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, LiveGreen.copy(alpha = 0.4f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(LiveGreen),
                                        )
                                        Text(
                                            text = if (isHost) "HOSTING" else "LISTENING",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                            color = LiveGreen,
                                        )
                                    }
                                }
                                Text(
                                    text = "$connectedCount/${activeRoom.users.size} online",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }

                            // Copyable room code well
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.24f))
                                    .border(1.dp, GlassBorderColor, RoundedCornerShape(16.dp))
                                    .clickable { copyRoomCode(code) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "ROOM CODE",
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.sp,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = code.chunked(4).joinToString(" "),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 3.sp,
                                        ),
                                        color = colorScheme.onSurface,
                                    )
                                }
                                M3IconButton(onClick = { copyRoomCode(code) }) {
                                    Icon(
                                        painter = painterResource(R.drawable.content_copy),
                                        contentDescription = "Copy room code",
                                        tint = colorScheme.onSurface,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { shareRoom(code) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.share),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Share", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { copyRoomCode(code) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, GlassBorderColor),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = colorScheme.onSurface,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.content_copy),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Copy", fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (connectionState != ConnectionState.CONNECTED) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colorScheme.errorContainer.copy(alpha = 0.45f))
                                        .clickable { viewModel.forceReconnect() }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.sync),
                                        contentDescription = null,
                                        tint = colorScheme.error,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Connection interrupted · Tap to resync",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Real Now Playing Sync Card
                item(key = "now_playing_card") {
                    val track = activeRoom.currentTrack
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (activeRoom.isPlaying) "NOW PLAYING IN SYNC" else "SYNCED · PAUSED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = if (activeRoom.isPlaying) colorScheme.primary else colorScheme.onSurfaceVariant,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = GlassInnerFill,
                                    border = BorderStroke(1.dp, GlassSubtleBorderColor),
                                ) {
                                    Text(
                                        text = if (isHost) "Host controls" else "Synced guest",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (!track?.thumbnail.isNullOrBlank()) {
                                    AsyncImage(
                                        model = track?.thumbnail,
                                        contentDescription = track?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(GlassInnerFill)
                                            .border(1.dp, GlassSubtleBorderColor, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (activeRoom.isPlaying) R.drawable.music_note else R.drawable.pause
                                            ),
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track?.title ?: "No track playing yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = when {
                                            track != null -> track.artist
                                            isHost -> "Play any song to sync everyone"
                                            else -> "Waiting for the host to play a song"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!track?.suggestedBy.isNullOrBlank()) {
                                        Text(
                                            text = "Suggested by ${track?.suggestedBy}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colorScheme.primary,
                                        )
                                    }
                                }
                            }

                            if (bufferingUsers.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.6.dp,
                                        color = colorScheme.primary,
                                    )
                                    Text(
                                        text = "Buffering: ${bufferingUsers.size} listener${if (bufferingUsers.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Pending Join Requests (Host only)
                if (isHost && pendingJoinRequests.isNotEmpty()) {
                    item(key = "pending_requests_card") {
                        GlassCard(
                            borderColor = colorScheme.primary.copy(alpha = 0.45f),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = "Join requests (${pendingJoinRequests.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                pendingJoinRequests.forEachIndexed { index, request ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = GlassSubtleBorderColor,
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        InitialAvatar(name = request.username, isHost = false, isConnected = true)
                                        Text(
                                            text = request.username,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(onClick = { viewModel.rejectJoin(request.userId) }) {
                                            Text("Decline")
                                        }
                                        Button(
                                            onClick = { viewModel.approveJoin(request.userId) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        ) {
                                            Text("Approve")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Real Participants List
                item(key = "participants_card") {
                    GlassCard {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "Participants (${activeRoom.users.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                            activeRoom.users.forEachIndexed { index, user ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = GlassSubtleBorderColor,
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                                val isMe = user.userId == currentUserId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    InitialAvatar(
                                        name = user.username,
                                        isHost = user.isHost,
                                        isConnected = user.isConnected,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = user.username,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (isMe) {
                                                Text(
                                                    text = "(You)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Text(
                                            text = when {
                                                !user.isConnected -> "Reconnecting..."
                                                user.isHost -> "Host · Controls playback"
                                                else -> "Listening in sync"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (user.isConnected) colorScheme.onSurfaceVariant else colorScheme.error.copy(alpha = 0.85f),
                                        )
                                    }
                                    if (user.isHost) {
                                        Surface(
                                            shape = CircleShape,
                                            color = colorScheme.primary.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                                        ) {
                                            Text(
                                                text = "Host",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    } else if (isHost && !isMe) {
                                        M3IconButton(
                                            onClick = { userToKick = user },
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.close),
                                                contentDescription = "Remove ${user.username}",
                                                tint = colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Host Auto-Approve Settings
                if (isHost) {
                    item(key = "host_settings") {
                        GlassCard(
                            onClick = { onAutoApproveNewUsersChange(!autoApproveNewUsers) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-approve guests",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Let friends join immediately with the room code",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = autoApproveNewUsers,
                                    onCheckedChange = onAutoApproveNewUsersChange,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    }
                }

                // Leave / End Room Action
                item(key = "leave_party") {
                    OutlinedButton(
                        onClick = { showLeaveDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.logout),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHost) "End room" else "Leave room",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    // Leave / End Room confirmation dialog
    if (showLeaveDialog) {
        val isHost = role == RoomRole.HOST
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = {
                Text(if (isHost) "End this room?" else "Leave this room?")
            },
            text = {
                Text(
                    if (isHost) {
                        "Ending the room will disconnect all listeners from sync."
                    } else {
                        "You will stop syncing playback with this party."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLeaveDialog = false
                        viewModel.leaveRoom()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(if (isHost) "End room" else "Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    // Kick user confirmation dialog (Host only)
    userToKick?.let { target ->
        AlertDialog(
            onDismissRequest = { userToKick = null },
            title = { Text("Remove ${target.username}?") },
            text = { Text("They will be disconnected from this room.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.kickUser(target.userId)
                        userToKick = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { userToKick = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
    borderColor: Color = GlassBorderColor,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Surface(
        modifier = baseModifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(content = content)
    }
}

@Composable
private fun glassTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = GlassBorderColor,
    focusedContainerColor = Color.White.copy(alpha = 0.05f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
)

@Composable
private fun InitialAvatar(
    name: String,
    isHost: Boolean,
    isConnected: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.size(40.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (isHost) colorScheme.primary.copy(alpha = 0.22f)
                    else colorScheme.secondaryContainer.copy(alpha = 0.65f)
                )
                .border(
                    1.dp,
                    if (isHost) colorScheme.primary.copy(alpha = 0.45f) else GlassBorderColor,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.trim().take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isHost) colorScheme.primary else colorScheme.onSecondaryContainer,
            )
        }
        Box(
            modifier = Modifier
                .size(10.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(if (isConnected) LiveGreen else colorScheme.error)
                .border(1.5.dp, colorScheme.surfaceContainerLow, CircleShape),
        )
    }
}

@Composable
private fun StepHint(
    number: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(colorScheme.primary.copy(alpha = 0.16f))
                .border(1.dp, colorScheme.primary.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun connectionStateLabel(state: ConnectionState): String =
    when (state) {
        ConnectionState.DISCONNECTED -> "Offline"
        ConnectionState.CONNECTING -> "Connecting"
        ConnectionState.RECONNECTING -> "Reconnecting"
        ConnectionState.CONNECTED -> "Online"
        ConnectionState.ERROR -> "Retry"
    }
