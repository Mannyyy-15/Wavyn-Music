package iad1tya.echo.music.ui.screens.onboarding

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import coil3.compose.AsyncImage
import com.echo.innertube.YouTube
import com.echo.innertube.models.ArtistItem
import com.google.firebase.auth.FirebaseUser
import iad1tya.echo.music.R
import iad1tya.echo.music.auth.WavynAuthDialog
import iad1tya.echo.music.auth.WavynFirebaseAuthManager
import iad1tya.echo.music.constants.GuestDisplayNameKey
import iad1tya.echo.music.constants.OnboardingCompletedKey
import iad1tya.echo.music.constants.PreferredArtistIdsKey
import iad1tya.echo.music.constants.PreferredArtistNamesKey
import iad1tya.echo.music.constants.PreferredGenresKey
import iad1tya.echo.music.constants.PreferredLanguagesKey
import iad1tya.echo.music.constants.TermsAcceptedKey
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TOTAL_STEPS = 5

private val BgDark = Color(0xFF0E1117)
private val SurfaceCard = Color(0xFF161B26)
private val SurfaceCardElevated = Color(0xFF1D2433)
private val BorderSubtle = Color(0xFF283145)
private val AccentPrimary = Color(0xFF7C6CFF)
private val AccentSecondary = Color(0xFF22D3EE)
private val AccentGreen = Color(0xFF22C55E)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF9AA4B8)

private val AvailableLanguages = listOf(
    "Hindi",
    "English",
    "Punjabi",
    "Marathi",
    "Tamil",
    "Telugu",
    "Malayalam",
    "Bengali",
    "Korean",
    "Spanish",
)

private data class GenreOption(
    val name: String,
    val startColor: Color,
    val endColor: Color,
)

private val AvailableGenres = listOf(
    GenreOption("Bollywood", Color(0xFFEC4899), Color(0xFFF59E0B)),
    GenreOption("Pop", Color(0xFF8B5CF6), Color(0xFFEC4899)),
    GenreOption("Hip-Hop", Color(0xFFF97316), Color(0xFFEF4444)),
    GenreOption("Lo-Fi", Color(0xFF14B8A6), Color(0xFF3B82F6)),
    GenreOption("Indie", Color(0xFF10B981), Color(0xFF06B6D4)),
    GenreOption("R&B", Color(0xFF6366F1), Color(0xFFA855F7)),
    GenreOption("Rock", Color(0xFFEF4444), Color(0xFF991B1B)),
    GenreOption("EDM", Color(0xFF06B6D4), Color(0xFF3B82F6)),
    GenreOption("Classical", Color(0xFFD97706), Color(0xFF92400E)),
    GenreOption("Acoustic", Color(0xFF84CC16), Color(0xFF15803D)),
    GenreOption("Ghazal", Color(0xFFA855F7), Color(0xFF6D28D9)),
    GenreOption("Devotional", Color(0xFFF59E0B), Color(0xFFEA580C)),
)

private data class ArtistChoice(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
)

private val StarterArtistNames = listOf(
    "Arijit Singh",
    "Anuv Jain",
    "AP Dhillon",
    "Shreya Ghoshal",
    "The Weeknd",
    "Taylor Swift",
    "A.R. Rahman",
    "Pritam",
    "Diljit Dosanjh",
)

