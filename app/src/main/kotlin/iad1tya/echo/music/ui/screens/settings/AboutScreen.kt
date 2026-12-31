package iad1tya.echo.music.ui.screens.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val uriHandler = LocalUriHandler.current
    val colorScheme = MaterialTheme.colorScheme

    var logoAnimated by remember { mutableStateOf(false) }
    val logoScale by animateFloatAsState(
        targetValue = if (logoAnimated) 1f else 0.85f,
        animationSpec = tween(durationMillis = 350),
        label = "logoScale",
    )

    LaunchedEffect(Unit) {
        logoAnimated = true
    }

    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember {
        derivedStateOf { scrollState.value > 72 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)
                    )
                    .height(2.dp),
            )

            BcPageTitle(stringResource(R.string.about))

            // Hero branding block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.wavyn_logo),
                    contentDescription = "Wavyn Music logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .scale(logoScale)
                        .clip(RoundedCornerShape(24.dp)),
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Wavyn Music",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = colorScheme.onBackground,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Developed by Manthan Sawant",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Open-source • Ad-free • Privacy-focused",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            // Connect With Us
            BcSettingsGroup(
                header = "Connect with us",
                topSpacing = 12.dp,
            ) {
                BcSettingsRow(
                    title = "GitHub",
                    subtitle = "Mannyyy-15/Wavyn-Music",
                    icon = Icons.Rounded.Code,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://github.com/Mannyyy-15/Wavyn-Music") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Discord",
                    subtitle = "Join our community",
                    icon = Icons.Rounded.Group,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://discord.gg/EcfV3AxH5c") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Telegram",
                    subtitle = "Follow for updates",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://t.me/WavynMusicApp") },
                )
            }

            // Support Development
            BcSettingsGroup(header = "Support development") {
                BcSettingsRow(
                    title = "Star on GitHub",
                    subtitle = "Support the open-source repository",
                    icon = Icons.Rounded.Star,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://github.com/Mannyyy-15/Wavyn-Music") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Report an Issue",
                    subtitle = "Share bugs or feature ideas on GitHub",
                    icon = Icons.Rounded.BugReport,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://github.com/Mannyyy-15/Wavyn-Music/issues") },
                )
            }

            // Information & Legal
            BcSettingsGroup(header = "Information") {
                BcSettingsRow(
                    title = "Contact",
                    subtitle = "hello@Wavynmusic.fun",
                    icon = Icons.Rounded.Mail,
                    showChevron = true,
                    onClick = { uriHandler.openUri("mailto:hello@Wavynmusic.fun") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Privacy Policy",
                    subtitle = "How we handle your data",
                    icon = Icons.Rounded.Lock,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://Wavynmusic.fun/p/privacy-policy") },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Terms & Conditions",
                    subtitle = "Terms of service",
                    icon = Icons.Rounded.Info,
                    showChevron = true,
                    onClick = { uriHandler.openUri("https://Wavynmusic.fun/p/toc") },
                )
            }

            Spacer(Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(colorScheme.surfaceVariant)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Wavyn Music",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colorScheme.onSurface,
                )
                Text(
                    text = "Built by Manthan Sawant",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                if (showCollapsedBarTitle) {
                    Text(
                        text = stringResource(R.string.about),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colorScheme.onBackground,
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
                    colorScheme.surface.copy(alpha = 0.96f)
                } else {
                    colorScheme.background
                },
                scrolledContainerColor = colorScheme.surface.copy(alpha = 0.96f),
                titleContentColor = colorScheme.onBackground,
            ),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
