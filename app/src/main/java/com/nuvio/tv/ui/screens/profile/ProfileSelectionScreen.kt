package com.nuvio.tv.ui.screens.profile

import androidx.tv.material3.MaterialTheme
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.theme.NuvioPrimitives
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.theme.NuvioMotion

import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.theme.ThemeColors
import com.nuvio.tv.ui.theme.brandWordmarkResource
import com.nuvio.tv.ui.theme.createFocusRingStyle

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.BigPictureKeyboard
import com.nuvio.tv.ui.components.BigPictureKeyboardMode
import com.nuvio.tv.ui.components.bigPictureKeyboardRows
import com.nuvio.tv.ui.components.isBigPictureKeyboardCharacter
import com.nuvio.tv.core.sync.SetProfilePinResult
import com.nuvio.tv.data.remote.supabase.ProfileBackgroundCatalogItem
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.ui.components.CustomProfileBackgroundImage
import com.nuvio.tv.ui.components.MemberBrandWordmark
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.components.ProfileBackgroundImage
import com.nuvio.tv.ui.components.ProfileBackgroundPicker
import com.nuvio.tv.ui.components.ProfileAvatarCircle
import com.nuvio.tv.ui.components.profileAvatarImageModel
import com.nuvio.tv.ui.components.profileMascotDrawables
import com.nuvio.tv.ui.membership.Membership
import com.nuvio.tv.ui.util.rememberLongPressKeyTracker
import com.nuvio.tv.domain.model.ProfileBackgroundSelection
import com.nuvio.tv.domain.model.resolveProfileBackgroundSelection
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object ProfileSelectionSpacing {
    val ScreenPaddingHorizontal = 24.dp
    val ScreenPaddingVertical = 40.dp
    val GridItemGap = 22.dp
    val CompactGridItemGap = 28.dp
    val CardWidth = 169.dp
    val CompactCardWidth = 140.dp
    val CardPaddingHorizontal = 0.dp
    val CardPaddingVertical = 0.dp
    val AvatarContainer = 145.dp
    val CompactAvatarContainer = 132.dp
    val CompactAvatarSize = 132.dp
    val CompactFocusedAvatarSize = 132.dp
    val CompactOuterAvatarSize = 132.dp
    val CompactFocusedOuterAvatarSize = 132.dp
    val AvatarToName = 14.dp
    val CompactAvatarToName = 12.dp
    val NameToMeta = NuvioTheme.spacing.sm
    val MetaSlotHeight = NuvioTheme.spacing.lg
    val PinHeadingToBoxes = 140.dp
    val PinBoxSize = 100.dp
    val PinBoxHeight = 182.dp
    val PinBoxGap = 20.dp
    val PinSupportMaxWidth = 720.dp
}

private sealed interface ProfileBackgroundArtwork {
    data class Catalog(val background: ProfileBackgroundCatalogItem) : ProfileBackgroundArtwork
    data class Custom(val url: String) : ProfileBackgroundArtwork
}

private val ProfileCardFocusEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private const val ProfilePinLength = 4

internal data class ProfileAvatarNameFocusLayout(
    val reservedSpace: Dp,
    val translationY: Dp
)

internal fun profileAvatarNameFocusLayout(
    avatarSize: Dp,
    baseNameGap: Dp,
    focusProgress: Float
): ProfileAvatarNameFocusLayout {
    val focusGap = avatarSize * 0.135f
    val progress = focusProgress.coerceIn(0f, 1f)
    return ProfileAvatarNameFocusLayout(
        reservedSpace = baseNameGap + focusGap,
        translationY = -focusGap * (1f - progress)
    )
}

enum class ProfileSelectionMode {
    Selection,
    Management
}

private sealed interface ProfilePinOverlayState {
    val profile: UserProfile

    data class Unlock(override val profile: UserProfile) : ProfilePinOverlayState
    data class Set(override val profile: UserProfile, val currentPin: String? = null) : ProfilePinOverlayState
    data class VerifyCurrentForChange(override val profile: UserProfile) : ProfilePinOverlayState
    data class VerifyCurrentForRemove(override val profile: UserProfile) : ProfilePinOverlayState
    data class VerifyCurrentForDelete(override val profile: UserProfile) : ProfilePinOverlayState
}

private enum class ProfilePinEntryStage {
    Create,
    Confirm
}

