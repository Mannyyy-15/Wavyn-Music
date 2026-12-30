package iad1tya.echo.music.ui.screens.onboarding

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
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
import androidx.compose.ui.draw.drawBehind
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

// Calm, editorial OLED-dark palette
private val OledBlack = Color(0xFF080A0F)
private val GlassFill = Color.White.copy(alpha = 0.055f)
private val GlassFillStrong = Color.White.copy(alpha = 0.09f)
private val HairlineBorder = Color.White.copy(alpha = 0.11f)
private val HairlineBorderStrong = Color.White.copy(alpha = 0.24f)
private val SolidWhite = Color(0xFFF6F7FA)
private val InkDark = Color(0xFF090B10)
private val MutedText = Color(0xFF8C94A8)
private val SubtleAccent = Color(0xFF7B93FF)
private val ConnectedGreen = Color(0xFF34D399)
private val DialogSurface = Color(0xFF12151E)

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
    val tint: Color,
)

// Muted refined tints — used only as soft corner sheens on dark frosted cards
private val AvailableGenres = listOf(
    GenreOption("Bollywood", Color(0xFFE06C9F)),
    GenreOption("Pop", Color(0xFF8E7CFF)),
    GenreOption("Hip-Hop", Color(0xFFE08B55)),
    GenreOption("Lo-Fi", Color(0xFF56B4B8)),
    GenreOption("Indie", Color(0xFF5CC99B)),
    GenreOption("R&B", Color(0xFF7D85E6)),
    GenreOption("Rock", Color(0xFFD66A6A)),
    GenreOption("EDM", Color(0xFF54A8E0)),
    GenreOption("Classical", Color(0xFFD4A657)),
    GenreOption("Acoustic", Color(0xFF8DBA6B)),
    GenreOption("Ghazal", Color(0xFFA97CD6)),
    GenreOption("Devotional", Color(0xFFD89A5B)),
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

private val SubtleAvatarTones = listOf(
    Color(0xFF2B2D42),
    Color(0xFF263344),
    Color(0xFF332A3C),
    Color(0xFF253533),
    Color(0xFF382F29),
    Color(0xFF2B2938),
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

    // Gentle ambient breathing aura (read only inside Canvas draw lambda — zero recomposition)
    val auraColor by animateColorAsState(
        targetValue = when (currentStep) {
            0 -> Color(0xFF4F6BFF)
            1 -> Color(0xFF5D78E8)
            2 -> Color(0xFF8B6CE8)
            3 -> Color(0xFF3E9E8C)
            else -> Color(0xFF5C6CE0)
        },
        animationSpec = tween(700),
        label = "auraColor",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "onboardingAura")
    val auraBreath = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auraBreath",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val drift = auraBreath.value
            val primaryCenter = Offset(
                x = size.width * (0.28f + 0.14f * drift),
                y = size.height * (0.10f + 0.04f * drift),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = 0.14f + 0.05f * drift),
                        Color.Transparent,
                    ),
                    center = primaryCenter,
                    radius = size.width * 0.95f,
                ),
                center = primaryCenter,
                radius = size.width * 0.95f,
            )
            val secondaryCenter = Offset(
                x = size.width * (0.85f - 0.10f * drift),
                y = size.height * (0.88f - 0.05f * drift),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF30406E).copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = secondaryCenter,
                    radius = size.width * 0.85f,
                ),
                center = secondaryCenter,
                radius = size.width * 0.85f,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding(),
        ) {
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
                        animationSpec = tween(300, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> if (forward) fullWidth / 5 else -fullWidth / 5 },
                    ) + fadeIn(tween(240))
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> if (forward) -fullWidth / 5 else fullWidth / 5 },
                    ) + fadeOut(tween(160))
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
                    tint = SolidWhite.copy(alpha = 0.9f),
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        // Ultra-thin 2.dp hairline progress bar
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(totalSteps) { index ->
                val fill by animateFloatAsState(
                    targetValue = if (index <= currentStep) 1f else 0f,
                    animationSpec = tween(320, easing = FastOutSlowInEasing),
                    label = "seg_$index",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fill)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(SolidWhite),
                    )
                }
            }
        }

        if (currentStep < totalSteps - 1) {
            TextButton(onClick = onSkip) {
                Text(
                    text = "Skip",
                    color = MutedText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
private fun WelcomeStep(
    onGetStarted: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(1.1f))

        // Sculptural dark frosted logo mark
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.03f),
                        ),
                    ),
                )
                .border(0.5.dp, HairlineBorderStrong, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.wavyn_logo_white),
                contentDescription = "Wavyn Music",
                modifier = Modifier.size(54.dp),
                contentScale = ContentScale.Fit,
            )
        }

        Spacer(modifier = Modifier.height(34.dp))

        Text(
            text = "Music, tuned\nto you.",
            color = SolidWhite,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 42.sp,
                letterSpacing = (-1.1).sp,
            ),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Ad-free streaming, synced lyrics, offline downloads, and Listen Together — effortlessly in one app.",
            color = MutedText,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        )

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "Ad-free  ·  Synced lyrics  ·  Party sync",
            color = SolidWhite.copy(alpha = 0.55f),
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 0.4.sp,
            ),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.weight(1.3f))

        PrimaryWhitePillButton(
            text = "Get started",
            onClick = onGetStarted,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "By continuing, view our ",
                color = MutedText.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Terms",
                color = SolidWhite.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpenTerms),
            )
            Text(
                text = " & ",
                color = MutedText.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Privacy",
                color = SolidWhite.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpenPrivacy),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Make it yours",
                color = SolidWhite,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (firebaseUser != null) {
                    "Your Wavyn account is connected and ready."
                } else {
                    "Sign in to sync your profile, or continue seamlessly as a guest."
                },
                color = MutedText,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
            )

            Spacer(modifier = Modifier.height(32.dp))

            if (firebaseUser != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GlassFill,
                    border = BorderStroke(0.5.dp, ConnectedGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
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
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(GlassFillStrong),
                            contentAlignment = Alignment.Center,
                        ) {
                            val initial = (firebaseUser.displayName ?: firebaseUser.email ?: "W")
                                .trim()
                                .firstOrNull()
                                ?.uppercase() ?: "W"
                            Text(
                                text = initial,
                                color = SolidWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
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
                                color = SolidWhite,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = firebaseUser.email?.takeIf { it.isNotBlank() }
                                ?: firebaseUser.phoneNumber?.takeIf { it.isNotBlank() }
                                ?: "Signed in"
                            Text(
                                text = subtitle,
                                color = MutedText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Signed in",
                            tint = ConnectedGreen,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else {
                // Google Sign-In
                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isGoogleLoading,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolidWhite,
                        contentColor = InkDark,
                        disabledContainerColor = SolidWhite.copy(alpha = 0.55f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = InkDark,
                            strokeWidth = 2.2.dp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Connecting…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onEmailOrPhone,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GlassFill,
                        contentColor = SolidWhite,
                    ),
                    border = BorderStroke(0.5.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = SolidWhite.copy(alpha = 0.9f),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Email or Phone",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = HairlineBorder,
                        thickness = 0.5.dp,
                    )
                    Text(
                        text = "OR CONTINUE AS GUEST",
                        color = MutedText.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = HairlineBorder,
                        thickness = 0.5.dp,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = guestName,
                    onValueChange = onGuestNameChange,
                    placeholder = { Text("Your name (optional)", color = MutedText) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MutedText,
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = GlassFillStrong,
                        unfocusedContainerColor = GlassFill,
                        focusedBorderColor = HairlineBorderStrong,
                        unfocusedBorderColor = HairlineBorder,
                        focusedTextColor = SolidWhite,
                        unfocusedTextColor = SolidWhite,
                        cursorColor = SolidWhite,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        BottomActionBar(
            helperText = if (firebaseUser != null) "Synced with Firebase" else "You can sign in anytime in Settings",
            helperHighlight = firebaseUser != null,
            buttonText = "Continue",
            onButtonClick = {
                focusManager.clearFocus()
                onContinue()
            },
        )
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
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "What do you love?",
                color = SolidWhite,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick languages and moods so your Home feed starts personalized.",
                color = MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "LANGUAGES",
                color = MutedText,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.0.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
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
                        targetValue = if (isSelected) SolidWhite else GlassFill,
                        animationSpec = tween(180),
                        label = "langBg_$language",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) SolidWhite else HairlineBorder,
                        animationSpec = tween(180),
                        label = "langBorder_$language",
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bgColor)
                            .border(0.5.dp, borderColor, CircleShape)
                            .clickable { onToggleLanguage(language) }
                            .padding(horizontal = 15.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = InkDark,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = language,
                            color = if (isSelected) InkDark else SolidWhite.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "GENRES",
                color = MutedText,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.0.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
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

            Spacer(modifier = Modifier.height(24.dp))
        }

        BottomActionBar(
            helperText = if (totalSelected >= 2) {
                "$totalSelected selected"
            } else {
                "Select 2 or more for better picks"
            },
            helperHighlight = totalSelected >= 2,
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
        targetValue = if (selected) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "genreScale_${genre.name}",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) genre.tint.copy(alpha = 0.22f) else GlassFill,
        animationSpec = tween(200),
        label = "genreBg_${genre.name}",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) SolidWhite.copy(alpha = 0.72f) else HairlineBorder,
        animationSpec = tween(200),
        label = "genreBorder_${genre.name}",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .drawBehind {
                // Soft editorial color sheen in the bottom-right corner
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            genre.tint.copy(alpha = if (selected) 0.34f else 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.92f),
                        radius = size.width * 0.65f,
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.92f),
                    radius = size.width * 0.65f,
                )
            }
            .border(if (selected) 1.dp else 0.5.dp, borderColor, RoundedCornerShape(16.dp))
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
                color = SolidWhite,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SolidWhite),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = InkDark,
                        modifier = Modifier.size(13.dp),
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

    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(380L)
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
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Pick your artists",
                color = SolidWhite,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose a few favorites to sharpen your recommendations.",
                color = MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search artists", color = MutedText) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MutedText,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = MutedText,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassFillStrong,
                    unfocusedContainerColor = GlassFill,
                    focusedBorderColor = HairlineBorderStrong,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = SolidWhite,
                    unfocusedTextColor = SolidWhite,
                    cursorColor = SolidWhite,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (isSearching) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = SolidWhite.copy(alpha = 0.85f),
                        strokeWidth = 2.dp,
                    )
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
                        color = MutedText,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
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
            helperText = if (selectedCount >= 3) {
                "$selectedCount artists selected"
            } else {
                "Selected: $selectedCount · Pick 3+ for best picks"
            },
            helperHighlight = selectedCount >= 3,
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
        targetValue = if (selected) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "artistScale_${artist.name}",
    )
    val tone = remember(artist.name) {
        val index = kotlin.math.abs(artist.name.hashCode()) % SubtleAvatarTones.size
        SubtleAvatarTones[index]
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
                    .background(tone)
                    .border(
                        width = if (selected) 2.dp else 0.5.dp,
                        color = if (selected) SolidWhite else HairlineBorder,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = SolidWhite.copy(alpha = 0.85f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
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
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(SolidWhite)
                        .border(2.dp, OledBlack, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = InkDark,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = artist.name,
            color = if (selected) SolidWhite else MutedText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "You're all set",
                color = SolidWhite,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Review how Wavyn handles playback, storage, and your privacy.",
                color = MutedText,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(26.dp))

            LegalSummaryCard(
                icon = Icons.Rounded.Description,
                title = "Terms & Conditions",
                subtitle = "Streaming via YouTube Music, fair usage, and optional accounts.",
                onClick = onOpenTerms,
            )

            Spacer(modifier = Modifier.height(10.dp))

            LegalSummaryCard(
                icon = Icons.Rounded.PrivacyTip,
                title = "Privacy Policy",
                subtitle = "Optional Firebase sync, diagnostic logs, and zero data selling.",
                onClick = onOpenPrivacy,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = GlassFill,
                border = BorderStroke(0.5.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(GlassFillStrong),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = SolidWhite.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Downloads & Notifications",
                            color = SolidWhite,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Offline tracks stay in app-private storage on Android 13+. No broad storage permission is needed.",
                            color = MutedText,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (termsAccepted) GlassFillStrong else GlassFill)
                    .border(
                        0.5.dp,
                        if (termsAccepted) SolidWhite.copy(alpha = 0.55f) else HairlineBorder,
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
                        checkedColor = SolidWhite,
                        uncheckedColor = MutedText,
                        checkmarkColor = InkDark,
                    ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "I agree to the Terms & Conditions and Privacy Policy",
                    color = SolidWhite,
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
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, OledBlack.copy(alpha = 0.94f), OledBlack),
                    ),
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            PrimaryWhitePillButton(
                text = if (isSaving) "Setting up…" else "Start listening",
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
        shape = RoundedCornerShape(18.dp),
        color = GlassFill,
        border = BorderStroke(0.5.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(GlassFillStrong),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SolidWhite.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = SolidWhite,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Read more",
                tint = MutedText,
            )
        }
    }
}

@Composable
private fun BottomActionBar(
    helperText: String,
    helperHighlight: Boolean,
    buttonText: String,
    onButtonClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, OledBlack.copy(alpha = 0.96f), OledBlack),
                ),
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = helperText,
            color = if (helperHighlight) SolidWhite.copy(alpha = 0.85f) else MutedText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (helperHighlight) FontWeight.Medium else FontWeight.Normal,
        )
        Spacer(modifier = Modifier.height(10.dp))
        PrimaryWhitePillButton(
            text = buttonText,
            onClick = onButtonClick,
        )
    }
}

@Composable
private fun PrimaryWhitePillButton(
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
            containerColor = SolidWhite,
            contentColor = InkDark,
            disabledContainerColor = GlassFillStrong,
            disabledContentColor = MutedText.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(19.dp),
                color = InkDark,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.1.sp,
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
        containerColor = DialogSurface,
        titleContentColor = SolidWhite,
        textContentColor = MutedText,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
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
                    color = MutedText,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Close",
                    color = SolidWhite,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}
