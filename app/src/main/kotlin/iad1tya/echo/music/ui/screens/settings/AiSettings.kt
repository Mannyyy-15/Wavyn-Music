package iad1tya.echo.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import iad1tya.echo.music.LocalPlayerAwareWindowInsets
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.AiProviderKey
import iad1tya.echo.music.constants.AutoTranslateLyricsKey
import iad1tya.echo.music.constants.AutoTranslateLyricsMismatchKey
import iad1tya.echo.music.constants.LanguageCodeToName
import iad1tya.echo.music.constants.OpenRouterApiKey
import iad1tya.echo.music.constants.OpenRouterBaseUrlKey
import iad1tya.echo.music.constants.OpenRouterModelKey
import iad1tya.echo.music.constants.TranslateLanguageKey
import iad1tya.echo.music.constants.TranslateModeKey
import iad1tya.echo.music.ui.component.IconButton
import iad1tya.echo.music.ui.component.ListDialog
import iad1tya.echo.music.ui.component.TextFieldDialog
import iad1tya.echo.music.ui.utils.backToMain
import iad1tya.echo.music.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    var aiProvider by rememberPreference(AiProviderKey, "OpenRouter")
    var openRouterApiKey by rememberPreference(OpenRouterApiKey, "")
    var openRouterBaseUrl by rememberPreference(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
    var openRouterModel by rememberPreference(OpenRouterModelKey, "mistralai/mistral-small-3.1-24b-instruct:free")
    var autoTranslateLyrics by rememberPreference(AutoTranslateLyricsKey, false)
    var autoTranslateLyricsMismatch by rememberPreference(AutoTranslateLyricsMismatchKey, false)
    var translateLanguage by rememberPreference(TranslateLanguageKey, "en")
    var translateMode by rememberPreference(TranslateModeKey, "Literal")

    val colorScheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    val aiProviders = mapOf(
        "Google Translate" to "",   // on-device ML Kit — no API key needed
        "OpenRouter" to "https://openrouter.ai/api/v1/chat/completions",
        "ChatGPT" to "https://api.openai.com/v1/chat/completions",
        "Perplexity" to "https://api.perplexity.ai/chat/completions",
        "Claude" to "https://api.anthropic.com/v1/messages",
        "Gemini" to "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        "Grok" to "https://api.x.ai/v1/chat/completions",
        "Custom" to "",
    )

    var showProviderDialog by remember { mutableStateOf(false) }
    var showBaseUrlDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showTranslateModeDialog by remember { mutableStateOf(false) }
    var showTargetLanguageDialog by remember { mutableStateOf(false) }

    if (showProviderDialog) {
        BcOptionPickerDialog(
            values = aiProviders.keys.toList(),
            selectedValue = aiProvider,
            labelFor = { it },
            onSelect = { selected ->
                aiProvider = selected
                if (selected != "Custom" && selected != "Google Translate") {
                    openRouterBaseUrl = aiProviders[selected] ?: ""
                } else if (selected == "Custom") {
                    openRouterBaseUrl = ""
                }
                if (selected == "OpenRouter") {
                    openRouterModel = "mistralai/mistral-small-3.1-24b-instruct:free"
                } else if (selected != "Google Translate") {
                    openRouterModel = ""
                }
                showProviderDialog = false
            },
            onDismiss = { showProviderDialog = false },
        )
    }

    if (showBaseUrlDialog) {
        TextFieldDialog(
            title = { Text("Base URL") },
            initialTextFieldValue = TextFieldValue(
                text = openRouterBaseUrl,
                selection = TextRange(openRouterBaseUrl.length),
            ),
            isInputValid = { true },
            onDone = { openRouterBaseUrl = it },
            onDismiss = { showBaseUrlDialog = false },
        )
    }

    if (showApiKeyDialog) {
        TextFieldDialog(
            title = { Text("API Key") },
            initialTextFieldValue = TextFieldValue(
                text = openRouterApiKey,
                selection = TextRange(openRouterApiKey.length),
            ),
            isInputValid = { true },
            onDone = { openRouterApiKey = it },
            onDismiss = { showApiKeyDialog = false },
        )
    }

    if (showModelDialog) {
        TextFieldDialog(
            title = { Text("Model") },
            initialTextFieldValue = TextFieldValue(
                text = openRouterModel,
                selection = TextRange(openRouterModel.length),
            ),
            isInputValid = { true },
            onDone = { openRouterModel = it },
            onDismiss = { showModelDialog = false },
        )
    }

    if (showTranslateModeDialog) {
        BcOptionPickerDialog(
            values = listOf("Literal", "Transcribed"),
            selectedValue = translateMode,
            labelFor = {
                when (it) {
                    "Literal" -> "Original + Translation"
                    "Transcribed" -> "Original + Transcribed"
                    else -> it
                }
            },
            onSelect = {
                translateMode = it
                showTranslateModeDialog = false
            },
            onDismiss = { showTranslateModeDialog = false },
        )
    }

    if (showTargetLanguageDialog) {
        val sortedCodes = remember { LanguageCodeToName.keys.sortedBy { LanguageCodeToName[it] } }
        BcOptionPickerDialog(
            values = sortedCodes,
            selectedValue = translateLanguage,
            labelFor = { LanguageCodeToName[it] ?: it },
            onSelect = {
                translateLanguage = it
                showTargetLanguageDialog = false
            },
            onDismiss = { showTargetLanguageDialog = false },
        )
    }

    val scrollState = rememberScrollState()
    val showCollapsedBarTitle by remember {
        derivedStateOf { scrollState.value > 72 }
    }

    val translateModeLabel = when (translateMode) {
        "Literal" -> "Original + Translation"
        "Transcribed" -> "Original + Transcribed"
        else -> translateMode
    }

    val apiKeyPreview = if (openRouterApiKey.isBlank()) {
        "Not set"
    } else {
        "Configured"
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

            BcPageTitle("AI Settings")

            // Setup guide / on-device info group
            if (aiProvider == "Google Translate") {
                BcSettingsGroup(
                    header = "On-device translation",
                    topSpacing = 6.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 14.dp),
                    ) {
                        Text(
                            text = "This feature uses Android's built-in ML Kit for translation. No API key or internet connection is required after the first use. However, translations may not always be completely accurate. In some cases, the meaning, context, or slang in a message may not be translated correctly.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "• Auto-detects source language.\n" +
                                "• Translation models (~30 MB each) are downloaded once and cached on-device.\n" +
                                "• Supports ~59 languages.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                BcSettingsGroup(
                    header = "Setup guide",
                    topSpacing = 6.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = BitChordSettingsTokens.RowInset, vertical = 14.dp),
                    ) {
                        val annotatedString = buildAnnotatedString {
                            append("1. Select your Provider (e.g., OpenRouter, ChatGPT) or 'Custom'.\n")
                            append("2. Enter your API Key.\n")
                            append("3. If 'Custom', enter the Base URL provided by your service.\n\n")
                            append("Need an API Key? Try ")
                            pushStringAnnotation(tag = "URL", annotation = "https://openrouter.ai")
                            withStyle(
                                style = SpanStyle(
                                    color = colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = TextDecoration.Underline,
                                )
                            ) {
                                append("OpenRouter.ai")
                            }
                            pop()
                            append(" for access to many models.")
                        }

                        @Suppress("DEPRECATION")
                        ClickableText(
                            text = annotatedString,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = colorScheme.onSurface,
                            ),
                            onClick = { offset ->
                                annotatedString.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                    .firstOrNull()?.let { annotation ->
                                        uriHandler.openUri(annotation.item)
                                    }
                            },
                        )
                    }
                }
            }

            // Provider & credentials group
            BcSettingsGroup(header = "Provider") {
                BcSettingsRow(
                    title = "Provider",
                    value = aiProvider,
                    iconPainter = painterResource(R.drawable.explore_outlined),
                    showChevron = true,
                    onClick = { showProviderDialog = true },
                )

                if (aiProvider != "Google Translate") {
                    if (aiProvider == "Custom") {
                        BcRowDivider()
                        BcSettingsRow(
                            title = "Base URL",
                            subtitle = openRouterBaseUrl.ifBlank { "Not set" },
                            iconPainter = painterResource(R.drawable.link),
                            showChevron = true,
                            onClick = { showBaseUrlDialog = true },
                        )
                    }

                    BcRowDivider()
                    BcSettingsRow(
                        title = "API Key",
                        value = apiKeyPreview,
                        iconPainter = painterResource(R.drawable.key),
                        showChevron = true,
                        onClick = { showApiKeyDialog = true },
                    )

                    BcRowDivider()
                    BcSettingsRow(
                        title = "Model",
                        subtitle = openRouterModel.ifBlank { "Not set" },
                        iconPainter = painterResource(R.drawable.discover_tune),
                        showChevron = true,
                        onClick = { showModelDialog = true },
                    )
                }
            }

            // Translation behavior group
            BcSettingsGroup(header = "Lyrics translation") {
                BcToggleRow(
                    title = "Auto translate all songs",
                    checked = autoTranslateLyrics,
                    onCheckedChange = { autoTranslateLyrics = it },
                    icon = Icons.Rounded.Translate,
                )
                BcRowDivider()
                BcToggleRow(
                    title = "Translate only on language mismatch",
                    subtitle = "Skip translation if lyrics identify as your system language",
                    icon = Icons.Rounded.AutoAwesome,
                    checked = autoTranslateLyricsMismatch,
                    onCheckedChange = { autoTranslateLyricsMismatch = it },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Translation mode",
                    value = translateModeLabel,
                    icon = Icons.Rounded.Subtitles,
                    showChevron = true,
                    onClick = { showTranslateModeDialog = true },
                )
                BcRowDivider()
                BcSettingsRow(
                    title = "Target language",
                    value = LanguageCodeToName[translateLanguage] ?: translateLanguage,
                    icon = Icons.Rounded.Language,
                    showChevron = true,
                    onClick = { showTargetLanguageDialog = true },
                )
            }

            Spacer(Modifier.height(28.dp))
        }

        TopAppBar(
            title = {
                if (showCollapsedBarTitle) {
                    Text(
                        text = "AI Settings",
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
                        painter = painterResource(R.drawable.arrow_back),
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

@Composable
private fun <T> BcOptionPickerDialog(
    values: List<T>,
    selectedValue: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    ListDialog(onDismiss = onDismiss) {
        items(values) { value ->
            val isSelected = value == selectedValue
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(value) }
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(
                    text = labelFor(value),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
