package iad1tya.echo.music.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.ListenTogetherUsernameKey
import iad1tya.echo.music.listentogether.ConnectionState
import iad1tya.echo.music.listentogether.ListenTogetherEvent
import iad1tya.echo.music.listentogether.RoomRole
import iad1tya.echo.music.listentogether.UserInfo
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.viewmodels.ListenTogetherViewModel

private val OnlineGreen = Color(0xFF22C55E)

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

    val localMetadata = playerConnection?.mediaMetadata?.collectAsState()?.value

    val (savedUsername, onSavedUsernameChange) = rememberPreference(
        key = ListenTogetherUsernameKey,
        defaultValue = "",
    )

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
                    errorMessage = event.reason.ifBlank { "Join request declined" }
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
                "Join my Wavyn Music party! Code: $code",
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
            Toast.makeText(context, "Nothing to paste", Toast.LENGTH_SHORT).show()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val cardColor = if (isDark) Color.White.copy(alpha = 0.07f) else colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else colorScheme.outlineVariant.copy(alpha = 0.45f)

    val statusColor = when (connectionState) {
        ConnectionState.CONNECTED -> OnlineGreen
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> colorScheme.primary
        ConnectionState.ERROR -> colorScheme.error
        ConnectionState.DISCONNECTED -> colorScheme.onSurfaceVariant
    }
    val statusLabel = when (connectionState) {
        ConnectionState.CONNECTED -> "Online"
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> "Connecting"
        ConnectionState.ERROR, ConnectionState.DISCONNECTED -> "Offline"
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
                    Row(
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clip(CircleShape)
                            .clickable {
                                when (connectionState) {
                                    ConnectionState.CONNECTED -> viewModel.disconnect()
                                    ConnectionState.ERROR -> viewModel.forceReconnect()
                                    else -> viewModel.connect()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "error_banner") {
                AnimatedVisibility(
                    visible = !errorMessage.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colorScheme.errorContainer.copy(alpha = 0.7f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            M3IconButton(
                                onClick = { errorMessage = null },
                                modifier = Modifier.size(24.dp),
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
                item(key = "landing_spacer") {
                    Spacer(Modifier.height(12.dp))
                }

                // 1. Your Name
                item(key = "username_field") {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = { Text("Your Name") },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.person),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words
                        ),
                        singleLine = true,
                        colors = partyTextFieldColors(isDark),
                    )
                }

                // 2. Start a party card
                item(key = "create_room_card") {
                    PartyCard(color = cardColor) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Start a party",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                                Text(
                                    text = "Listen in sync together",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }

                            localMetadata?.title?.takeIf { it.isNotBlank() }?.let { title ->
                                Text(
                                    text = "Playing: $title",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                if (connectionState == ConnectionState.CONNECTING ||
                                    connectionState == ConnectionState.RECONNECTING
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = "Create Room",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // 3. Join a party card
                item(key = "join_room_card") {
                    PartyCard(color = cardColor) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Join a party",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )

                            OutlinedTextField(
                                value = roomCode,
                                onValueChange = { value ->
                                    roomCode = value
                                        .filter { it.isLetterOrDigit() }
                                        .uppercase()
                                        .take(8)
                                },
                                placeholder = { Text("Room code") },
                                trailingIcon = {
                                    M3IconButton(onClick = pasteRoomCode) {
                                        Icon(
                                            painter = painterResource(R.drawable.content_copy),
                                            contentDescription = "Paste code",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 2.sp,
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Characters
                                ),
                                singleLine = true,
                                colors = partyTextFieldColors(isDark),
                            )

                            Button(
                                onClick = {
                                    val cleanName = username.trim()
                                    onSavedUsernameChange(cleanName)
                                    errorMessage = null
                                    joinRequested = true
                                    viewModel.joinRoom(roomCode.trim(), cleanName)
                                },
                                enabled = username.isNotBlank() && roomCode.length >= 4 && !joinRequested,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDark) Color.White.copy(alpha = 0.14f) else colorScheme.secondaryContainer,
                                    contentColor = colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                if (joinRequested) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Waiting...", fontWeight = FontWeight.SemiBold)
                                } else {
                                    Text("Join Room", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // 4. Optional Rejoin pill
                if (!persistedRoomCode.isNullOrBlank()) {
                    item(key = "rejoin_pill") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    viewModel.forceReconnect()
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = "Rejoin $persistedRoomCode",
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            } else {
                // =========================================================
                // ACTIVE ROOM
                // =========================================================
                val activeRoom = roomState!!
                val code = activeRoom.roomCode
                val isHost = role == RoomRole.HOST
                val track = activeRoom.currentTrack

                // Room Code Card
                item(key = "room_code_card") {
                    PartyCard(color = cardColor) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "ROOM CODE",
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 1.5.sp,
                                color = colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = code.chunked(4).joinToString(" "),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 4.sp,
                                ),
                                color = colorScheme.onSurface,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { copyRoomCode(code) },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, dividerColor),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.content_copy),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { shareRoom(code) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.share),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }

                // Now Playing Row
                if (track != null) {
                    item(key = "now_playing_row") {
                        PartyCard(color = cardColor) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (!track.thumbnail.isNullOrBlank()) {
                                    AsyncImage(
                                        model = track.thumbnail,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colorScheme.primary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.music_note),
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (track.artist.isNotBlank()) {
                                        Text(
                                            text = track.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pending Requests (Host only, only when non-empty)
                if (isHost && pendingJoinRequests.isNotEmpty()) {
                    item(key = "pending_requests") {
                        PartyCard(color = cardColor) {
                            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = "Requests (${pendingJoinRequests.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                                pendingJoinRequests.forEachIndexed { index, request ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            color = dividerColor,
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
                                        PersonAvatar(name = request.username, isConnected = true, isHost = false)
                                        Text(
                                            text = request.username,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(onClick = { viewModel.rejectJoin(request.userId) }) {
                                            Text("No")
                                        }
                                        Button(
                                            onClick = { viewModel.approveJoin(request.userId) },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                        ) {
                                            Text("Accept")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // People List
                item(key = "people_card") {
                    PartyCard(color = cardColor) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "People (${activeRoom.users.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                            activeRoom.users.forEachIndexed { index, user ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = dividerColor,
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
                                    PersonAvatar(
                                        name = user.username,
                                        isConnected = user.isConnected,
                                        isHost = user.isHost,
                                    )
                                    Text(
                                        text = if (isMe) "${user.username} (You)" else user.username,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (user.isHost) {
                                        Text(
                                            text = "Host",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.primary,
                                        )
                                    } else if (isHost && !isMe) {
                                        M3IconButton(
                                            onClick = { userToKick = user },
                                            modifier = Modifier.size(32.dp),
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

                // Leave Room button
                item(key = "leave_room") {
                    OutlinedButton(
                        onClick = { showLeaveDialog = true },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = if (isHost) "End Room" else "Leave Room",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(40.dp)) }
        }
    }

    if (showLeaveDialog) {
        val isHost = role == RoomRole.HOST
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text(if (isHost) "End this room?" else "Leave this room?") },
            text = {
                Text(
                    if (isHost) {
                        "Everyone in this room will be disconnected."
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
                    Text(if (isHost) "End Room" else "Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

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
private fun PartyCard(
    color: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = color,
    ) {
        Column(content = content)
    }
}

@Composable
private fun partyTextFieldColors(isDark: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
    unfocusedBorderColor = if (isDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outlineVariant,
    focusedContainerColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.6f),
    unfocusedContainerColor = if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.5f),
)

@Composable
private fun PersonAvatar(
    name: String,
    isConnected: Boolean,
    isHost: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.size(36.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    if (isHost) colorScheme.primary.copy(alpha = 0.2f)
                    else colorScheme.secondaryContainer.copy(alpha = 0.6f)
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
        if (isConnected) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(OnlineGreen)
                    .border(1.5.dp, colorScheme.surfaceContainerLow, CircleShape),
            )
        }
    }
}
