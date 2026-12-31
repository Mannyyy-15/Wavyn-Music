package iad1tya.echo.music.ui.screens.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.echo.innertube.YouTube
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AppLanguageKey
import iad1tya.echo.music.constants.ContentCountryKey
import iad1tya.echo.music.constants.ContentLanguageKey
import iad1tya.echo.music.constants.CountryCodeToName
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.HideYoutubeShortsKey
import iad1tya.echo.music.constants.LanguageCodeToName
import iad1tya.echo.music.constants.PreferredLyricsProvider
import iad1tya.echo.music.constants.PreferredLyricsProviderKey
import iad1tya.echo.music.constants.PreloadQueueLyricsEnabledKey
import iad1tya.echo.music.constants.SYSTEM_DEFAULT
import iad1tya.echo.music.constants.SponsorBlockEnabledKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberEnumPreference
import iad1tya.echo.music.utils.rememberPreference
import iad1tya.echo.music.utils.setAppLocale
import iad1tya.echo.music.viewmodels.SettingsViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 72 } }

    // Language & Region
    val (appLanguage, onAppLanguageChange) = rememberPreference(
        key = AppLanguageKey,
        defaultValue = SYSTEM_DEFAULT,
    )
    val (contentLanguage, onContentLanguageChange) = rememberPreference(
        key = ContentLanguageKey,
        defaultValue = SYSTEM_DEFAULT,
    )
    val (contentCountry, onContentCountryChange) = rememberPreference(
        key = ContentCountryKey,
        defaultValue = SYSTEM_DEFAULT,
    )

    // Content Filters
    val (hideExplicit, onHideExplicitChange) = rememberPreference(
        key = HideExplicitKey,
        defaultValue = false,
    )
    val (hideVideoSongs, onHideVideoSongsChange) = rememberPreference(
        key = HideVideoSongsKey,
        defaultValue = false,
    )
    val (hideYoutubeShorts, onHideYoutubeShortsChange) = rememberPreference(
        key = HideYoutubeShortsKey,
        defaultValue = false,
    )
    val (sponsorBlockEnabled, onSponsorBlockEnabledChange) = rememberPreference(
        key = SponsorBlockEnabledKey,
        defaultValue = false,
    )

    // Lyrics
    val (preferredProvider, onPreferredProviderChange) = rememberEnumPreference(
        key = PreferredLyricsProviderKey,
        defaultValue = PreferredLyricsProvider.BETTERLYRICS,
    )
    val (preloadQueueLyricsEnabled, onPreloadQueueLyricsEnabledChange) = rememberPreference(
        key = PreloadQueueLyricsEnabledKey,
        defaultValue = true,
    )

    // Dialog states
    var showAppLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showContentLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showContentCountryDialog by rememberSaveable { mutableStateOf(false) }
    var showLyricsProviderDialog by rememberSaveable { mutableStateOf(false) }

    val systemDefaultLabel = stringResource(R.string.system_default)
    val languageOptions = remember { listOf(SYSTEM_DEFAULT) + LanguageCodeToName.keys.toList() }
    val countryOptions = remember { listOf(SYSTEM_DEFAULT) + CountryCodeToName.keys.toList() }

    val appLanguageLabel = if (appLanguage == SYSTEM_DEFAULT || appLanguage.isBlank()) {
        systemDefaultLabel
    } else {
        LanguageCodeToName[appLanguage] ?: appLanguage
    }
    val contentLanguageLabel = if (contentLanguage == SYSTEM_DEFAULT || contentLanguage == "system") {
        systemDefaultLabel
    } else {
        LanguageCodeToName[contentLanguage] ?: contentLanguage
    }
    val contentCountryLabel = if (contentCountry == SYSTEM_DEFAULT || contentCountry == "system") {
        systemDefaultLabel
    } else {
        CountryCodeToName[contentCountry] ?: contentCountry
    }

    val providerLabel: (PreferredLyricsProvider) -> String = {
        when (it) {
            PreferredLyricsProvider.LRCLIB -> "LrcLib"
            PreferredLyricsProvider.SIMPMUSIC -> "SimpMusic"
            PreferredLyricsProvider.KUGOU -> "KuGou"
            PreferredLyricsProvider.BETTERLYRICS -> "BetterLyrics"
            PreferredLyricsProvider.LYRICSPLUS -> "LyricsPlus"
        }
    }

    if (showAppLanguageDialog) {
        ContentOptionPickerDialog(
            title = stringResource(R.string.app_language),
            options = languageOptions,
            selected = appLanguage,
            labelFor = { LanguageCodeToName.getOrElse(it) { systemDefaultLabel } },
            onSelect = { langTag ->
                val newLocale = langTag
                    .takeUnless { it == SYSTEM_DEFAULT }
                    ?.let { Locale.forLanguageTag(it) }
                    ?: Locale.getDefault()
                onAppLanguageChange(langTag)
                setAppLocale(context, newLocale)
                showAppLanguageDialog = false
            },
            onDismiss = { showAppLanguageDialog = false },
        )
    }

    if (showContentLanguageDialog) {
        ContentOptionPickerDialog(
            title = stringResource(R.string.content_language),
            options = languageOptions,
            selected = if (contentLanguage == "system") SYSTEM_DEFAULT else contentLanguage,
            labelFor = { LanguageCodeToName.getOrElse(it) { systemDefaultLabel } },
            onSelect = { newValue ->
                val locale = Locale.getDefault()
                val languageTag = locale.toLanguageTag().replace("-Hant", "")
                YouTube.locale = YouTube.locale.copy(
                    hl = newValue.takeIf { it != SYSTEM_DEFAULT }
                        ?: locale.language.takeIf { it in LanguageCodeToName }
                        ?: languageTag.takeIf { it in LanguageCodeToName }
                        ?: "en",
                )
                onContentLanguageChange(newValue)
                showContentLanguageDialog = false
            },
            onDismiss = { showContentLanguageDialog = false },
        )
    }

    if (showContentCountryDialog) {
        ContentOptionPickerDialog(
            title = stringResource(R.string.content_country),
            options = countryOptions,
            selected = if (contentCountry == "system") SYSTEM_DEFAULT else contentCountry,
            labelFor = { CountryCodeToName.getOrElse(it) { systemDefaultLabel } },
            onSelect = { newValue ->
                val locale = Locale.getDefault()
                YouTube.locale = YouTube.locale.copy(
                    gl = newValue.takeIf { it != SYSTEM_DEFAULT }
                        ?: locale.country.takeIf { it in CountryCodeToName }
                        ?: "US",
                )
                onContentCountryChange(newValue)
                showContentCountryDialog = false
            },
            onDismiss = { showContentCountryDialog = false },
        )
    }

    if (showLyricsProviderDialog) {
        ContentOptionPickerDialog(
            title = "Preferred provider",
            options = listOf(
                PreferredLyricsProvider.BETTERLYRICS,
                PreferredLyricsProvider.LRCLIB,
                PreferredLyricsProvider.SIMPMUSIC,
                PreferredLyricsProvider.KUGOU,
                PreferredLyricsProvider.LYRICSPLUS,
            ),
            selected = preferredProvider,
            labelFor = providerLabel,
            onSelect = {
                onPreferredProviderChange(it)
                showLyricsProviderDialog = false
            },
            onDismiss = { showLyricsProviderDialog = false },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .verticalScroll(scrollState),
        ) {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(2.dp),
            )

            BcPageTitle(text = stringResource(R.string.content))

            // 1. LANGUAGE & REGION
            BcSettingsGroup(
                header = "Language & Region",
                topSpacing = 8.dp,
            ) {
                BcSettingsRow(
                    title = stringResource(R.string.app_language),
                    value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) null else appLanguageLabel,
                    iconPainter = painterResource(R.drawable.language),
                    showChevron = true,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APP_LOCALE_SETTINGS,
                                    "package:${context.packageName}".toUri(),
                                )
                            )
                        } else {
                            showAppLanguageDialog = true
                        }
                    },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Content language",
                    value = contentLanguageLabel,
                    icon = Icons.Rounded.Translate,
                    showChevron = true,
                    onClick = { showContentLanguageDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Content country",
                    value = contentCountryLabel,
                    iconPainter = painterResource(R.drawable.location_on),
                    showChevron = true,
                    onClick = { showContentCountryDialog = true },
                )
            }

            // 2. CONTENT FILTERS
            BcSettingsGroup(
                header = "Content Filters",
            ) {
                BcToggleRow(
                    title = stringResource(R.string.hide_explicit),
                    iconPainter = painterResource(R.drawable.explicit),
                    checked = hideExplicit,
                    onCheckedChange = onHideExplicitChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Hide video songs",
                    subtitle = "Filter out video versions from search and queues",
                    iconPainter = painterResource(R.drawable.videocam_off),
                    checked = hideVideoSongs,
                    onCheckedChange = onHideVideoSongsChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Hide YouTube Shorts",
                    subtitle = "Exclude Shorts content from search results",
                    iconPainter = painterResource(R.drawable.block),
                    checked = hideYoutubeShorts,
                    onCheckedChange = onHideYoutubeShortsChange,
                )
                BcRowDivider()
                BcToggleRow(
                    title = stringResource(R.string.enable_sponsor_block),
                    subtitle = "Skip non-music segments automatically",
                    iconPainter = painterResource(R.drawable.sponsor_block),
                    checked = sponsorBlockEnabled,
                    onCheckedChange = onSponsorBlockEnabledChange,
                )
            }

            // 3. LYRICS
            BcSettingsGroup(
                header = "Lyrics",
            ) {
                BcSettingsRow(
                    title = "Preferred provider",
                    value = providerLabel(preferredProvider),
                    icon = Icons.Rounded.Lyrics,
                    showChevron = true,
                    onClick = { showLyricsProviderDialog = true },
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Preload queue lyrics",
                    subtitle = "Fetch lyrics ahead for upcoming tracks",
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    checked = preloadQueueLyricsEnabled,
                    onCheckedChange = onPreloadQueueLyricsEnabledChange,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Lyrics romanization",
                    subtitle = "Script romanization & language rules",
                    iconPainter = painterResource(R.drawable.language_korean_latin),
                    showChevron = true,
                    onClick = { navController.navigate("settings/content/romanization") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "AI lyrics translation",
                    subtitle = "Providers, API keys & auto-translation",
                    icon = Icons.Rounded.AutoAwesome,
                    showChevron = true,
                    onClick = { navController.navigate("settings/ai") },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = showCollapsedBarTitle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = stringResource(R.string.content),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (showCollapsedBarTitle) {
                    colorScheme.background.copy(alpha = 0.94f)
                } else {
                    Color.Transparent
                },
                scrolledContainerColor = colorScheme.background.copy(alpha = 0.94f),
            ),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun <T> ContentOptionPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(options) { index, option ->
                        val isSelected = option == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option) }
                                .padding(horizontal = 20.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = labelFor(option),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (index < options.lastIndex) {
                            BcRowDivider(startInset = 20.dp)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            }
        }
    }
}