@Composable
fun ProfileSelectionScreen(
    onProfileSelected: () -> Unit,
    onProfileClicked: () -> Unit = {},
    onProfileSelectionFailed: () -> Unit = {},
    onProfileFocusChanged: ((colorHex: String?, backgroundUrl: String?, memoryCacheKey: String?) -> Unit)? = null,
    onProfileThemeFocused: ((com.nuvio.tv.domain.model.AppTheme?) -> Unit)? = null,
    screenMode: ProfileSelectionMode = ProfileSelectionMode.Selection,
    onBackPress: (() -> Unit)? = null,
    viewModel: ProfileSelectionViewModel = hiltViewModel(),
    openCreateProfile: Boolean = false,
    onCreateOverlayDismiss: (() -> Unit)? = null,
    onProfileOptionsDismiss: (() -> Unit)? = null,
    optionsOpenedByLongPress: Boolean = false,
    initialOptionsProfileId: Int? = null,
    requiredPrimaryProfileSetup: Boolean = false,
    onRequiredProfileSetupComplete: suspend () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val profiles by viewModel.profiles.collectAsState()
    val activeProfileId by viewModel.activeProfileId.collectAsState()
    val avatarCatalog by viewModel.avatarCatalog.collectAsState()
    val profileBackgroundCatalog by viewModel.profileBackgroundCatalog.collectAsState()
    val hasProfileBackgroundAccess by viewModel.hasProfileBackgroundAccess.collectAsState()
    val isCreating by viewModel.isCreating.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val loadedProfileLocks by viewModel.profilePinEnabled.collectAsState()
    val profilePinEnabled = loadedProfileLocks.orEmpty()
    val isPinOperationInProgress by viewModel.isPinOperationInProgress.collectAsState()
    val avatarImageUrlsById = remember(avatarCatalog, profiles) {
        buildMap {
            avatarCatalog.forEach { avatar -> put(avatar.id, avatar.imageUrl) }
            profiles.mapNotNull(UserProfile::avatarId).forEach { avatarId ->
                viewModel.getAvatarImageUrl(avatarId)?.let { imageUrl -> putIfAbsent(avatarId, imageUrl) }
            }
        }
    }
    val profileBackgroundsById = remember(profileBackgroundCatalog) {
        profileBackgroundCatalog.associateBy { it.id }
    }
    val memberAccess = Membership.access
    var focusedProfileId by remember { mutableStateOf<Int?>(null) }
    var showCreateProfile by rememberSaveable(requiredPrimaryProfileSetup) {
        mutableStateOf(requiredPrimaryProfileSetup ||
            ((openCreateProfile || onCreateOverlayDismiss != null) && viewModel.canAddProfile))
    }
    var longPressedProfile by remember { mutableStateOf<UserProfile?>(null) }
    var suppressOptionsDialogFirstKeyUp by remember { mutableStateOf(true) }
    var initialOptionsPending by rememberSaveable(initialOptionsProfileId) {
        mutableStateOf(initialOptionsProfileId != null)
    }
    LaunchedEffect(initialOptionsPending, profiles, loadedProfileLocks != null) {
        if (screenMode == ProfileSelectionMode.Management && initialOptionsPending && loadedProfileLocks != null) {
            val initialProfile = profiles.firstOrNull { it.id == initialOptionsProfileId }
            initialOptionsPending = false
            if (initialProfile != null) {
                suppressOptionsDialogFirstKeyUp = optionsOpenedByLongPress
                longPressedProfile = initialProfile
            }
        }
    }
    var profileToDelete by remember { mutableStateOf<UserProfile?>(null) }
    var profileToEdit by remember { mutableStateOf<UserProfile?>(null) }
    var pinOverlayState by remember { mutableStateOf<ProfilePinOverlayState?>(null) }
    var pinOverlayError by remember { mutableStateOf<String?>(null) }
    var profileActionMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(initialOptionsPending, longPressedProfile, profileToEdit, pinOverlayState, profileToDelete) {
        if (!initialOptionsPending && longPressedProfile == null && profileToEdit == null &&
            pinOverlayState == null && profileToDelete == null
        ) onProfileOptionsDismiss?.invoke()
    }
    var requiredPrimaryProfileCreated by rememberSaveable(requiredPrimaryProfileSetup) {
        mutableStateOf(false)
    }
    var completingRequiredProfileSetup by remember { mutableStateOf(false) }
    val onProfileFocusedChange = remember(onProfileFocusChanged, onProfileThemeFocused) {
        { profile: UserProfile? ->
            focusedProfileId = profile?.id
            Unit
        }
    }
    val focusedProfile = profiles.firstOrNull { it.id == focusedProfileId }
    val profileThemes by viewModel.profileThemes.collectAsState()
    val selectProfile: (Int) -> Unit = { profileId ->
        if (!viewModel.isSelectingProfile) {
            onProfileClicked()
            viewModel.selectProfile(
                id = profileId,
                onComplete = onProfileSelected,
                onFailure = {
                    onProfileSelectionFailed()
                    profileActionMessage = context.getString(R.string.account_error_generic_retry)
                }
            )
        }
    }
    val isManagementMode = screenMode == ProfileSelectionMode.Management
    val screenTitle = if (isManagementMode) {
        stringResource(R.string.profile_manage_title)
    } else {
        stringResource(R.string.profile_selection_title)
    }
    val screenSubtitle = if (isManagementMode) {
        stringResource(R.string.profile_manage_subtitle)
    } else {
        stringResource(R.string.profile_selection_subtitle)
    }
    val screenHint = if (isManagementMode) {
        stringResource(R.string.profile_manage_hint)
    } else {
        stringResource(R.string.profile_selection_hint)
    }

    if (onBackPress != null) {
        BackHandler(onBack = onBackPress)
    }

    LaunchedEffect(profiles, activeProfileId) {
        val targetProfile = profiles.firstOrNull { it.id == focusedProfileId }
            ?: profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull()
        targetProfile?.let { profile ->
            focusedProfileId = profile.id
        }
    }

    LaunchedEffect(profileToEdit, hasProfileBackgroundAccess) {
        if (profileToEdit != null && hasProfileBackgroundAccess) {
            viewModel.preloadProfileBackgrounds()
        }
    }

    // Close overlay when profile creation succeeds
    LaunchedEffect(isCreating) {
        if (!isCreating && showCreateProfile) {
            // Check if a new profile was just added
        }
    }

    val systemFontScale = LocalDensity.current.fontScale
    CompositionLocalProvider(
        LocalDensity provides remember(systemFontScale) {
            Density(density = 1.15f, fontScale = systemFontScale)
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
        if (onCreateOverlayDismiss == null && onProfileOptionsDismiss == null) {
        val backgroundProfile = pinOverlayState?.profile
            ?: focusedProfile
            ?: profiles.firstOrNull { it.id == activeProfileId }
            ?: profiles.firstOrNull()
        val backgroundSelection = resolveProfileBackgroundSelection(
            profile = backgroundProfile,
            entitlements = memberAccess.entitlements
        )
        LaunchedEffect(backgroundSelection) {
            val selectedId = (backgroundSelection as? ProfileBackgroundSelection.Catalog)?.id
            if (selectedId != null) viewModel.loadProfileBackground(selectedId)
        }
        val profileBackground = when (backgroundSelection) {
            is ProfileBackgroundSelection.Catalog -> profileBackgroundsById[backgroundSelection.id]
                ?.takeIf { it.imageFile != null }
                ?.let {
                ProfileBackgroundArtwork.Catalog(it)
            }
            is ProfileBackgroundSelection.Custom -> ProfileBackgroundArtwork.Custom(backgroundSelection.url)
            null -> null
        }

        // Keep splash background in sync with whichever profile is focused
        // so the splash matches after the user clicks.
        LaunchedEffect(profileBackground, backgroundProfile) {
            val bgUrl = when (profileBackground) {
                is ProfileBackgroundArtwork.Custom -> profileBackground.url
                is ProfileBackgroundArtwork.Catalog -> profileBackground.background.imageFile?.toURI()?.toString()
                null -> null
            }
            val cacheKey = when (profileBackground) {
                is ProfileBackgroundArtwork.Catalog -> "profile-background-${profileBackground.background.id}-v${profileBackground.background.assetVersion}"
                is ProfileBackgroundArtwork.Custom -> "custom-profile-background-${profileBackground.url}"
                null -> null
            }
            onProfileFocusChanged?.invoke(
                backgroundProfile?.avatarColorHex,
                bgUrl,
                cacheKey
            )
        }

        LaunchedEffect(focusedProfileId, profileThemes) {
            val theme = focusedProfileId?.let { profileThemes[it] }
            onProfileThemeFocused?.invoke(theme)
        }

        val backgroundAvatarUrl = backgroundProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: backgroundProfile?.avatarId?.let(avatarImageUrlsById::get)
        ProfileSelectionBackground(
            profileBackground = profileBackground,
            avatarImageUrl = backgroundAvatarUrl
        )

        }

        if (onCreateOverlayDismiss == null) AnimatedContent(
            targetState = pinOverlayState,
            transitionSpec = {
                val entering = fadeIn(tween(240)) + slideInHorizontally(
                    animationSpec = tween(320, easing = ProfileCardFocusEasing),
                    initialOffsetX = { fullWidth ->
                        if (targetState == null) -fullWidth / 10 else fullWidth / 12
                    }
                )
                val exiting = fadeOut(tween(NuvioMotion.tokens.durations.fast)) + slideOutHorizontally(
                    animationSpec = tween(240),
                    targetOffsetX = { fullWidth ->
                        if (targetState == null) fullWidth / 12 else -fullWidth / 12
                    }
                )
                entering togetherWith exiting
            },
            modifier = Modifier.fillMaxSize(),
            label = "profilePinTransition"
        ) { activePinOverlay ->
            if (activePinOverlay == null) {
                if (onProfileOptionsDismiss != null) return@AnimatedContent
                ProfileSelectionMainContent(
                    screenTitle = screenTitle,
                    screenSubtitle = screenSubtitle,
                    isManagementMode = isManagementMode,
                    profiles = profiles,
                    activeProfileId = activeProfileId,
                    canAddProfile = viewModel.canAddProfile,
                    profilePinEnabled = profilePinEnabled,
                    avatarImageUrlsById = avatarImageUrlsById,
                    onProfileFocused = onProfileFocusedChange,
                    onProfileSelected = select@{ profile ->
                        if (loadedProfileLocks == null) return@select
                        if (isManagementMode) {
                            suppressOptionsDialogFirstKeyUp = false
                            longPressedProfile = profile
                        } else {
                            if (profilePinEnabled[profile.id] == true) {
                                pinOverlayError = null
                                pinOverlayState = ProfilePinOverlayState.Unlock(profile)
                            } else {
                                selectProfile(profile.id)
                            }
                        }
                    },
                    onProfileLongPress = openOptions@{ profile ->
                        if (loadedProfileLocks == null) return@openOptions
                        suppressOptionsDialogFirstKeyUp = true
                        longPressedProfile = profile
                    },
                    onAddProfileClick = { showCreateProfile = true }
                )
            } else {
                if (onProfileOptionsDismiss != null) Box(Modifier.fillMaxSize().background(Color(0xF2121214)))
                ProfilePinOverlay(
                    state = activePinOverlay,
                    isWorking = isPinOperationInProgress,
                    errorMessage = pinOverlayError,
                    onClearError = { pinOverlayError = null },
                    onDismiss = {
                        pinOverlayState = null
                        pinOverlayError = null
                    },
                    onSubmit = { pin ->
                        when (activePinOverlay) {
                            is ProfilePinOverlayState.Set -> {
                                viewModel.setProfilePin(
                                    activePinOverlay.profile.id,
                                    pin,
                                    activePinOverlay.currentPin
                                ) { result ->
                                    when (result) {
                                        is SetProfilePinResult.Success -> {
                                            pinOverlayState = null
                                            pinOverlayError = null
                                            profileActionMessage = context.getString(R.string.profile_pin_saved_for_profile, activePinOverlay.profile.name)
                                        }
                                        is SetProfilePinResult.CurrentPinRequired -> {
                                            pinOverlayState = ProfilePinOverlayState.VerifyCurrentForChange(
                                                activePinOverlay.profile
                                            )
                                            pinOverlayError = context.getString(R.string.profile_pin_current_required)
                                        }
                                        is SetProfilePinResult.Failure -> {
                                            pinOverlayError = context.getString(R.string.profile_pin_save_error)
                                        }
                                    }
                                }
                            }

                            is ProfilePinOverlayState.Unlock -> {
                                viewModel.verifyProfilePin(activePinOverlay.profile.id, pin) { result ->
                                    result.onSuccess { verify ->
                                        if (verify.unlocked) {
                                            pinOverlayError = null
                                            pinOverlayState = null
                                            selectProfile(activePinOverlay.profile.id)
                                        } else {
                                            pinOverlayError = if (verify.retryAfterSeconds > 0) {
                                                context.getString(R.string.profile_pin_locked, verify.retryAfterSeconds)
                                            } else {
                                                context.getString(R.string.profile_pin_invalid)
                                            }
                                        }
                                    }.onFailure {
                                        pinOverlayError = context.getString(R.string.profile_pin_verify_error)
                                    }
                                }
                            }

                            is ProfilePinOverlayState.VerifyCurrentForChange -> {
                                viewModel.verifyProfilePin(activePinOverlay.profile.id, pin) { result ->
                                    result.onSuccess { verify ->
                                        if (verify.unlocked) {
                                            pinOverlayError = null
                                            pinOverlayState = ProfilePinOverlayState.Set(
                                                profile = activePinOverlay.profile,
                                                currentPin = pin
                                            )
                                        } else {
                                            pinOverlayError = if (verify.retryAfterSeconds > 0) {
                                                context.getString(R.string.profile_pin_locked, verify.retryAfterSeconds)
                                            } else {
                                                context.getString(R.string.profile_pin_incorrect)
                                            }
                                        }
                                    }.onFailure {
                                        pinOverlayError = context.getString(R.string.profile_pin_verify_error)
                                    }
                                }
                            }

                            is ProfilePinOverlayState.VerifyCurrentForRemove -> {
                                viewModel.clearProfilePin(
                                    profileId = activePinOverlay.profile.id,
                                    currentPin = pin
                                ) { success ->
                                    if (success) {
                                        pinOverlayError = null
                                        pinOverlayState = null
                                        profileActionMessage = context.getString(R.string.profile_pin_lock_removed_for_profile, activePinOverlay.profile.name)
                                    } else {
                                        pinOverlayError = context.getString(R.string.profile_pin_incorrect)
                                    }
                                }
                            }

                            is ProfilePinOverlayState.VerifyCurrentForDelete -> {
                                viewModel.verifyProfilePin(activePinOverlay.profile.id, pin) { result ->
                                    result.onSuccess { verify ->
                                        if (verify.unlocked) {
                                            pinOverlayError = null
                                            pinOverlayState = null
                                            profileToDelete = activePinOverlay.profile
                                        } else {
                                            pinOverlayError = if (verify.retryAfterSeconds > 0) {
                                                context.getString(R.string.profile_pin_locked, verify.retryAfterSeconds)
                                            } else {
                                                context.getString(R.string.profile_pin_incorrect)
                                            }
                                        }
                                    }.onFailure {
                                        pinOverlayError = context.getString(R.string.profile_pin_verify_error)
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }

        // Create Profile Overlay
        AnimatedVisibility(
            visible = showCreateProfile,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150))
        ) {
            CreateProfileOverlay(
                profiles = profiles,
                allowSettingsCopy = !requiredPrimaryProfileSetup,
                isCreating = isCreating || isPinOperationInProgress || completingRequiredProfileSetup,
                onDismiss = {
                    if (!isCreating && !isPinOperationInProgress && !completingRequiredProfileSetup) {
                        if (!requiredPrimaryProfileSetup) {
                            showCreateProfile = false
                            onCreateOverlayDismiss?.invoke()
                        } else if (requiredPrimaryProfileCreated) {
                            completingRequiredProfileSetup = true
                            coroutineScope.launch {
                                try {
                                    onRequiredProfileSetupComplete()
                                    showCreateProfile = false
                                } catch (error: Exception) {
                                    profileActionMessage = error.message
                                        ?: context.getString(R.string.profile_create_flow_error)
                                } finally {
                                    completingRequiredProfileSetup = false
                                }
                            }
                        }
                    }
                },
                onCreateProfile = { name, colorHex, avatarUrl, isKids, copyFromProfileId, copyProviderCredentials, pin, onComplete ->
                    viewModel.createProfile(
                        name = name,
                        avatarColorHex = colorHex,
                        avatarUrl = avatarUrl,
                        copyFromProfileId = copyFromProfileId,
                        copyProviderCredentials = copyProviderCredentials,
                        replacePrimaryProfile = requiredPrimaryProfileSetup,
                        isKids = isKids
                    ) { result ->
                        when (result) {
                            is CreateProfileResult.Created -> {
                                requiredPrimaryProfileCreated = requiredPrimaryProfileSetup
                                val sourceName = profiles.firstOrNull { it.id == copyFromProfileId }?.name
                                val copyNotice = when {
                                    result.settingsCopyResult?.isSuccess == true && sourceName != null ->
                                        context.getString(R.string.profile_copy_settings_created_success, sourceName)
                                    result.settingsCopyResult?.isFailure == true ->
                                        context.getString(R.string.profile_copy_settings_created_error)
                                    else -> null
                                }
                                if (pin.isBlank()) {
                                    profileActionMessage = copyNotice
                                    onComplete(true, null)
                                } else {
                                    viewModel.setProfilePin(result.profile.id, pin) { pinResult ->
                                        val pinNotice = when (pinResult) {
                                            is SetProfilePinResult.Success ->
                                                context.getString(R.string.profile_pin_saved_for_profile, result.profile.name)
                                            is SetProfilePinResult.CurrentPinRequired,
                                            is SetProfilePinResult.Failure ->
                                                context.getString(R.string.profile_pin_save_error)
                                        }
                                        profileActionMessage = listOfNotNull(copyNotice, pinNotice)
                                            .joinToString(" ")
                                            .ifBlank { null }
                                        val pinWarning = if (pinResult is SetProfilePinResult.Success) {
                                            null
                                        } else {
                                            context.getString(R.string.profile_create_welcome_pin_warning)
                                        }
                                        onComplete(true, pinWarning)
                                    }
                                }
                            }
                            CreateProfileResult.Failed -> {
                                val message = context.getString(R.string.profile_create_flow_error)
                                profileActionMessage = message
                                onComplete(false, message)
                            }
                        }
                    }
                }
            )
        }

        profileToEdit?.let { profile ->
            androidx.compose.runtime.key(profile.id) {
                CreateProfileOverlay(
                    profiles = profiles,
                    allowSettingsCopy = false,
                    isCreating = isSaving,
                    editingProfile = profile,
                    existingAvatarUrl = profile.avatarUrl?.takeIf(String::isNotBlank)
                        ?: profile.avatarId?.let(avatarImageUrlsById::get),
                    editBackgrounds = profileBackgroundCatalog.takeIf { hasProfileBackgroundAccess },
                    onSaveEdit = {
                        viewModel.updateProfile(it)
                        profileToEdit = null
                    },
                    onDismiss = { profileToEdit = null }
                )
            }
        }

        LaunchedEffect(profileActionMessage) {
            if (profileActionMessage != null) {
                delay(2600)
                profileActionMessage = null
            }
        }

        AnimatedVisibility(
            visible = profileActionMessage != null,
            enter = fadeIn(tween(NuvioMotion.tokens.durations.fast)),
            exit = fadeOut(tween(NuvioMotion.tokens.durations.fast)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            profileActionMessage?.let { message ->
                Box(
                    modifier = Modifier
                        .padding(bottom = 34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(
                            width = NuvioTheme.spacing.hairline,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = NuvioTheme.spacing.xl, vertical = 14.dp)
                ) {
                    Text(
                        text = message,
                        color = NuvioTheme.colors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        longPressedProfile?.let { profile ->
            val locked = profilePinEnabled[profile.id] == true
            val editLabel = stringResource(R.string.profile_edit_label)
            val pinLabel = stringResource(if (locked) R.string.profile_pin_change else R.string.profile_pin_set)
            val removePinLabel = stringResource(R.string.profile_pin_remove)
            val deleteLabel = stringResource(R.string.profile_delete)
            ProfileActionPopup(
                title = profile.name,
                suppressFirstKeyUp = suppressOptionsDialogFirstKeyUp,
                onDismiss = { longPressedProfile = null },
                actions = buildList {
                    add(ProfilePopupAction(editLabel) {
                        longPressedProfile = null
                        profileToEdit = profile
                    })
                    add(ProfilePopupAction(pinLabel) {
                        longPressedProfile = null
                        pinOverlayError = null
                        pinOverlayState = if (locked) ProfilePinOverlayState.VerifyCurrentForChange(profile)
                            else ProfilePinOverlayState.Set(profile)
                    })
                    if (locked) {
                        add(ProfilePopupAction(removePinLabel) {
                            longPressedProfile = null
                            pinOverlayError = null
                            pinOverlayState = ProfilePinOverlayState.VerifyCurrentForRemove(profile)
                        })
                    }
                    add(ProfilePopupAction(deleteLabel, destructive = true) {
                        longPressedProfile = null
                        if (locked) {
                            pinOverlayError = null
                            pinOverlayState = ProfilePinOverlayState.VerifyCurrentForDelete(profile)
                        } else {
                            profileToDelete = profile
                        }
                    })
                }
            )
        }

        profileToDelete?.let { profile ->
            ProfileActionPopup(
                title = stringResource(R.string.profile_delete_confirm_title),
                subtitle = stringResource(R.string.profile_delete_confirm_subtitle),
                horizontalActions = true,
                onDismiss = { profileToDelete = null },
                actions = listOf(
                    ProfilePopupAction(stringResource(R.string.profile_cancel)) { profileToDelete = null },
                    ProfilePopupAction(stringResource(R.string.profile_delete_btn), destructive = true) {
                        viewModel.deleteProfile(profile.id)
                        profileToDelete = null
                    }
                )
            )
        }
        }
    }
}

@Composable
private fun ProfileSelectionBackground(
    profileBackground: ProfileBackgroundArtwork?,
    avatarImageUrl: String?
) {
    val context = LocalContext.current
    val avatarRequest = remember(context, avatarImageUrl) {
        avatarImageUrl?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1A1A))
    ) {
        AnimatedContent(
            targetState = profileBackground,
            transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
            contentKey = { background ->
                when (background) {
                    is ProfileBackgroundArtwork.Catalog -> "catalog:${background.background.id}"
                    is ProfileBackgroundArtwork.Custom -> "custom:${background.url}"
                    null -> "avatar"
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "profileBackdrop"
        ) { background ->
            val imageModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.6f
                    scaleY = 1.6f
                    alpha = 0.85f
                }
                .blur(70.dp)

            when (background) {
                is ProfileBackgroundArtwork.Catalog -> ProfileBackgroundImage(
                    background = background.background,
                    contentDescription = null,
                    modifier = imageModifier
                )
                is ProfileBackgroundArtwork.Custom -> CustomProfileBackgroundImage(
                    imageUrl = background.url,
                    contentDescription = null,
                    modifier = imageModifier
                )
                null -> if (avatarRequest != null) {
                    AsyncImage(
                        model = avatarRequest,
                        contentDescription = null,
                        modifier = imageModifier,
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1A1A1A).copy(alpha = 0.25f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.White.copy(alpha = 0.12f),
                            0.6f to Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1A1A1A).copy(alpha = 0.3f),
                            Color.Transparent,
                            Color.Transparent,
                            Color(0xFF1A1A1A).copy(alpha = 0.4f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color(0xFF1A1A1A).copy(alpha = 0.65f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun ProfileSelectionMainContent(
    screenTitle: String,
    screenSubtitle: String,
    isManagementMode: Boolean,
    profiles: List<UserProfile>,
    activeProfileId: Int,
    canAddProfile: Boolean,
    profilePinEnabled: Map<Int, Boolean>,
    avatarImageUrlsById: Map<String, String>,
    onProfileFocused: (UserProfile?) -> Unit,
    onProfileSelected: (UserProfile) -> Unit,
    onProfileLongPress: (UserProfile) -> Unit,
    onAddProfileClick: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = ProfileSelectionSpacing.ScreenPaddingHorizontal,
                    vertical = ProfileSelectionSpacing.ScreenPaddingVertical
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = screenTitle,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            if (isManagementMode) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = screenSubtitle,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(if (isManagementMode) 52.dp else 35.dp))

            ProfileGrid(
                profiles = profiles,
                activeProfileId = activeProfileId,
                isManagementMode = isManagementMode,
                canAddProfile = canAddProfile,
                profilePinEnabled = profilePinEnabled,
                avatarImageUrlsById = avatarImageUrlsById,
                onProfileFocused = onProfileFocused,
                onProfileSelected = onProfileSelected,
                onProfileLongPress = onProfileLongPress,
                onAddProfileClick = onAddProfileClick
            )
        }

    }
}

@Composable
private fun ProfileGrid(
    profiles: List<UserProfile>,
    activeProfileId: Int,
    isManagementMode: Boolean,
    canAddProfile: Boolean,
    profilePinEnabled: Map<Int, Boolean>,
    avatarImageUrlsById: Map<String, String>,
    onProfileFocused: (UserProfile?) -> Unit,
    onProfileSelected: (UserProfile) -> Unit,
    onProfileLongPress: (UserProfile) -> Unit,
    onAddProfileClick: () -> Unit
) {
    val totalItems = profiles.size + if (canAddProfile) 1 else 0
    val initialFocusIndex = remember(profiles, activeProfileId, canAddProfile) {
        profiles.indexOfFirst { it.id == activeProfileId }
            .takeIf { it >= 0 }
            ?: if (profiles.isNotEmpty()) 0 else if (canAddProfile) 0 else -1
    }
    val focusRequesters = remember(totalItems) { List(totalItems) { FocusRequester() } }

    LaunchedEffect(totalItems, initialFocusIndex, isManagementMode) {
        repeat(2) { withFrameNanos { } }
        if (focusRequesters.isNotEmpty() && initialFocusIndex in focusRequesters.indices) {
            runCatching { focusRequesters[initialFocusIndex].requestFocus() }
        }
    }

    if (profiles.isEmpty() && !canAddProfile) {
        Text(
            text = stringResource(R.string.profile_selection_empty),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )
    } else {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val defaultGridWidth = profileGridWidth(
                itemCount = totalItems,
                cardWidth = ProfileSelectionSpacing.CardWidth,
                itemGap = ProfileSelectionSpacing.GridItemGap
            )
            val useCompactCards = defaultGridWidth > maxWidth
            val gap = if (useCompactCards) {
                ProfileSelectionSpacing.CompactGridItemGap
            } else {
                ProfileSelectionSpacing.GridItemGap
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top
            ) {
                profiles.forEachIndexed { index, profile ->
                    ProfileCard(
                        profile = profile,
                        avatarImageUrl = profile.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: profile.avatarId?.let(avatarImageUrlsById::get),
                        focusRequester = focusRequesters[index],
                        compact = useCompactCards,
                        onFocused = { onProfileFocused(profile) },
                        onClick = { onProfileSelected(profile) },
                        onLongPress = { onProfileLongPress(profile) }
                    )
                }
                if (canAddProfile) {
                    AddProfileCard(
                        focusRequester = focusRequesters[profiles.size],
                        compact = useCompactCards,
                        onFocused = { onProfileFocused(null) },
                        onClick = onAddProfileClick
                    )
                }
            }
        }
    }
}

private fun profileGridWidth(
    itemCount: Int,
    cardWidth: Dp,
    itemGap: Dp
): Dp {
    if (itemCount <= 0) return 0.dp
    val gapCount = itemCount - 1
    return (cardWidth.value * itemCount + itemGap.value * gapCount).dp
}

@Composable
private fun ProfileCard(
    profile: UserProfile,
    avatarImageUrl: String?,
    focusRequester: FocusRequester,
    compact: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var longPressTriggered by remember { mutableStateOf(false) }
    val longPressKeyTracker = rememberLongPressKeyTracker()
    val interactionSource = remember { MutableInteractionSource() }
    val focusProgress by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 210, easing = ProfileCardFocusEasing),
        label = "profileFocusProgress"
    )
    val itemScale = 1f + (0.27f * focusProgress)
    val avatarSize = if (compact) ProfileSelectionSpacing.CompactAvatarSize else ProfileSelectionSpacing.AvatarContainer
    val nameColor = lerp(
        Color.White.copy(alpha = 0.70f),
        Color.White.copy(alpha = 0.95f),
        focusProgress
    )

    Column(
        modifier = Modifier
            .width(if (compact) ProfileSelectionSpacing.CompactCardWidth else ProfileSelectionSpacing.CardWidth)
            .focusRequester(focusRequester)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_DOWN &&
                    native.keyCode == AndroidKeyEvent.KEYCODE_MENU
                ) {
                    longPressTriggered = true
                    onLongPress()
                    return@onPreviewKeyEvent true
                }
                if (longPressKeyTracker.handle(native, ::isProfileSelectKey) {
                        longPressTriggered = true
                        onLongPress()
                    }
                ) {
                    if (native.action == AndroidKeyEvent.ACTION_UP) longPressTriggered = false
                    return@onPreviewKeyEvent true
                }
                if (native.action == AndroidKeyEvent.ACTION_UP &&
                    longPressTriggered &&
                    (isProfileSelectKey(native.keyCode) || native.keyCode == AndroidKeyEvent.KEYCODE_MENU)
                ) {
                    longPressTriggered = false
                    return@onPreviewKeyEvent true
                }
                false
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { role = Role.Button }
            .padding(
                horizontal = ProfileSelectionSpacing.CardPaddingHorizontal,
                vertical = ProfileSelectionSpacing.CardPaddingVertical
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ProfileAvatarCircle(
            name = profile.name,
            colorHex = profile.avatarColorHex,
            size = avatarSize,
            avatarImageUrl = avatarImageUrl,
            imageCrossfade = false,
            neutralFallback = true,
            modifier = Modifier.graphicsLayer { scaleX = itemScale; scaleY = itemScale }
                .shadow(10.dp * focusProgress, CircleShape)
        )

        val baseNameGap = if (compact) ProfileSelectionSpacing.CompactAvatarToName else ProfileSelectionSpacing.AvatarToName
        val nameFocusLayout = profileAvatarNameFocusLayout(avatarSize, baseNameGap, focusProgress)
        Spacer(modifier = Modifier.height(nameFocusLayout.reservedSpace))

        Text(
            text = profile.name,
            style = MaterialTheme.typography.labelLarge.copy(
                textDirection = profile.name.contentTextDirection()
            ),
            color = nameColor,
            fontSize = if (compact) 16.sp else 17.sp,
            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer { translationY = nameFocusLayout.translationY.toPx() }
        )
    }
}

@Composable
private fun AddProfileCard(
    focusRequester: FocusRequester,
    compact: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focusProgress by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 210, easing = ProfileCardFocusEasing),
        label = "addFocusProgress"
    )
    val itemScale = 1f + (0.27f * focusProgress)
    val avatarSize = if (compact) ProfileSelectionSpacing.CompactAvatarContainer else ProfileSelectionSpacing.AvatarContainer
    val nameColor = lerp(Color.White.copy(alpha = 0.40f), Color.White, focusProgress)
    val plusColor = lerp(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.92f), focusProgress)
    val addBackgroundColor = lerp(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.14f), focusProgress)

    Column(
        modifier = Modifier
            .width(if (compact) ProfileSelectionSpacing.CompactCardWidth else ProfileSelectionSpacing.CardWidth)
            .focusRequester(focusRequester)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { role = Role.Button }
            .padding(
                horizontal = ProfileSelectionSpacing.CardPaddingHorizontal,
                vertical = ProfileSelectionSpacing.CardPaddingVertical
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .graphicsLayer { scaleX = itemScale; scaleY = itemScale }
                .clip(CircleShape)
                .background(addBackgroundColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(if (compact) 30.dp else 34.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(if (compact) 22.dp else 26.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(plusColor)
                )
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(if (compact) 22.dp else 26.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(plusColor)
                )
            }
        }

        val baseNameGap = if (compact) ProfileSelectionSpacing.CompactAvatarToName else ProfileSelectionSpacing.AvatarToName
        val nameFocusLayout = profileAvatarNameFocusLayout(avatarSize, baseNameGap, focusProgress)
        Spacer(modifier = Modifier.height(nameFocusLayout.reservedSpace))

        Text(
            text = stringResource(R.string.profile_add_new),
            color = nameColor,
            fontSize = if (compact) 16.sp else 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer { translationY = nameFocusLayout.translationY.toPx() }
        )
    }
}

private fun parseProfileColor(colorHex: String): Color {
    return runCatching { Color(android.graphics.Color.parseColor(colorHex)) }
        .getOrDefault(NuvioPrimitives.blue500)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CreateProfileOverlay(
    profiles: List<UserProfile>,
    allowSettingsCopy: Boolean,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    editingProfile: UserProfile? = null,
    existingAvatarUrl: String? = null,
    editBackgrounds: List<ProfileBackgroundCatalogItem>? = null,
    onSaveEdit: (UserProfile) -> Unit = {},
    onCreateProfile: (
        name: String,
        colorHex: String,
        avatarUrl: String?,
        isKids: Boolean,
        copyFromProfileId: Int?,
        copyProviderCredentials: Boolean,
        pin: String,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    var stage by remember { mutableStateOf(ProfileCreationStage.Name) }
    var profileName by rememberSaveable { mutableStateOf(editingProfile?.name.orEmpty()) }
    val selectedColorHex = editingProfile?.avatarColorHex ?: "#1E88E5"
    var isKidsProfile by rememberSaveable { mutableStateOf(false) }
    var selectedMascotIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var customAvatarUri by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCopySourceId by rememberSaveable { mutableStateOf<Int?>(null) }
    var copyProviderCredentials by rememberSaveable { mutableStateOf(false) }
    var showSettingsSourceDialog by remember { mutableStateOf(false) }
    var profilePin by rememberSaveable { mutableStateOf("") }
    var pinValue by remember { mutableStateOf("") }
    var pinReturnsToSummary by remember { mutableStateOf(false) }
    var nameReturnsToSummary by remember { mutableStateOf(false) }
    var keyboardMode by remember { mutableStateOf(BigPictureKeyboardMode.Lowercase) }
    var disclosed by remember { mutableStateOf(false) }
    var creationError by remember { mutableStateOf<String?>(null) }
    var welcomeWarning by remember { mutableStateOf<String?>(null) }
    val summaryNameFocusRequester = remember { FocusRequester() }
    val avatarFocusRequester = remember { FocusRequester() }

    val mascotImageUrls = remember(context) {
        profileMascotDrawables.keys.map { resourceName ->
            Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(context.packageName)
                .appendPath("drawable")
                .appendPath(resourceName)
                .build()
                .toString()
        }
    }
    val originalMascot = mascotImageUrls.indexOf(existingAvatarUrl).takeIf { it >= 0 }
    var avatarChanged by rememberSaveable { mutableStateOf(false) }
    var showBackgroundPicker by rememberSaveable { mutableStateOf(false) }
    var backgroundId by rememberSaveable { mutableStateOf(editingProfile?.profileBackgroundId) }
    var backgroundUrl by rememberSaveable { mutableStateOf(editingProfile?.profileBackgroundUrl) }
    val shownMascot = if (avatarChanged) selectedMascotIndex else originalMascot
    val selectedAvatarUrl = if (!avatarChanged) existingAvatarUrl else {
        customAvatarUri ?: selectedMascotIndex?.let { mascotImageUrls.getOrNull(it) }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val canPersistAccess = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.isSuccess
            if (canPersistAccess) {
                customAvatarUri = uri.toString()
                avatarChanged = true
                selectedMascotIndex = null
                creationError = null
            } else {
                creationError = context.getString(R.string.profile_create_avatar_permission_error)
            }
        }
    }

    fun appendNameCharacter(character: Char) {
        if ((!isBigPictureKeyboardCharacter(character) && character != ' ') || profileName.length >= 32) return
        if (character == ' ' && (profileName.isEmpty() || profileName.endsWith(' '))) return
        profileName += character
        creationError = null
    }

    fun appendPinDigit(digit: Char) {
        if (isCreating || pinValue.length >= 4 || !digit.isDigit()) return
        val updated = pinValue + digit
        pinValue = updated
        creationError = null
        if (isProfilePinComplete(updated)) {
            profilePin = updated
            pinValue = ""
            stage = profilePinCompletionStage(pinReturnsToSummary)
            if (pinReturnsToSummary) pinReturnsToSummary = false
        }
    }

    fun goBack() {
        when (stage) {
            ProfileCreationStage.Name -> {
                if (nameReturnsToSummary) {
                    nameReturnsToSummary = false
                    stage = ProfileCreationStage.Summary
                } else onDismiss()
            }
            ProfileCreationStage.Pin -> {
                pinValue = ""
                if (pinReturnsToSummary) {
                    pinReturnsToSummary = false
                    stage = ProfileCreationStage.Summary
                } else stage = ProfileCreationStage.Name
            }
            ProfileCreationStage.Avatar -> {
                pinValue = ""
                stage = if (editingProfile == null) ProfileCreationStage.Pin else ProfileCreationStage.Name
            }
            ProfileCreationStage.Summary -> stage = ProfileCreationStage.Avatar
            ProfileCreationStage.Welcome -> Unit
        }
    }

    BackHandler(onBack = ::goBack)
    LaunchedEffect(stage) {
        when (stage) {
            ProfileCreationStage.Summary -> {
                repeat(2) { withFrameNanos { } }
                runCatching { summaryNameFocusRequester.requestFocus() }
            }
            ProfileCreationStage.Avatar -> {
                repeat(2) { withFrameNanos { } }
                runCatching { avatarFocusRequester.requestFocus() }
            }
            else -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1A1A1A))
            .focusProperties { exit = { FocusRequester.Cancel } }
            .focusGroup()
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_UP && native.keyCode == AndroidKeyEvent.KEYCODE_BACK) {
                    goBack()
                    true
                } else if (native.action == AndroidKeyEvent.ACTION_DOWN && !isCreating) {
                    when {
                        stage == ProfileCreationStage.Pin &&
                            native.keyCode in setOf(AndroidKeyEvent.KEYCODE_DEL, AndroidKeyEvent.KEYCODE_CLEAR) -> {
                            if (pinValue.isNotEmpty()) pinValue = pinValue.dropLast(1)
                            true
                        }
                        stage == ProfileCreationStage.Pin -> keyCodeToDigit(native.keyCode)?.let {
                            if (native.repeatCount == 0) appendPinDigit(it)
                            true
                        } ?: false
                        stage == ProfileCreationStage.Name && native.keyCode == AndroidKeyEvent.KEYCODE_DEL -> {
                            if (profileName.isNotEmpty()) profileName = profileName.dropLast(1)
                            true
                        }
                        stage == ProfileCreationStage.Name && native.unicodeChar != 0 -> {
                            val character = native.unicodeChar.toChar()
                            val accepted = character == ' ' || isBigPictureKeyboardCharacter(character)
                            if (accepted) appendNameCharacter(character)
                            accepted
                        }
                        else -> false
                    }
                } else false
            },
        contentAlignment = Alignment.Center
    ) {
        when (stage) {
            ProfileCreationStage.Name -> Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 76.dp, vertical = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileCreationNameKeyboard(
                    mode = keyboardMode,
                    onModeChange = { keyboardMode = it },
                    modifier = Modifier.width(390.dp),
                    onCharacter = ::appendNameCharacter,
                    onDelete = { if (profileName.isNotEmpty()) profileName = profileName.dropLast(1) },
                    onClear = { profileName = "" }
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Text(stringResource(if (editingProfile == null) R.string.profile_create_name_title else R.string.profile_edit_header), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.1).sp, textAlign = TextAlign.Center)
                        ProfileNameValueDisplay(profileName)
                        ProfileCreationFlowButton(
                            text = stringResource(R.string.profile_create_continue),
                            modifier = Modifier.widthIn(min = 340.dp),
                            enabled = profileName.isNotBlank(),
                            onClick = {
                                pinValue = ""
                                if (nameReturnsToSummary) {
                                    nameReturnsToSummary = false
                                    stage = ProfileCreationStage.Summary
                                } else {
                                    stage = if (editingProfile == null) ProfileCreationStage.Pin else ProfileCreationStage.Avatar
                                }
                            }
                        )
                        Text(
                            stringResource(R.string.profile_create_name_hint),
                            modifier = Modifier.widthIn(max = 760.dp),
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            ProfileCreationStage.Pin -> ProfileCreationPinStep(
                pin = pinValue,
                isEditing = pinReturnsToSummary,
                hasSavedPin = profilePin.isNotEmpty(),
                isWorking = isCreating,
                onDigit = ::appendPinDigit,
                onDelete = { if (!isCreating && pinValue.isNotEmpty()) pinValue = pinValue.dropLast(1) },
                onSkip = {
                    if (!pinReturnsToSummary) {
                        pinValue = ""
                        stage = ProfileCreationStage.Avatar
                    }
                },
                onRemovePin = {
                    if (pinReturnsToSummary && !isCreating) {
                        profilePin = ""
                        pinValue = ""
                        pinReturnsToSummary = false
                        stage = ProfileCreationStage.Summary
                    }
                }
            )

            ProfileCreationStage.Avatar -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 76.dp, vertical = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(stringResource(R.string.profile_create_avatar_title), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
                Spacer(Modifier.height(36.dp))
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val ownAvatar = selectedAvatarUrl.takeIf { shownMascot == null }
                    val count = mascotImageUrls.size + 1 + if (ownAvatar == null) 0 else 1
                    val gap = 18.dp
                    val avatarSize = ((maxWidth - gap * (count - 1)) / count).coerceAtMost(150.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                        mascotImageUrls.forEachIndexed { index, imageUrl ->
                            val selected = shownMascot == index
                            ProfileAvatarChoice(
                                imageUrl = imageUrl,
                                contentDescription = stringResource(
                                    if (selected) R.string.profile_create_avatar_remove_mascot else R.string.profile_create_avatar_use_mascot,
                                    index + 1
                                ),
                                selected = selected,
                                size = avatarSize,
                                focusRequester = if (index == 0) avatarFocusRequester else null,
                                onClick = {
                                    avatarChanged = true
                                    selectedMascotIndex = if (selected) null else index
                                    customAvatarUri = null
                                }
                            )
                        }
                        if (ownAvatar != null) {
                            ProfileAvatarChoice(
                                imageUrl = ownAvatar,
                                contentDescription = stringResource(R.string.profile_create_avatar_remove_image),
                                selected = true,
                                size = avatarSize,
                                onClick = {
                                    avatarChanged = true
                                    selectedMascotIndex = null
                                    customAvatarUri = null
                                }
                            )
                        }
                        ProfileOwnImageChoice(size = avatarSize, onClick = { imagePicker.launch(arrayOf("image/*")) })
                    }
                }
                Spacer(Modifier.height(36.dp))
                ProfileCreationFlowButton(
                    text = stringResource(if (editingProfile == null) R.string.profile_create_continue else R.string.profile_save),
                    modifier = Modifier.widthIn(min = 340.dp),
                    enabled = !isCreating,
                    onClick = {
                        if (editingProfile == null) {
                            stage = ProfileCreationStage.Summary
                        } else {
                            onSaveEdit(editingProfile.copy(
                                name = profileName.trim(),
                                avatarId = editingProfile.avatarId.takeUnless { avatarChanged },
                                avatarUrl = if (avatarChanged) selectedAvatarUrl else editingProfile.avatarUrl,
                                profileBackgroundId = backgroundId,
                                profileBackgroundUrl = backgroundUrl
                            ))
                        }
                    }
                )
                if (editBackgrounds != null) {
                    ProfileCreationTextAction(stringResource(R.string.profile_choose_background)) {
                        showBackgroundPicker = true
                    }
                }
                creationError?.let {
                    Spacer(Modifier.height(14.dp))
                    Text(it, color = Color(0xFFFFB0A8), fontSize = 18.sp, textAlign = TextAlign.Center)
                }
            }

            ProfileCreationStage.Summary -> Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 76.dp, vertical = 42.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).widthIn(max = 700.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(stringResource(R.string.profile_create_summary_title), modifier = Modifier.fillMaxWidth(), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp)
                    ProfileCreationSummaryRow(
                        title = stringResource(R.string.profile_create_summary_name),
                        value = profileName.trim(),
                        focusRequester = summaryNameFocusRequester,
                        enabled = !isCreating,
                        onClick = { nameReturnsToSummary = true; stage = ProfileCreationStage.Name }
                    )
                    ProfileCreationSummaryRow(
                        title = stringResource(R.string.profile_create_summary_avatar),
                        value = stringResource(if (selectedAvatarUrl == null) R.string.profile_create_summary_no_avatar else R.string.profile_create_summary_avatar_selected),
                        enabled = !isCreating,
                        onClick = { stage = ProfileCreationStage.Avatar }
                    )
                    ProfileCreationSummaryRow(
                        title = stringResource(R.string.profile_create_summary_pin),
                        value = if (profilePin.isEmpty()) stringResource(R.string.profile_create_summary_no_pin)
                            else stringResource(R.string.profile_create_summary_pin_set, profilePin.length, 4),
                        enabled = !isCreating,
                        onClick = { pinValue = ""; pinReturnsToSummary = true; stage = ProfileCreationStage.Pin }
                    )
                    ProfileCreationSummaryRow(
                        title = stringResource(R.string.profile_create_summary_kids),
                        value = stringResource(
                            if (isKidsProfile) R.string.profile_create_summary_kids_enabled
                            else R.string.profile_create_summary_kids_disabled
                        ),
                        enabled = !isCreating,
                        onClick = { isKidsProfile = !isKidsProfile }
                    )
                    if (allowSettingsCopy) {
                        ProfileCreationFlowButton(
                            text = if (selectedCopySourceId == null) stringResource(R.string.profile_copy_settings_create_fresh)
                            else stringResource(R.string.profile_copy_settings_create_source, profiles.firstOrNull { it.id == selectedCopySourceId }?.name.orEmpty()),
                            modifier = Modifier.fillMaxWidth(),
                            height = 48.dp,
                            primary = false,
                            enabled = !isCreating,
                            onClick = { showSettingsSourceDialog = true }
                        )
                    }
                    ProfileCreationFlowButton(
                        text = stringResource(if (isCreating) R.string.profile_create_summary_creating else R.string.profile_create_summary_confirm),
                        modifier = Modifier.widthIn(min = 240.dp).align(Alignment.CenterHorizontally),
                        enabled = profileName.isNotBlank() && !isCreating,
                        onClick = {
                            creationError = null
                            if (!isValidOptionalProfilePin(profilePin)) {
                                creationError = context.getString(R.string.profile_create_pin_invalid)
                            } else {
                                onCreateProfile(
                                    profileName.trim(), selectedColorHex, selectedAvatarUrl, isKidsProfile,
                                    selectedCopySourceId, copyProviderCredentials, profilePin
                                ) { created, message ->
                                    if (created) {
                                        welcomeWarning = message
                                        stage = ProfileCreationStage.Welcome
                                    } else creationError = message
                                }
                            }
                        }
                    )
                    creationError?.let { Text(it, color = Color(0xFFFFB0A8), fontSize = 18.sp, lineHeight = 25.sp) }
                }
                ProfileCreationSummaryCard(
                    name = profileName.trim(),
                    disclosed = disclosed,
                    onDisclosureClick = { disclosed = !disclosed },
                    modifier = Modifier.weight(0.92f)
                )
            }

            ProfileCreationStage.Welcome -> ProfileCreationWelcome(
                name = profileName.trim(),
                avatarUrl = selectedAvatarUrl,
                warning = welcomeWarning,
                onContinue = onDismiss
            )
        }
    }

    if (showBackgroundPicker && editBackgrounds != null) {
        NuvioDialog(
            onDismiss = { showBackgroundPicker = false },
            title = stringResource(R.string.profile_choose_background),
            width = 620.dp,
            usePlatformDefaultWidth = false,
            suppressFirstKeyUp = false
        ) {
            ProfileBackgroundPicker(
                backgrounds = editBackgrounds,
                selectedBackgroundId = backgroundId,
                customBackgroundUrl = editingProfile?.profileBackgroundUrl,
                selectedBackgroundUrl = backgroundUrl,
                standardBackgroundColor = parseProfileColor(selectedColorHex),
                onStandardBackgroundSelected = {
                    backgroundId = null
                    backgroundUrl = null
                },
                onBackgroundSelected = {
                    backgroundId = it.id
                    backgroundUrl = null
                },
                onCustomBackgroundSelected = {
                    backgroundId = null
                    backgroundUrl = editingProfile?.profileBackgroundUrl
                }
            )
        }
    }

    if (showSettingsSourceDialog) {
        ProfileSettingsSourceDialog(
            profiles = profiles,
            selectedSourceProfileId = selectedCopySourceId,
            copyProviderCredentials = copyProviderCredentials,
            onDismiss = { showSettingsSourceDialog = false },
            onConfirm = { sourceId, shouldCopyCredentials ->
                selectedCopySourceId = sourceId
                copyProviderCredentials = shouldCopyCredentials
                showSettingsSourceDialog = false
            }
        )
    }
}

@Composable
private fun ProfileCreationNameKeyboard(
    mode: BigPictureKeyboardMode,
    onModeChange: (BigPictureKeyboardMode) -> Unit,
    modifier: Modifier = Modifier,
    onCharacter: (Char) -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit
) {
    val firstKeyRequester = remember { FocusRequester() }
    val firstKey = bigPictureKeyboardRows(mode).first().first().toString()
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        runCatching { firstKeyRequester.requestFocus() }
    }
    BoxWithConstraints(modifier) {
        // Keep the taller symbols page within the editor's available height.
        val scale = minOf(maxWidth.value / 432f, maxHeight.value / 680f)
        BigPictureKeyboard(
            mode = mode,
            scale = scale,
            showUppercase = true,
            onModeChange = onModeChange,
            onCharacter = onCharacter,
            onDelete = onDelete,
            onClear = onClear,
            focusFor = { id -> if (id == firstKey) Modifier.focusRequester(firstKeyRequester) else Modifier }
        )
    }
}

@Composable
private fun ProfileNameValueDisplay(value: String) {
    Box(
        modifier = Modifier.fillMaxWidth().height(70.dp).clip(CircleShape)
            .background(Color(0xFF3A3A3C)).padding(horizontal = 30.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = value.ifEmpty { stringResource(R.string.profile_create_name_placeholder) },
            color = if (value.isEmpty()) Color.White.copy(alpha = 0.55f) else Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileAvatarChoice(
    imageUrl: String?,
    contentDescription: String,
    selected: Boolean,
    size: Dp = 150.dp,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(150), label = "profileAvatarChoiceScale")
    val ringWidth = if (selected) 4.dp else if (focused) 2.dp else 0.dp
    Box(
        modifier = Modifier.size(size)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused || selected) 18.dp else 0.dp, CircleShape)
            .clip(CircleShape).background(Color.White.copy(alpha = 0.07f))
            .border(ringWidth, if (focused || selected) Color.White else Color.Transparent, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl != null) AsyncImage(profileAvatarImageModel(imageUrl), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun ProfileOwnImageChoice(size: Dp, onClick: () -> Unit) {
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(150), label = "profileOwnImageChoiceScale")
    Box(
        modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (focused) 18.dp else 0.dp, CircleShape)
            .clip(CircleShape).background(Color.White.copy(alpha = 0.035f))
            .border(2.dp, Color.White.copy(alpha = if (focused) 0.65f else 0.22f), CircleShape)
            .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = context.getString(R.string.profile_create_avatar_add_image_description)
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("＋", color = Color.White.copy(alpha = 0.72f), fontSize = 54.sp, lineHeight = 56.sp)
            Text(stringResource(R.string.profile_create_avatar_add_image), Modifier.widthIn(max = 142.dp), color = Color.White.copy(alpha = 0.72f), fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun ProfileCreationSummaryCard(
    name: String,
    disclosed: Boolean,
    onDisclosureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var disclosureFocused by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.widthIn(max = 720.dp).clip(RoundedCornerShape(34.dp))
            .heightIn(max = 448.dp).background(Color(0xFF262628))
            .verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.size(104.dp).clip(CircleShape).background(Color(0xFF8E8E93)), contentAlignment = Alignment.Center) {
                Text(name.firstOrNull()?.uppercaseChar()?.toString() ?: "A", color = Color(0xFF1A1A1A), fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
            }
            Box(Modifier.size(64.dp).align(Alignment.CenterEnd).clip(CircleShape)
                .border(3.dp, Color(0xFF262628), CircleShape).background(Color(0xFFF2F2F7)), contentAlignment = Alignment.Center) {
                ProfileUserRoundIcon(Color(0xFF1A1A1A))
            }
        }
        Text(
            stringResource(R.string.profile_create_summary_card_title, name.ifBlank { stringResource(R.string.profile_create_name_placeholder) }),
            Modifier.fillMaxWidth(), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp, textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.profile_create_summary_card_body),
            Modifier.fillMaxWidth(), color = Color.White.copy(alpha = 0.5f), fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.clip(CircleShape)
                .background(if (disclosureFocused) Color.White.copy(alpha = 0.1f) else Color.Transparent)
                .onFocusChanged { disclosureFocused = it.isFocused }
                .clickable(onClick = onDisclosureClick)
                .padding(horizontal = 12.dp, vertical = 8.dp).semantics { role = Role.Button },
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ⓘ", color = Color.White.copy(alpha = if (disclosureFocused) 0.9f else 0.46f), fontSize = 19.sp)
            Text(stringResource(if (disclosed) R.string.profile_create_summary_hide_disclosure else R.string.profile_create_summary_disclosure), color = Color.White.copy(alpha = if (disclosureFocused) 0.9f else 0.46f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (disclosed) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    stringResource(R.string.profile_create_summary_disclosure_item_1),
                    stringResource(R.string.profile_create_summary_disclosure_item_2),
                    stringResource(R.string.profile_create_summary_disclosure_item_3),
                    stringResource(R.string.profile_create_summary_disclosure_item_4)
                ).forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Text("•", color = Color.White.copy(alpha = 0.3f), fontSize = 18.sp)
                        Text(item, Modifier.weight(1f), color = Color.White.copy(alpha = 0.44f), fontSize = 17.sp, lineHeight = 25.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileUserRoundIcon(color: Color) {
    Canvas(Modifier.size(30.dp)) {
        val strokeWidth = 2.dp.toPx()
        drawCircle(color, size.minDimension * 0.15f, androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.32f))
        drawArc(
            color = color, startAngle = 180f, sweepAngle = 180f, useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.18f, size.height * 0.42f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.64f, size.height * 0.48f),
            style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}

@Composable
private fun ProfileCreationSummaryRow(
    title: String,
    value: String,
    focusRequester: FocusRequester? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val foreground = if (focused) Color(0xFF1A1A1A) else Color.White
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(CircleShape).background(if (focused) Color.White else Color(0xFF3A3A3C))
            .onFocusChanged { focused = it.isFocused }.clickable(enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button; contentDescription = "$title, $value" }
            .padding(horizontal = 30.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = foreground, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, color = foreground.copy(alpha = if (focused) 0.64f else 0.58f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
            Text("›", color = foreground.copy(alpha = 0.72f), fontSize = 34.sp, lineHeight = 34.sp)
        }
    }
}

@Composable
private fun ProfileCreationFlowButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    height: Dp = 62.dp,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when { !enabled -> Color(0xFF3A3A3C); primary || focused -> Color.White; else -> Color(0xFF3A3A3C) }
    val fg = when { !enabled -> Color.White.copy(alpha = 0.42f); primary || focused -> Color(0xFF1A1A1A); else -> Color.White.copy(alpha = 0.82f) }
    Box(
        modifier = modifier.height(height).graphicsLayer { scaleX = if (focused) 1.03f else 1f; scaleY = if (focused) 1.03f else 1f }
            .clip(CircleShape).background(bg).onFocusChanged { focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick).semantics { role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        Text(text, Modifier.padding(horizontal = 28.dp), color = fg, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProfileCreationTextAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.clip(CircleShape).background(if (focused) Color.White else Color.Transparent)
            .onFocusChanged { focused = it.isFocused }.clickable(enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button }.padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (focused) Color(0xFF1A1A1A) else Color.White.copy(alpha = 0.62f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileCreationPinStep(
    pin: String,
    isEditing: Boolean,
    hasSavedPin: Boolean,
    isWorking: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onSkip: () -> Unit,
    onRemovePin: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.profile_create_pin_title), color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(if (isEditing) R.string.profile_create_pin_edit_subtitle else R.string.profile_create_pin_subtitle),
            Modifier.widthIn(max = 900.dp), color = Color.White.copy(alpha = 0.58f), fontSize = 28.sp, lineHeight = 36.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        ProfilePinBoxes(value = pin, isWorking = isWorking, isErrorState = false)
        Spacer(Modifier.height(32.dp))
        ProfilePinKeypad(enabled = !isWorking, canEnter = pin.length < 4, onDigit = onDigit, onDelete = onDelete)
        Spacer(Modifier.height(24.dp))
        when {
            isEditing && hasSavedPin -> ProfileCreationTextAction(stringResource(R.string.profile_create_pin_remove), !isWorking, onRemovePin)
            !isEditing -> ProfileCreationTextAction(stringResource(R.string.profile_create_pin_skip), !isWorking, onSkip)
        }
    }
}

@Composable
private fun ProfileCreationWelcome(name: String, avatarUrl: String?, warning: String?, onContinue: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        runCatching { focusRequester.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 76.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(132.dp).clip(CircleShape).background(Color(0xFFF2F2F7)), contentAlignment = Alignment.Center) {
            if (avatarUrl != null) AsyncImage(profileAvatarImageModel(avatarUrl), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(name.firstOrNull()?.uppercaseChar()?.toString() ?: "A", color = Color(0xFF1A1A1A), fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.profile_create_welcome_title, name), color = Color.White, fontSize = 62.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 70.sp, letterSpacing = (-1.2).sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(30.dp))
        Text(stringResource(R.string.profile_create_welcome_body), Modifier.widthIn(max = 900.dp), color = Color.White.copy(alpha = 0.5f), fontSize = 23.sp, lineHeight = 35.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        warning?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, Modifier.widthIn(max = 900.dp), color = Color(0xFFFFD180), fontSize = 18.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(32.dp))
        ProfileCreationFlowButton(stringResource(R.string.profile_create_welcome_continue), Modifier.widthIn(min = 470.dp).focusRequester(focusRequester), onClick = onContinue)
    }
}

private fun isProfileSelectKey(keyCode: Int): Boolean {
    return keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

private fun keyCodeToDigit(keyCode: Int): Char? {
    return when (keyCode) {
        AndroidKeyEvent.KEYCODE_0,
        AndroidKeyEvent.KEYCODE_NUMPAD_0 -> '0'
        AndroidKeyEvent.KEYCODE_1,
        AndroidKeyEvent.KEYCODE_NUMPAD_1 -> '1'
        AndroidKeyEvent.KEYCODE_2,
        AndroidKeyEvent.KEYCODE_NUMPAD_2 -> '2'
        AndroidKeyEvent.KEYCODE_3,
        AndroidKeyEvent.KEYCODE_NUMPAD_3 -> '3'
        AndroidKeyEvent.KEYCODE_4,
        AndroidKeyEvent.KEYCODE_NUMPAD_4 -> '4'
        AndroidKeyEvent.KEYCODE_5,
        AndroidKeyEvent.KEYCODE_NUMPAD_5 -> '5'
        AndroidKeyEvent.KEYCODE_6,
        AndroidKeyEvent.KEYCODE_NUMPAD_6 -> '6'
        AndroidKeyEvent.KEYCODE_7,
        AndroidKeyEvent.KEYCODE_NUMPAD_7 -> '7'
        AndroidKeyEvent.KEYCODE_8,
        AndroidKeyEvent.KEYCODE_NUMPAD_8 -> '8'
        AndroidKeyEvent.KEYCODE_9,
        AndroidKeyEvent.KEYCODE_NUMPAD_9 -> '9'
        else -> null
    }
}

@Composable
internal fun SidebarProfileUnlock(
    profile: UserProfile,
    viewModel: ProfileSelectionViewModel,
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val verifying by viewModel.isPinOperationInProgress.collectAsState()
    var error by remember(profile.id) { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(Color(0xF2121214))) {
        ProfilePinOverlay(
            state = ProfilePinOverlayState.Unlock(profile),
            isWorking = verifying,
            errorMessage = error,
            onClearError = { error = null },
            onDismiss = { if (!verifying) onDismiss() },
            onSubmit = { pin ->
                viewModel.verifyProfilePin(profile.id, pin) { result ->
                    result.onSuccess { verification ->
                        when {
                            verification.unlocked -> onUnlocked()
                            verification.retryAfterSeconds > 0 -> {
                                error = context.getString(R.string.profile_pin_locked, verification.retryAfterSeconds)
                            }
                            else -> error = context.getString(R.string.profile_pin_invalid)
                        }
                    }.onFailure { error = context.getString(R.string.profile_pin_verify_error) }
                }
            }
        )
    }
}

@Composable
private fun ProfilePinOverlay(
    state: ProfilePinOverlayState,
    isWorking: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val focusRequester = remember(state) { FocusRequester() }
    val isSingleEntryMode = state !is ProfilePinOverlayState.Set
    var pin by remember(state) { mutableStateOf("") }
    var draftPin by remember(state) { mutableStateOf<String?>(null) }
    var entryStage by remember(state) { mutableStateOf(ProfilePinEntryStage.Create) }
    var internalErrorMessage by remember(state) { mutableStateOf<String?>(null) }
    var submitted by remember(state) { mutableStateOf(false) }
    var errorAttempt by remember(state) { mutableStateOf(0) }
    val shakeOffset = remember(state) { androidx.compose.animation.core.Animatable(0f) }
    val resolvedErrorMessage = if (isSingleEntryMode) errorMessage else internalErrorMessage ?: errorMessage
    val isErrorState = !resolvedErrorMessage.isNullOrEmpty()
    val mismatchMessage = stringResource(R.string.profile_pin_overlay_mismatch)

    BackHandler(onBack = onDismiss)

    suspend fun playErrorAnimation() {
        shakeOffset.snapTo(0f)
        listOf(-7f, 6f, -3f, 0f).forEach { offset ->
            shakeOffset.animateTo(offset, animationSpec = tween(42))
        }
    }

    LaunchedEffect(errorMessage, errorAttempt) {
        if (!errorMessage.isNullOrEmpty()) {
            submitted = false
            pin = ""
        }
        if (!errorMessage.isNullOrEmpty() || errorAttempt > 0) playErrorAnimation()
    }

    fun clearEntryError() {
        if (!errorMessage.isNullOrEmpty()) onClearError()
        internalErrorMessage = null
    }

    fun enterDigit(digit: Char) {
        if (isWorking || submitted || pin.length >= ProfilePinLength) return
        clearEntryError()
        val next = pin + digit
        if (next.length < ProfilePinLength) {
            pin = next
            return
        }

        pin = ""
        when {
            isSingleEntryMode || draftPin == next -> {
                submitted = true
                onSubmit(next)
            }
            entryStage == ProfilePinEntryStage.Create -> {
                draftPin = next
                entryStage = ProfilePinEntryStage.Confirm
            }
            else -> {
                draftPin = null
                entryStage = ProfilePinEntryStage.Create
                internalErrorMessage = mismatchMessage
                errorAttempt++
            }
        }
    }

    fun deleteDigit() {
        if (!isWorking && !submitted && pin.isNotEmpty()) pin = pin.dropLast(1)
        clearEntryError()
    }

    val headingText = when {
        state is ProfilePinOverlayState.Unlock ->
            stringResource(R.string.profile_pin_overlay_unlock_heading, state.profile.name)
        state is ProfilePinOverlayState.VerifyCurrentForChange ->
            stringResource(R.string.profile_pin_overlay_change_verify_heading, state.profile.name)
        state is ProfilePinOverlayState.VerifyCurrentForRemove ->
            stringResource(R.string.profile_pin_overlay_remove_verify_heading, state.profile.name)
        state is ProfilePinOverlayState.VerifyCurrentForDelete ->
            stringResource(R.string.profile_pin_overlay_delete_verify_heading, state.profile.name)
        entryStage == ProfilePinEntryStage.Confirm ->
            stringResource(R.string.profile_pin_overlay_confirm_heading)
        else ->
            stringResource(R.string.profile_pin_overlay_set_heading, state.profile.name)
    }
    val supportText = when {
        isWorking && isSingleEntryMode -> stringResource(R.string.profile_pin_verifying)
        isWorking -> stringResource(R.string.action_saving)
        state is ProfilePinOverlayState.Unlock -> stringResource(R.string.profile_pin_overlay_unlock_support)
        state is ProfilePinOverlayState.VerifyCurrentForChange ->
            stringResource(R.string.profile_pin_overlay_change_verify_support)
        state is ProfilePinOverlayState.VerifyCurrentForRemove ->
            stringResource(R.string.profile_pin_overlay_remove_verify_support)
        state is ProfilePinOverlayState.VerifyCurrentForDelete ->
            stringResource(R.string.profile_pin_overlay_delete_verify_support)
        entryStage == ProfilePinEntryStage.Confirm ->
            stringResource(R.string.profile_pin_overlay_confirm_support)
        else -> stringResource(R.string.profile_pin_overlay_set_support)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                if (native.action == AndroidKeyEvent.ACTION_UP &&
                    (native.keyCode == AndroidKeyEvent.KEYCODE_BACK ||
                        native.keyCode == AndroidKeyEvent.KEYCODE_ESCAPE)
                ) {
                    onDismiss()
                    true
                } else if (native.action == AndroidKeyEvent.ACTION_DOWN) {
                    when (native.keyCode) {
                        AndroidKeyEvent.KEYCODE_DEL,
                        AndroidKeyEvent.KEYCODE_CLEAR -> {
                            deleteDigit()
                            true
                        }
                        else -> keyCodeToDigit(native.keyCode)?.let { digit ->
                            if (native.repeatCount == 0) enterDigit(digit)
                            true
                        } ?: false
                    }
                } else false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = headingText,
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1).sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = supportText,
                modifier = Modifier
                    .widthIn(max = ProfileSelectionSpacing.PinSupportMaxWidth)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 28.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(ProfileSelectionSpacing.PinHeadingToBoxes))
            ProfilePinBoxes(
                value = pin,
                isWorking = isWorking,
                isErrorState = isErrorState,
                modifier = Modifier.graphicsLayer { translationX = shakeOffset.value }
            )
            if (!resolvedErrorMessage.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = resolvedErrorMessage,
                    color = Color(0xFFFFA7A7),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Spacer(modifier = Modifier.height(ProfileSelectionSpacing.PinHeadingToBoxes))
            ProfilePinKeypad(
                focusRequester = focusRequester,
                enabled = !isWorking && !submitted,
                canEnter = pin.length < ProfilePinLength,
                onDigit = ::enterDigit,
                onDelete = ::deleteDigit
            )
        }
    }
}

@Composable
private fun ProfilePinBoxes(
    value: String,
    isWorking: Boolean,
    isErrorState: Boolean,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(ProfileSelectionSpacing.PinBoxGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(ProfilePinLength) { index ->
                val isFilled = index < value.length
                val background by animateColorAsState(
                    targetValue = when {
                        isErrorState -> Color(0xFF5A292D)
                        else -> Color.White.copy(alpha = 0.16f)
                    },
                    animationSpec = tween(140),
                    label = "pinBoxBackground"
                )
                Box(
                    modifier = Modifier
                        .size(ProfileSelectionSpacing.PinBoxSize, ProfileSelectionSpacing.PinBoxHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(background),
                    contentAlignment = Alignment.Center
                ) {
                    if (isFilled) {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(if (isWorking) Color.White.copy(alpha = 0.58f) else Color.White)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePinKeypad(
    enabled: Boolean,
    canEnter: Boolean = true,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    focusRequester: FocusRequester? = null
) {
    val firstKeyRequester = focusRequester ?: remember { FocusRequester() }
    val context = LocalContext.current
    LaunchedEffect(firstKeyRequester, enabled) {
        if (enabled) {
            repeat(2) { withFrameNanos { } }
            runCatching { firstKeyRequester.requestFocus() }
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ('1'..'9').forEachIndexed { index, digit ->
            ProfilePinKey(
                label = digit.toString(),
                contentDescription = context.getString(R.string.profile_pin_enter_digit, digit.toString()),
                enabled = enabled && canEnter,
                focusRequester = if (index == 0 && canEnter) firstKeyRequester else null,
                onClick = { onDigit(digit) }
            )
        }
        ProfilePinKey(
            label = "0",
            contentDescription = context.getString(R.string.profile_pin_enter_digit, "0"),
            enabled = enabled && canEnter,
            onClick = { onDigit('0') }
        )
        ProfilePinKey(
            label = "",
            contentDescription = stringResource(R.string.profile_pin_delete_last_digit),
            enabled = enabled,
            focusRequester = if (!canEnter) firstKeyRequester else null,
            isDelete = true,
            onClick = onDelete
        )
    }
}

@Composable
private fun ProfilePinKey(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    focusRequester: FocusRequester? = null,
    isDelete: Boolean = false,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val background by animateColorAsState(
        targetValue = if (focused) Color.White else Color.Transparent,
        animationSpec = tween(140),
        label = "pinKeyBackground"
    )
    val foreground by animateColorAsState(
        targetValue = if (focused) Color(0xFF1A1A1A) else Color.White.copy(alpha = 0.58f),
        animationSpec = tween(140),
        label = "pinKeyForeground"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(56.dp, 78.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        if (isDelete) {
            ProfileBackspaceIcon(color = foreground)
        } else {
            Text(
                text = label,
                color = foreground,
                fontSize = 48.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileBackspaceIcon(color: Color) {
    Canvas(modifier = Modifier.size(30.dp, 24.dp)) {
        val strokeWidth = 2.dp.toPx()
        val outline = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.16f)
            lineTo(size.width * 0.9f, size.height * 0.16f)
            lineTo(size.width * 0.9f, size.height * 0.84f)
            lineTo(size.width * 0.36f, size.height * 0.84f)
            lineTo(size.width * 0.1f, size.height * 0.5f)
            close()
        }
        drawPath(
            path = outline,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.48f, size.height * 0.36f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.64f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.36f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.48f, size.height * 0.64f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}