private val AvatarGradients = listOf(
    listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    listOf(Color(0xFF0EA5E9), Color(0xFF22D3EE)),
    listOf(Color(0xFFF97316), Color(0xFFFACC15)),
    listOf(Color(0xFF10B981), Color(0xFF06B6D4)),
    listOf(Color(0xFF6366F1), Color(0xFFA855F7)),
    listOf(Color(0xFFEF4444), Color(0xFFF43F5E)),
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseUser by WavynFirebaseAuthManager.currentUser.collectAsState()

    var currentStep by remember { mutableIntStateOf(0) }
    var guestName by remember { mutableStateOf("") }
    var showAuthDialog by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }

    val selectedLanguages = remember { mutableStateListOf<String>() }
    val selectedGenres = remember { mutableStateListOf<String>() }
    val selectedArtistsMap = remember { mutableStateMapOf<String, ArtistChoice>() }

    var termsAccepted by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var legalDialogType by remember { mutableStateOf<LegalDocType?>(null) }

    // Block back navigation from leaking into the main app behind the onboarding overlay
    BackHandler(enabled = true) {
        if (currentStep > 0) {
            currentStep -= 1
        }
    }

    val finishOnboarding: () -> Unit = {
        if (!isSaving) {
            isSaving = true
            scope.launch {
                val chosenArtists = selectedArtistsMap.values.toList()
                context.dataStore.edit { prefs ->
                    prefs[OnboardingCompletedKey] = true
                    prefs[TermsAcceptedKey] = true
                    prefs[GuestDisplayNameKey] = guestName.trim()
                    prefs[PreferredLanguagesKey] = selectedLanguages.joinToString(",")
                    prefs[PreferredGenresKey] = selectedGenres.joinToString(",")
                    prefs[PreferredArtistNamesKey] = chosenArtists.joinToString(",") { it.name }
                    prefs[PreferredArtistIdsKey] = chosenArtists
                        .map { it.id }
                        .filter { !it.startsWith("starter_") }
                        .joinToString(",")
                }
                isSaving = false
                onComplete()
            }
        }
    }

    val glowColorA by animateColorAsState(
        targetValue = when (currentStep) {
            0 -> Color(0xFF6366F1)
            1 -> Color(0xFF3B82F6)
            2 -> Color(0xFFEC4899)
            3 -> Color(0xFF10B981)
            else -> Color(0xFF7C6CFF)
        },
        animationSpec = tween(550),
        label = "glowA",
    )
    val glowColorB by animateColorAsState(
        targetValue = when (currentStep) {
            0 -> Color(0xFF06B6D4)
            1 -> Color(0xFF8B5CF6)
            2 -> Color(0xFFF59E0B)
            3 -> Color(0xFF06B6D4)
            else -> Color(0xFF22D3EE)
        },
        animationSpec = tween(550),
        label = "glowB",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgDark)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        // Subtle mesh-tinted dark gradient backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = BgDark)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColorA.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.14f),
                    radius = size.width * 0.9f,
                ),
                center = Offset(size.width * 0.2f, size.height * 0.14f),
                radius = size.width * 0.9f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColorB.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.78f),
                    radius = size.width * 0.85f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.78f),
                radius = size.width * 0.85f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding(),
        ) {
            // Top bar: Back arrow + sleek segmented progress bar + Skip
            OnboardingTopBar(
                currentStep = currentStep,
                totalSteps = TOTAL_STEPS,
                onBack = { if (currentStep > 0) currentStep -= 1 },
                onSkip = { currentStep = TOTAL_STEPS - 1 },
            )

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideIn = slideInHorizontally(
                        animationSpec = tween(320, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> if (forward) fullWidth / 4 else -fullWidth / 4 },
                    ) + fadeIn(tween(260))
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> if (forward) -fullWidth / 4 else fullWidth / 4 },
                    ) + fadeOut(tween(180))
                    slideIn togetherWith slideOut
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "onboardingStepContent",
            ) { step ->
                when (step) {
                    0 -> WelcomeStep(
                        onGetStarted = { currentStep = 1 },
                        onOpenTerms = { legalDialogType = LegalDocType.TERMS },
                        onOpenPrivacy = { legalDialogType = LegalDocType.PRIVACY },
                    )

                    1 -> AccountStep(
                        firebaseUser = firebaseUser,
                        guestName = guestName,
                        onGuestNameChange = { guestName = it },
                        isGoogleLoading = isGoogleLoading,
                        onGoogleSignIn = {
                            if (!isGoogleLoading) {
                                isGoogleLoading = true
                                scope.launch {
                                    val result = WavynFirebaseAuthManager.signInWithGoogle(context)
                                    isGoogleLoading = false
                                    result.onSuccess { user ->
                                        Toast.makeText(
                                            context,
                                            "Welcome, ${user.displayName ?: user.email ?: "friend"}!",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }.onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Google sign-in canceled",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }
                        },
                        onEmailOrPhone = { showAuthDialog = true },
                        onContinue = { currentStep = 2 },
                    )

                    2 -> TasteStep(
                        selectedLanguages = selectedLanguages,
                        onToggleLanguage = { lang ->
                            if (selectedLanguages.contains(lang)) selectedLanguages.remove(lang)
                            else selectedLanguages.add(lang)
                        },
                        selectedGenres = selectedGenres,
                        onToggleGenre = { genre ->
                            if (selectedGenres.contains(genre)) selectedGenres.remove(genre)
                            else selectedGenres.add(genre)
                        },
                        onContinue = { currentStep = 3 },
                    )

                    3 -> ArtistsStep(
                        selectedArtists = selectedArtistsMap,
                        onToggleArtist = { artist ->
                            val key = artist.id.takeIf { !it.startsWith("starter_") } ?: artist.name.lowercase()
                            val existingByName = selectedArtistsMap.entries.firstOrNull {
                                it.value.name.equals(artist.name, ignoreCase = true)
                            }
                            if (selectedArtistsMap.containsKey(key)) {
                                selectedArtistsMap.remove(key)
                            } else if (existingByName != null) {
                                selectedArtistsMap.remove(existingByName.key)
                            } else {
                                selectedArtistsMap[key] = artist
                            }
                        },
                        onContinue = { currentStep = 4 },
                    )

                    else -> TermsAndReadyStep(
                        termsAccepted = termsAccepted,
                        onTermsAcceptedChange = { termsAccepted = it },
                        onOpenTerms = { legalDialogType = LegalDocType.TERMS },
                        onOpenPrivacy = { legalDialogType = LegalDocType.PRIVACY },
                        isSaving = isSaving,
                        onStartListening = finishOnboarding,
                    )
                }
            }
        }
    }

    if (showAuthDialog) {
        WavynAuthDialog(
            onDismiss = { showAuthDialog = false },
            onSuccess = {
                showAuthDialog = false
                Toast.makeText(context, "Signed in successfully!", Toast.LENGTH_SHORT).show()
            },
        )
    }

    legalDialogType?.let { docType ->
        LegalDocumentDialog(
            docType = docType,
            onDismiss = { legalDialogType = null },
        )
    }
}

