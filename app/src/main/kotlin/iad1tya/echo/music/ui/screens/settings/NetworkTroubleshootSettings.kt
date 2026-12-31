package iad1tya.echo.music.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.CloudflareDnsEnabledKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference

private const val CLOUDFLARE_PRIVATE_DNS_HOSTNAME = "1dot1dot1dot1.cloudflare-dns.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkTroubleshootSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val (cloudflareDnsEnabled, onCloudflareDnsEnabledChange) = rememberPreference(
        key = CloudflareDnsEnabledKey,
        defaultValue = true,
    )
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember { derivedStateOf { scrollState.value > 72 } }

    fun openPrivateDnsSettings() {
        val intent = Intent("android.settings.PRIVATE_DNS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }

    fun copyDnsAndOpenSettings() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Cloudflare Private DNS", CLOUDFLARE_PRIVATE_DNS_HOSTNAME),
        )
        Toast.makeText(
            context,
            "DNS hostname copied. Paste it in Private DNS provider hostname.",
            Toast.LENGTH_LONG,
        ).show()
        openPrivateDnsSettings()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                )
                .verticalScroll(scrollState),
        ) {
            Spacer(
                modifier = Modifier
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
                    )
                    .height(2.dp),
            )

            BcPageTitle("Network")

            BcSettingsGroup(
                header = "DNS & Connectivity",
                footer = "Some mobile operators or public Wi-Fi firewalls block music streams. Cloudflare DNS (1.1.1.1) resolves YouTube Music cleanly.",
                topSpacing = 8.dp,
            ) {
                BcToggleRow(
                    title = "Cloudflare DNS in app",
                    subtitle = "Use 1.1.1.1 / 1.0.0.1 for faster domain lookups",
                    icon = Icons.Rounded.Dns,
                    checked = cloudflareDnsEnabled,
                    onCheckedChange = onCloudflareDnsEnabledChange,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Apply Private DNS",
                    subtitle = CLOUDFLARE_PRIVATE_DNS_HOSTNAME,
                    icon = Icons.Rounded.Wifi,
                    onClick = ::copyDnsAndOpenSettings,
                    showChevron = true,
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Open network settings",
                    subtitle = "Open Android wireless & DNS settings",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = ::openPrivateDnsSettings,
                    showChevron = true,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }

        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = showCollapsedBarTitle,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Text(
                        text = "Network",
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
                    Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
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
