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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.CloudflareDnsEnabledKey
import iad1tya.echo.music.constants.ProxyEnabledKey
import iad1tya.echo.music.constants.ProxyFailClosedKey
import iad1tya.echo.music.constants.ProxyTypeKey
import iad1tya.echo.music.constants.ProxyUrlKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.ProxyConfig
import iad1tya.echo.music.utils.ProxyKind
import iad1tya.echo.music.utils.ProxyRouter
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
    val (proxyEnabled, onProxyEnabledChange) = rememberPreference(
        key = ProxyEnabledKey,
        defaultValue = false,
    )
    val (proxyType, onProxyTypeChange) = rememberPreference(
        key = ProxyTypeKey,
        defaultValue = ProxyKind.HTTP.name,
    )
    val (proxyUrl, onProxyUrlChange) = rememberPreference(
        key = ProxyUrlKey,
        defaultValue = "",
    )
    val (proxyFailClosed, onProxyFailClosedChange) = rememberPreference(
        key = ProxyFailClosedKey,
        defaultValue = false,
    )
    var showProxyTypeDialog by rememberSaveable { mutableStateOf(false) }
    var showProxyUrlDialog by rememberSaveable { mutableStateOf(false) }
    var enableProxyOnSave by rememberSaveable { mutableStateOf(false) }

    val selectedProxyKind = remember(proxyType) {
        if (proxyType.equals(ProxyKind.SOCKS.name, ignoreCase = true)) {
            ProxyKind.SOCKS
        } else {
            ProxyKind.HTTP
        }
    }

    fun applyProxyLive(
        enabled: Boolean,
        typeName: String,
        rawUrl: String,
        failClosed: Boolean,
    ) {
        val settings = ProxyConfig.parse(
            enabled = enabled,
            typeName = typeName,
            rawUrl = rawUrl,
            failClosed = failClosed,
        )
        ProxyRouter.apply(settings)
    }

    if (showProxyTypeDialog) {
        ProxyTypePickerDialog(
            selected = selectedProxyKind,
            onSelect = { kind ->
                onProxyTypeChange(kind.name)
                applyProxyLive(
                    enabled = proxyEnabled,
                    typeName = kind.name,
                    rawUrl = proxyUrl,
                    failClosed = proxyFailClosed,
                )
                Toast.makeText(context, "Proxy type set to ${kind.name}", Toast.LENGTH_SHORT).show()
                showProxyTypeDialog = false
            },
            onDismiss = { showProxyTypeDialog = false },
        )
    }

    if (showProxyUrlDialog) {
        ProxyUrlEditorDialog(
            initialKind = selectedProxyKind,
            initialUrl = proxyUrl,
            failClosed = proxyFailClosed,
            onSave = { kind, url ->
                val trimmedUrl = url.trim()
                val shouldEnable = proxyEnabled || enableProxyOnSave
                onProxyTypeChange(kind.name)
                onProxyUrlChange(trimmedUrl)
                if (shouldEnable != proxyEnabled) {
                    onProxyEnabledChange(shouldEnable)
                }
                applyProxyLive(
                    enabled = shouldEnable,
                    typeName = kind.name,
                    rawUrl = trimmedUrl,
                    failClosed = proxyFailClosed,
                )
                Toast.makeText(context, "Proxy settings applied", Toast.LENGTH_SHORT).show()
                enableProxyOnSave = false
                showProxyUrlDialog = false
            },
            onClear = {
                onProxyUrlChange("")
                onProxyEnabledChange(false)
                applyProxyLive(
                    enabled = false,
                    typeName = selectedProxyKind.name,
                    rawUrl = "",
                    failClosed = proxyFailClosed,
                )
                Toast.makeText(context, "Proxy cleared", Toast.LENGTH_SHORT).show()
                enableProxyOnSave = false
                showProxyUrlDialog = false
            },
            onDismiss = {
                enableProxyOnSave = false
                showProxyUrlDialog = false
            },
        )
    }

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

            BcSettingsGroup(
                header = "Proxy",
                footer = "Applies immediately to app HTTP traffic without restarting. When Fail-Closed is enabled, requests fail instead of falling back to a direct connection if the proxy is unreachable.",
            ) {
                BcToggleRow(
                    title = "Enable proxy",
                    subtitle = if (proxyEnabled && proxyUrl.isNotBlank()) {
                        "Routing via ${selectedProxyKind.name}"
                    } else {
                        "Route app traffic through a custom proxy"
                    },
                    iconPainter = painterResource(R.drawable.wifi_proxy),
                    checked = proxyEnabled,
                    onCheckedChange = { shouldEnable ->
                        if (shouldEnable) {
                            val candidate = ProxyConfig.parse(
                                enabled = true,
                                typeName = selectedProxyKind.name,
                                rawUrl = proxyUrl,
                                failClosed = proxyFailClosed,
                            )
                            val error = ProxyConfig.validate(candidate)
                            if (error != null) {
                                Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                                enableProxyOnSave = true
                                showProxyUrlDialog = true
                                return@BcToggleRow
                            }
                        }
                        onProxyEnabledChange(shouldEnable)
                        applyProxyLive(
                            enabled = shouldEnable,
                            typeName = selectedProxyKind.name,
                            rawUrl = proxyUrl,
                            failClosed = proxyFailClosed,
                        )
                        Toast.makeText(
                            context,
                            if (shouldEnable) "Proxy enabled" else "Proxy disabled",
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Proxy type",
                    value = selectedProxyKind.name,
                    icon = Icons.Rounded.Router,
                    showChevron = true,
                    onClick = { showProxyTypeDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Proxy address",
                    subtitle = proxyUrl.ifBlank { "Not configured (e.g. 127.0.0.1:8080)" },
                    icon = Icons.Rounded.Edit,
                    showChevron = true,
                    onClick = {
                        enableProxyOnSave = false
                        showProxyUrlDialog = true
                    },
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Fail-Closed",
                    subtitle = "Block direct fallback if proxy is unreachable",
                    icon = Icons.Rounded.Shield,
                    checked = proxyFailClosed,
                    onCheckedChange = { enabled ->
                        onProxyFailClosedChange(enabled)
                        applyProxyLive(
                            enabled = proxyEnabled,
                            typeName = selectedProxyKind.name,
                            rawUrl = proxyUrl,
                            failClosed = enabled,
                        )
                    },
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

@Composable
private fun ProxyTypePickerDialog(
    selected: ProxyKind,
    onSelect: (ProxyKind) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember { listOf(ProxyKind.HTTP, ProxyKind.SOCKS) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                    text = "Proxy type",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
                options.forEachIndexed { index, kind ->
                    val isSelected = kind == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(kind) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = kind.name,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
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

@Composable
private fun ProxyUrlEditorDialog(
    initialKind: ProxyKind,
    initialUrl: String,
    failClosed: Boolean,
    onSave: (ProxyKind, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draftKind by rememberSaveable { mutableStateOf(initialKind) }
    var draftUrl by rememberSaveable { mutableStateOf(initialUrl) }
    val draftSettings = remember(draftKind, draftUrl, failClosed) {
        ProxyConfig.parse(
            enabled = true,
            typeName = draftKind.name,
            rawUrl = draftUrl.trim(),
            failClosed = failClosed,
        )
    }
    val validationError = remember(draftSettings) {
        ProxyConfig.validate(draftSettings)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(
                    text = "Proxy address",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter a host:port endpoint or full proxy URL.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = draftKind == ProxyKind.HTTP,
                        onClick = { draftKind = ProxyKind.HTTP },
                        label = { Text(ProxyKind.HTTP.name) },
                    )
                    FilterChip(
                        selected = draftKind == ProxyKind.SOCKS,
                        onClick = { draftKind = ProxyKind.SOCKS },
                        label = { Text(ProxyKind.SOCKS.name) },
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it },
                    label = { Text("Proxy URL or host:port") },
                    placeholder = { Text("127.0.0.1:8080") },
                    isError = draftUrl.isNotBlank() && validationError != null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (draftUrl.isBlank()) {
                    Text(
                        text = "Example: 127.0.0.1:8080 or http://proxy.example.com:8080",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (validationError != null) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = "Valid ${draftKind.name} proxy endpoint",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (initialUrl.isNotBlank()) {
                        TextButton(onClick = onClear) {
                            Text("Clear")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        enabled = validationError == null,
                        onClick = { onSave(draftKind, draftUrl) },
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