@Composable
private fun OnboardingTopBar(
    currentStep: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (currentStep > 0) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        // Sleek segmented progress bar
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(totalSteps) { index ->
                val targetProgress = if (index <= currentStep) 1f else 0f
                val progress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(300, easing = FastOutSlowInEasing),
                    label = "segment_$index",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(listOf(AccentPrimary, AccentSecondary)),
                            ),
                    )
                }
            }
        }

        if (currentStep < totalSteps - 1) {
            TextButton(onClick = onSkip) {
                Text(
                    text = "Skip",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeStep(
    onGetStarted: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // Glowing circular Wavyn badge
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                AccentPrimary.copy(alpha = 0.38f),
                                AccentSecondary.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1E2235), Color(0xFF131724)),
                        ),
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                AccentPrimary.copy(alpha = 0.75f),
                                AccentSecondary.copy(alpha = 0.55f),
                            ),
                        ),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.wavyn_logo_white),
                    contentDescription = "Wavyn Music",
                    modifier = Modifier.size(64.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Your music,\ntuned to you",
            color = TextPrimary,
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 40.sp,
                letterSpacing = (-0.8).sp,
            ),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Ad-free streaming, synced lyrics, offline downloads, and Listen Together — all in one place.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 23.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(26.dp))

        // 3 clean subtle pill highlights
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            HighlightPill(icon = Icons.Rounded.AutoAwesome, label = "Ad-free Audio")
            HighlightPill(icon = Icons.Rounded.Lyrics, label = "Synced Lyrics")
            HighlightPill(icon = Icons.Rounded.Groups, label = "Listen Together")
        }

        Spacer(modifier = Modifier.weight(1.2f))

        PrimaryPillButton(
            text = "Get Started",
            onClick = onGetStarted,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "By continuing, view our ",
                color = TextSecondary.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Terms",
                color = AccentSecondary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onOpenTerms),
            )
            Text(
                text = " & ",
                color = TextSecondary.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Privacy Policy",
                color = AccentSecondary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onOpenPrivacy),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun HighlightPill(
    icon: ImageVector,
    label: String,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentSecondary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = TextPrimary.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun AccountStep(
    firebaseUser: FirebaseUser?,
    guestName: String,
    onGuestNameChange: (String) -> Unit,
    isGoogleLoading: Boolean,
    onGoogleSignIn: () -> Unit,
    onEmailOrPhone: () -> Unit,
    onContinue: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Make it yours",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (firebaseUser != null) {
                    "Your Wavyn account is connected and ready."
                } else {
                    "Sign in to sync your profile, or jump right in as a guest."
                },
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (firebaseUser != null) {
                // Sleek signed-in profile card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SurfaceCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            AccentGreen.copy(alpha = 0.35f),
                            RoundedCornerShape(24.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(AccentPrimary, AccentSecondary)),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initial = (firebaseUser.displayName ?: firebaseUser.email ?: "W")
                                .trim()
                                .firstOrNull()
                                ?.uppercase() ?: "W"
                            Text(
                                text = initial,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            firebaseUser.photoUrl?.let { photoUri ->
                                AsyncImage(
                                    model = photoUri.toString(),
                                    contentDescription = firebaseUser.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: "Wavyn Listener",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = firebaseUser.email?.takeIf { it.isNotBlank() }
                                ?: firebaseUser.phoneNumber?.takeIf { it.isNotBlank() }
                                ?: "Signed in"
                            Text(
                                text = subtitle,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Signed in",
                            tint = AccentGreen,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                // Continue with Google
                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isGoogleLoading,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0E1117),
                        disabledContainerColor = Color.White.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color(0xFF0E1117),
                            strokeWidth = 2.4.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Connecting…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Outlined Email or Phone button
                OutlinedButton(
                    onClick = onEmailOrPhone,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TextPrimary,
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = TextPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Email or Phone",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Subtle divider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = BorderSubtle,
                    )
                    Text(
                        text = "or continue as guest",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = BorderSubtle,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = guestName,
                    onValueChange = onGuestNameChange,
                    placeholder = { Text("Your name", color = TextSecondary) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = TextSecondary,
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SurfaceCard,
                        unfocusedContainerColor = SurfaceCard,
                        focusedBorderColor = AccentPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = AccentSecondary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgDark.copy(alpha = 0.92f))
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            PrimaryPillButton(
                text = "Continue",
                onClick = {
                    focusManager.clearFocus()
                    onContinue()
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteStep(
    selectedLanguages: List<String>,
    onToggleLanguage: (String) -> Unit,
    selectedGenres: List<String>,
    onToggleGenre: (String) -> Unit,
    onContinue: () -> Unit,
) {
    val totalSelected = selectedLanguages.size + selectedGenres.size

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "What do you love?",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick languages and moods so your Home feed starts strong.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Languages",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AvailableLanguages.forEach { language ->
                    val isSelected = selectedLanguages.contains(language)
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) AccentPrimary.copy(alpha = 0.24f) else SurfaceCard,
                        animationSpec = tween(220),
                        label = "langBg_$language",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) AccentPrimary else BorderSubtle,
                        animationSpec = tween(220),
                        label = "langBorder_$language",
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bgColor)
                            .border(1.dp, borderColor, CircleShape)
                            .clickable { onToggleLanguage(language) }
                            .padding(horizontal = 15.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = AccentSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Text(
                            text = language,
                            color = if (isSelected) TextPrimary else TextSecondary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "Genres",
                color = TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))

            val genreRows = remember { AvailableGenres.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                genreRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { genre ->
                            val isSelected = selectedGenres.contains(genre.name)
                            GenreCard(
                                genre = genre,
                                selected = isSelected,
                                onClick = { onToggleGenre(genre.name) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // Sticky bottom CTA bar
        BottomActionBar(
            helperText = if (totalSelected >= 2) {
                "$totalSelected selected · Looking great!"
            } else {
                "Select 2+ to personalize your feed"
            },
            helperAccent = totalSelected >= 2,
            buttonText = "Continue",
            onButtonClick = onContinue,
        )
    }
}

@Composable
private fun GenreCard(
    genre: GenreOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "genreScale_${genre.name}",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
        animationSpec = tween(220),
        label = "genreBorder_${genre.name}",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        genre.startColor.copy(alpha = if (selected) 0.85f else 0.34f),
                        genre.endColor.copy(alpha = if (selected) 0.78f else 0.22f),
                    ),
                ),
            )
            .border(1.2.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = genre.name,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color(0xFF0E1117),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsStep(
    selectedArtists: Map<String, ArtistChoice>,
    onToggleArtist: (ArtistChoice) -> Unit,
    onContinue: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    val starterArtists = remember {
        mutableStateListOf<ArtistChoice>().apply {
            addAll(
                StarterArtistNames.mapIndexed { index, name ->
                    ArtistChoice(id = "starter_$index", name = name, thumbnailUrl = null)
                },
            )
        }
    }
    var searchResults by remember { mutableStateOf<List<ArtistChoice>>(emptyList()) }

    // Enrich curated starter artists with real YouTube Music avatars quickly (with timeout)
    LaunchedEffect(Unit) {
        val enriched = withContext(Dispatchers.IO) {
            withTimeoutOrNull(4500L) {
                StarterArtistNames.mapIndexed { index, name ->
                    async {
                        val hit = YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST)
                            .getOrNull()
                            ?.items
                            ?.filterIsInstance<ArtistItem>()
                            ?.firstOrNull()
                        if (hit != null) {
                            ArtistChoice(
                                id = hit.id,
                                name = hit.title,
                                thumbnailUrl = hit.thumbnail,
                            )
                        } else {
                            ArtistChoice(id = "starter_$index", name = name, thumbnailUrl = null)
                        }
                    }
                }.awaitAll()
            }
        }
        if (enriched != null) {
            starterArtists.clear()
            starterArtists.addAll(enriched)
        }
    }

    // Debounced live artist search
    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(400L)
        val results = withContext(Dispatchers.IO) {
            YouTube.search(trimmed, YouTube.SearchFilter.FILTER_ARTIST)
                .getOrNull()
                ?.items
                ?.filterIsInstance<ArtistItem>()
                ?.map { ArtistChoice(id = it.id, name = it.title, thumbnailUrl = it.thumbnail) }
                ?: emptyList()
        }
        searchResults = results
        isSearching = false
    }

    val displayedArtists = if (searchQuery.isBlank()) starterArtists else searchResults
    val selectedCount = selectedArtists.size

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick your artists",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose artists you like for sharper recommendations.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search artists…", color = TextSecondary) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TextSecondary,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = TextSecondary,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCard,
                    unfocusedContainerColor = SurfaceCard,
                    focusedBorderColor = AccentPrimary,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = AccentSecondary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (isSearching) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentSecondary)
                }
            } else if (displayedArtists.isEmpty() && searchQuery.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No artists found for \"$searchQuery\".",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = displayedArtists,
                        key = { "${it.id}_${it.name}" },
                    ) { artist ->
                        val isSelected = selectedArtists.values.any {
                            it.id == artist.id || it.name.equals(artist.name, ignoreCase = true)
                        }
                        ArtistAvatarCard(
                            artist = artist,
                            selected = isSelected,
                            onClick = { onToggleArtist(artist) },
                        )
                    }
                }
            }
        }

        BottomActionBar(
            helperText = "Selected: $selectedCount · Pick 3+ for best picks",
            helperAccent = selectedCount >= 3,
            buttonText = "Continue",
            onButtonClick = {
                focusManager.clearFocus()
                onContinue()
            },
        )
    }
}

