package iad1tya.echo.music.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.echo.innertube.models.WatchEndpoint
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.LocalPlayerConnection
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.StatPeriod
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.extensions.togglePlayPause
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.playback.queues.ListQueue
import iad1tya.echo.music.playback.queues.YouTubeQueue
import iad1tya.echo.music.ui.component.ChoiceChipsRow
import iad1tya.echo.music.ui.component.EmptyPlaceholder
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.LocalAlbumsGrid
import iad1tya.echo.music.ui.component.LocalArtistsGrid
import iad1tya.echo.music.ui.component.LocalMenuState
import iad1tya.echo.music.ui.menu.AlbumMenu
import iad1tya.echo.music.ui.menu.ArtistMenu
import iad1tya.echo.music.ui.menu.SongMenu
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.joinByBullet
import iad1tya.echo.music.utils.makeTimeString
import iad1tya.echo.music.viewmodels.StatsViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    navController: NavController,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme

    val indexChips by viewModel.indexChips.collectAsState()
    val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsState()
    val mostPlayedSongsStats by viewModel.mostPlayedSongsStats.collectAsState()
    val mostPlayedArtists by viewModel.mostPlayedArtists.collectAsState()
    val mostPlayedAlbums by viewModel.mostPlayedAlbums.collectAsState()
    val firstEvent by viewModel.firstEvent.collectAsState()
    val currentDate = LocalDateTime.now()

    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val selectedOption by viewModel.selectedOption.collectAsState()

    val dailyDates =
        if (firstEvent != null) {
            generateSequence(currentDate) { it.minusDays(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp?.minusDays(1)) }
                .take(7)
                .mapIndexed { index, date ->
                    val formatter = DateTimeFormatter.ofPattern("dd MMM")
                    val formattedDate = formatter.format(date)
                    val text = when {
                        index == 0 -> context.getString(R.string.today)
                        index == 1 -> context.getString(R.string.yesterday)
                        date.year != currentDate.year -> "$formattedDate, ${date.year}"
                        else -> formattedDate
                    }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val weeklyDates =
        if (firstEvent != null) {
            generateSequence(currentDate) { it.minusWeeks(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp?.minusWeeks(1)) }
                .mapIndexed { index, date ->
                    val endDate = date.plusWeeks(1).minusDays(1).coerceAtMost(currentDate)
                    val formatter = DateTimeFormatter.ofPattern("dd MMM")
                    val startDateFormatted = formatter.format(date)
                    val endDateFormatted = formatter.format(endDate)
                    val text = when {
                        date.year != currentDate.year -> "$startDateFormatted, ${date.year} - $endDateFormatted, ${endDate.year}"
                        date.month != endDate.month -> "$startDateFormatted - $endDateFormatted"
                        else -> "${date.dayOfMonth} - $endDateFormatted"
                    }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val monthlyDates =
        if (firstEvent != null) {
            generateSequence(currentDate.plusMonths(1).withDayOfMonth(1).minusDays(1)) { it.minusMonths(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp?.withDayOfMonth(1)) }
                .mapIndexed { index, date ->
                    val formattedDate = DateTimeFormatter.ofPattern("MMM").format(date)
                    Pair(index, if (date.year != currentDate.year) "$formattedDate ${date.year}" else formattedDate)
                }.toList()
        } else {
            emptyList()
        }

    val yearlyDates =
        if (firstEvent != null) {
            generateSequence(currentDate.plusYears(1).withDayOfYear(1).minusDays(1)) { it.minusYears(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp) }
                .mapIndexed { index, date -> Pair(index, "${date.year}") }
                .toList()
        } else {
            emptyList()
        }

    val totalTime = mostPlayedSongsStats.sumOf { it.timeListened ?: 0L }
    val totalPlays = mostPlayedSongsStats.sumOf { it.songCountListened.toLong() }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                .asPaddingValues(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)),
        ) {
            item(key = "choice_chips") {
                ChoiceChipsRow(
                    chips = when (selectedOption) {
                        OptionStats.DAYS -> dailyDates
                        OptionStats.WEEKS -> weeklyDates
                        OptionStats.MONTHS -> monthlyDates
                        OptionStats.YEARS -> yearlyDates
                        OptionStats.CONTINUOUS -> listOf(
                            StatPeriod.WEEK_1.ordinal to pluralStringResource(R.plurals.n_week, 1, 1),
                            StatPeriod.MONTH_1.ordinal to pluralStringResource(R.plurals.n_month, 1, 1),
                            StatPeriod.MONTH_3.ordinal to pluralStringResource(R.plurals.n_month, 3, 3),
                            StatPeriod.MONTH_6.ordinal to pluralStringResource(R.plurals.n_month, 6, 6),
                            StatPeriod.YEAR_1.ordinal to pluralStringResource(R.plurals.n_year, 1, 1),
                            StatPeriod.ALL.ordinal to stringResource(R.string.filter_all),
                        )
                    },
                    options = listOf(
                        OptionStats.CONTINUOUS to stringResource(id = R.string.continuous),
                        OptionStats.DAYS to stringResource(R.string.days),
                        OptionStats.WEEKS to stringResource(R.string.weeks),
                        OptionStats.MONTHS to stringResource(R.string.months),
                        OptionStats.YEARS to stringResource(R.string.years),
                    ),
                    selectedOption = selectedOption,
                    onSelectionChange = {
                        viewModel.selectedOption.value = it
                        viewModel.indexChips.value = 0
                    },
                    currentValue = indexChips,
                    onValueUpdate = { viewModel.indexChips.value = it },
                )
            }

            if (mostPlayedSongsStats.isEmpty() && mostPlayedArtists.isEmpty()) {
                item(key = "empty_stats") {
                    EmptyPlaceholder(
                        icon = R.drawable.stats,
                        text = stringResource(R.string.no_results_found),
                        modifier = Modifier.padding(top = 64.dp),
                    )
                }
            } else {
                // 1. Hero Overview Card — Total Plays & Listening Time prominent in sleek translucent glass card
                item(key = "hero_summary") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.36f),
                        border = BorderStroke(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.06f),
                                )
                            )
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1.25f)) {
                                        Text(
                                            text = stringResource(R.string.stat_listening_time).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = makeTimeString(totalTime),
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(0.9f)) {
                                        Text(
                                            text = stringResource(R.string.stat_total_plays).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "$totalPlays",
                                            style = MaterialTheme.typography.headlineLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (mostPlayedSongs.isNotEmpty()) {
                                    Surface(
                                        onClick = {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = context.getString(R.string.most_played_songs),
                                                    items = mostPlayedSongs
                                                        .map { it.toMediaMetadata().toMediaItem() }
                                                        .shuffled(),
                                                )
                                            )
                                        },
                                        shape = CircleShape,
                                        color = colorScheme.primary.copy(alpha = 0.22f),
                                        border = BorderStroke(0.8.dp, colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = painterResource(R.drawable.shuffle),
                                                contentDescription = "Shuffle most played",
                                                tint = colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                MetricStat(value = "${mostPlayedSongsStats.size}", label = stringResource(R.string.songs))
                                MetricStat(value = "${mostPlayedArtists.size}", label = stringResource(R.string.artists))
                                MetricStat(value = "${mostPlayedAlbums.size}", label = stringResource(R.string.albums))
                            }
                        }
                    }
                }

                // 2. #1 Spotlight Row (Top Song & Top Artist highlighted bigger)
                val topSong = mostPlayedSongsStats.firstOrNull()
                val topArtist = mostPlayedArtists.firstOrNull()
                if (topSong != null || topArtist != null) {
                    item(key = "spotlight") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (topSong != null) {
                                SpotlightCard(
                                    badge = "#1 SONG",
                                    title = topSong.title,
                                    subtitle = makeTimeString(topSong.timeListened),
                                    imageUrl = topSong.thumbnailUrl,
                                    isCircle = false,
                                    onClick = {
                                        if (topSong.id == mediaMetadata?.id) {
                                            playerConnection.player.togglePlayPause()
                                        } else {
                                            playerConnection.playQueue(
                                                YouTubeQueue(
                                                    endpoint = WatchEndpoint(topSong.id),
                                                    preloadItem = mostPlayedSongs[0].toMediaMetadata(),
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (topArtist != null) {
                                SpotlightCard(
                                    badge = "#1 ARTIST",
                                    title = topArtist.artist.name,
                                    subtitle = pluralStringResource(
                                        R.plurals.n_time,
                                        topArtist.songCount,
                                        topArtist.songCount,
                                    ),
                                    imageUrl = topArtist.artist.thumbnailUrl,
                                    isCircle = true,
                                    onClick = { navController.navigate("artist/${topArtist.id}") },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 3. Top Artists (Clean Circular Row)
                if (mostPlayedArtists.isNotEmpty()) {
                    item(key = "artists_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeading(
                                title = "Top Artists",
                                count = mostPlayedArtists.size,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = mostPlayedArtists,
                                    key = { _, artist -> artist.id },
                                ) { index, artist ->
                                    LocalArtistsGrid(
                                        title = "${index + 1}. ${artist.artist.name}",
                                        subtitle = joinByBullet(
                                            pluralStringResource(
                                                R.plurals.n_time,
                                                artist.songCount,
                                                artist.songCount,
                                            ),
                                            makeTimeString(artist.timeListened?.toLong()),
                                        ),
                                        thumbnailUrl = artist.artist.thumbnailUrl,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onClick = { navController.navigate("artist/${artist.id}") },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = artist,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            )
                                            .animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Ranked Top Songs List (Easy to read, no clipped horizontal cards)
                if (mostPlayedSongsStats.isNotEmpty()) {
                    item(key = "songs_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeading(
                                title = "Top Songs",
                                count = mostPlayedSongsStats.size,
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = colorScheme.surfaceContainerHigh.copy(alpha = 0.34f),
                                border = BorderStroke(
                                    0.8.dp,
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.16f),
                                            Color.White.copy(alpha = 0.04f),
                                        )
                                    )
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    val visibleSongs = mostPlayedSongsStats.take(15)
                                    visibleSongs.forEachIndexed { index, song ->
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = Color.White.copy(alpha = 0.08f),
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                            )
                                        }
                                        val isCurrent = song.id == mediaMetadata?.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isCurrent) {
                                                            playerConnection.player.togglePlayPause()
                                                        } else {
                                                            playerConnection.playQueue(
                                                                YouTubeQueue(
                                                                    endpoint = WatchEndpoint(song.id),
                                                                    preloadItem = mostPlayedSongs[index].toMediaMetadata(),
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        menuState.show {
                                                            SongMenu(
                                                                originalSong = mostPlayedSongs[index],
                                                                navController = navController,
                                                                onDismiss = menuState::dismiss,
                                                            )
                                                        }
                                                    },
                                                )
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (index < 3) colorScheme.primary else colorScheme.onSurfaceVariant,
                                                modifier = Modifier.width(22.dp),
                                            )
                                            AsyncImage(
                                                model = song.thumbnailUrl,
                                                contentDescription = song.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colorScheme.surfaceContainerHigh),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = song.title,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) colorScheme.primary else colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = joinByBullet(
                                                        pluralStringResource(
                                                            R.plurals.n_time,
                                                            song.songCountListened,
                                                            song.songCountListened,
                                                        ),
                                                        makeTimeString(song.timeListened),
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        SongMenu(
                                                            originalSong = mostPlayedSongs[index],
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                                onLongClick = {},
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.more_vert),
                                                    contentDescription = "More options",
                                                    tint = colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Top Albums
                if (mostPlayedAlbums.isNotEmpty()) {
                    item(key = "albums_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeading(
                                title = "Top Albums",
                                count = mostPlayedAlbums.size,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = mostPlayedAlbums,
                                    key = { _, album -> album.id },
                                ) { index, album ->
                                    val count = album.songCountListened ?: 0
                                    LocalAlbumsGrid(
                                        title = "${index + 1}. ${album.album.title}",
                                        subtitle = joinByBullet(
                                            pluralStringResource(R.plurals.n_time, count, count),
                                            makeTimeString(album.timeListened?.toLong()),
                                        ),
                                        thumbnailUrl = album.album.thumbnailUrl,
                                        isActive = album.id == mediaMetadata?.album?.id,
                                        isPlaying = isPlaying,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onClick = { navController.navigate("album/${album.id}") },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = album,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            )
                                            .animateItem(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        // Transparent TopAppBar so the animated mesh gradient flows seamlessly
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.stats),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily(Font(R.font.zalando_sans_expanded)),
                        fontWeight = FontWeight.Bold,
                    ),
                )
            },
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
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = colorScheme.onBackground,
            ),
        )
    }
}

@Composable
private fun MetricStat(
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeading(
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SpotlightCard(
    badge: String,
    title: String,
    subtitle: String,
    imageUrl: String?,
    isCircle: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.34f),
        border = BorderStroke(
            0.8.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.04f),
                )
            )
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.primary,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(if (isCircle) CircleShape else RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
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

enum class OptionStats { DAYS, WEEKS, MONTHS, YEARS, CONTINUOUS }