@Composable
private fun ArtistAvatarCard(
    artist: ArtistChoice,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "artistScale_${artist.name}",
    )
    val gradient = remember(artist.name) {
        val index = kotlin.math.abs(artist.name.hashCode()) % AvatarGradients.size
        AvatarGradients[index]
    }
    val initials = remember(artist.name) {
        artist.name
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "♪" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .scale(scale),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Brush.linearGradient(gradient))
                    .then(
                        if (selected) {
                            Modifier.border(2.5.dp, AccentGreen, CircleShape)
                        } else {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (!artist.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artist.thumbnailUrl,
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AccentGreen)
                        .border(2.dp, BgDark, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color(0xFF0E1117),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = artist.name,
            color = if (selected) TextPrimary else TextSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TermsAndReadyStep(
    termsAccepted: Boolean,
    onTermsAcceptedChange: (Boolean) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    isSaving: Boolean,
    onStartListening: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Almost ready",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "A quick summary of how Wavyn works and protects your privacy.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(22.dp))

            LegalSummaryCard(
                icon = Icons.Rounded.Description,
                title = "Terms & Conditions",
                subtitle = "Streaming access via YouTube Music, fair usage, and optional accounts.",
                onClick = onOpenTerms,
            )

            Spacer(modifier = Modifier.height(12.dp))

            LegalSummaryCard(
                icon = Icons.Rounded.PrivacyTip,
                title = "Privacy Policy",
                subtitle = "Optional Firebase profile sync, automatic crash logs, and we never sell personal data.",
                onClick = onOpenPrivacy,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Download Permission note
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(AccentSecondary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = AccentSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Downloads & Notifications",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "On Android 13+, offline tracks are stored safely in app-private storage — no broad storage permission required. Notification permission is only requested when you start a download.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Required Terms checkbox
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (termsAccepted) AccentPrimary.copy(alpha = 0.14f) else SurfaceCard)
                    .border(
                        1.dp,
                        if (termsAccepted) AccentPrimary.copy(alpha = 0.65f) else BorderSubtle,
                        RoundedCornerShape(16.dp),
                    )
                    .clickable { onTermsAcceptedChange(!termsAccepted) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = termsAccepted,
                    onCheckedChange = onTermsAcceptedChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = AccentPrimary,
                        uncheckedColor = TextSecondary,
                        checkmarkColor = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "I agree to the Terms & Conditions and Privacy Policy",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgDark.copy(alpha = 0.92f))
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            PrimaryPillButton(
                text = if (isSaving) "Setting up…" else "Start Listening",
                enabled = termsAccepted && !isSaving,
                isLoading = isSaving,
                onClick = onStartListening,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun LegalSummaryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfaceCardElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AccentPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AccentPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Read more",
                tint = TextSecondary,
            )
        }
    }
}

@Composable
private fun BottomActionBar(
    helperText: String,
    helperAccent: Boolean,
    buttonText: String,
    onButtonClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, BgDark.copy(alpha = 0.96f), BgDark),
                ),
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = helperText,
            color = if (helperAccent) AccentSecondary else TextSecondary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (helperAccent) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(modifier = Modifier.height(10.dp))
        PrimaryPillButton(
            text = buttonText,
            onClick = onButtonClick,
        )
    }
}

@Composable
private fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AccentPrimary,
            contentColor = Color.White,
            disabledContainerColor = SurfaceCardElevated,
            disabledContentColor = TextSecondary.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.2.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
        )
    }
}

private enum class LegalDocType {
    TERMS,
    PRIVACY,
}

@Composable
private fun LegalDocumentDialog(
    docType: LegalDocType,
    onDismiss: () -> Unit,
) {
    val title = when (docType) {
        LegalDocType.TERMS -> "Terms & Conditions"
        LegalDocType.PRIVACY -> "Privacy Policy"
    }
    val body = when (docType) {
        LegalDocType.TERMS -> """
            Welcome to Wavyn Music. By using this app, you agree to the following terms:

            1. Music Streaming
            Wavyn Music plays audio streams, metadata, and artwork sourced directly from YouTube Music and public lyrics providers. All songs, lyrics, and artwork remain the property of their respective copyright holders.

            2. Optional Accounts
            You can enjoy Wavyn Music as a guest or optionally sign in with Google, Email/Password, or Phone OTP via Firebase Authentication to manage your Wavyn profile.

            3. Offline Downloads
            Offline caching and downloads are stored inside app-private storage for your personal listening convenience. Do not redistribute downloaded media.

            4. Responsible Use
            Please do not abuse third-party APIs, attempt to disrupt the Listen Together service, or use the app in violation of local laws.

            5. Availability
            Because playback depends on external streaming services, certain tracks or features may occasionally be unavailable or change over time.
        """.trimIndent()

        LegalDocType.PRIVACY -> """
            Wavyn Music is built to respect your privacy. Here is exactly what data is used:

            1. Local Preferences & Taste Picks
            Your selected languages, genres, favorite artists, guest display name, playback settings, and listening history are stored locally on your device using Android DataStore and Room database.

            2. Optional Firebase Account & Profile
            If you choose to sign in with Google, Email/Password, or Phone OTP, Firebase Authentication manages your session and stores basic profile details (display name, email/phone, avatar URL, and sign-in timestamps) in Cloud Firestore.

            3. Third-Party Streaming Requests
            When you search or stream music, the app sends standard search and playback requests directly to YouTube Music and optional lyrics providers (such as LRCLIB/KuGou).

            4. Crash & Error Diagnostics
            Automatic crash and error logs may be recorded to help diagnose playback bugs and improve app stability.

            5. Zero Data Selling
            Wavyn Music does not sell your personal information to advertisers or data brokers. You can sign out or clear app data at any time.
        """.trimIndent()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = TextSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Close",
                    color = AccentSecondary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}
