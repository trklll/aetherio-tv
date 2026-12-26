package com.nuvio.tv

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import com.nuvio.tv.ui.screens.profile.ProfileSelectionMode
import com.nuvio.tv.ui.screens.player.StaticVideoGlass
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.ui.navigation.LocalReportShelfHandoff
import com.nuvio.tv.ui.navigation.NuvioNavHost
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.domain.model.StreamingPlatform
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.ui.components.profileAvatarImageModel
import com.nuvio.tv.ui.screens.platform.railArt
import com.nuvio.tv.ui.screens.profile.ProfileSelectionScreen
import com.nuvio.tv.ui.screens.profile.ProfileSelectionViewModel
import com.nuvio.tv.ui.screens.profile.SidebarProfileUnlock
import com.nuvio.tv.ui.util.rememberDrawerItemFocusRequesters
import com.nuvio.tv.ui.theme.InterFamily
import com.nuvio.tv.ui.theme.responsiveBigPictureScale
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import java.util.Date

internal val LocalBigPictureVideoVisible = compositionLocalOf<(Boolean) -> Unit> { {} }
internal val LocalBigPicturePastHero = compositionLocalOf<(Boolean) -> Unit> { {} }
internal val LocalBigPictureIntroActive = compositionLocalOf<(Boolean) -> Unit> { {} }
internal val LocalBigPictureOpenRail = compositionLocalOf<() -> Unit> { {} }
internal val LocalBigPictureNavigationKeyIsRepeat = compositionLocalOf<() -> Boolean> { { false } }

// BigPictureRail.css uses a 1920×1080 reference. Scale its geometry with the viewport.
private val RailEase = CubicBezierEasing(0.16f, 0.72f, 0.28f, 1f)
private const val RAIL_OPEN_MS = 330
private const val RAIL_CLOSE_MS = 250
private val RailSlideEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private val RailWhite = Color(0xFFF6F6F7).copy(alpha = 0.96f)

private data class RailItem(
    val route: String,
    val destination: String,
    val label: String,
    val icon: Int = 0,
    val platform: StreamingPlatform? = null
)

@Composable
internal fun BigPictureNavigation(
    longPressBackHeld: MutableState<Boolean>,
    navController: NavHostController,
    startDestination: String,
    currentRoute: String?,
    activeProfileName: String,
    activeProfileAvatarImageUrl: String?,
    isKidsProfile: Boolean,
    onSwitchProfile: () -> Unit,
    onSidebarProfileSwitched: () -> Unit,
    onNavigate: (String) -> Unit,
    onExitApp: () -> Unit
) {
    val search = RailItem(Screen.Search.route, Screen.Search.route, stringResource(R.string.nav_search), R.drawable.bp_rail_search)
    val home = RailItem(Screen.Home.route, Screen.Home.route, stringResource(R.string.nav_home), R.drawable.bp_rail_home)
    val library = RailItem(Screen.Library.route, Screen.Library.route, stringResource(R.string.nav_library), R.drawable.bp_rail_library)
    val settings = RailItem(Screen.Settings.route, Screen.Settings.route, stringResource(R.string.nav_settings), R.drawable.bp_rail_settings)
    val items = remember(search, home, library, settings, isKidsProfile) {
        buildList {
            add(search)
            add(home)
            add(library)
            add(settings)
            if (!isKidsProfile) {
                StreamingPlatform.entries.forEach { platform ->
                    add(RailItem(Screen.Platform.createRoute(platform), Screen.Platform.route, platform.title, platform = platform))
                }
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isDetail = currentRoute == Screen.Detail.route
    var shelfHandoff by remember { mutableStateOf(false) }
    val reportShelfHandoff: (Boolean) -> Unit = remember { { shelfHandoff = it } }
    val hideRailPill = shelfHandoff || (isDetail && (backStackEntry?.arguments?.getInt("shelfSession") ?: 0) > 0)
    val isStreamPicker = currentRoute == Screen.Stream.route
    val activeItem = if (isDetail || isStreamPicker) {
        home
    } else if (currentRoute == Screen.Platform.route) {
        val platformId = backStackEntry?.arguments?.getString("platformId")
        items.firstOrNull { it.platform?.id == platformId && it.platform != null }
    } else {
        items.firstOrNull { it.destination == currentRoute || it.route == currentRoute }
    }
    var introActive by remember { mutableStateOf(false) }
    val reportIntro: (Boolean) -> Unit = remember { { introActive = it } }
    val showRail = activeItem != null && !introActive
    val selectedItem = activeItem ?: home

    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val profileViewModel: ProfileSelectionViewModel = hiltViewModel()
    val profiles by profileViewModel.profiles.collectAsState()
    val activeProfileId by profileViewModel.activeProfileId.collectAsState()
    val profileLocks by profileViewModel.profilePinEnabled.collectAsState()
    val avatarCatalog by profileViewModel.avatarCatalog.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val contentFocus = remember { FocusRequester() }
    val contentFallback = remember { FocusRequester() }
    val pillFocus = remember { FocusRequester() }
    val profileFocus = remember { FocusRequester() }
    val itemFocus = rememberDrawerItemFocusRequesters(remember(items) { items.map(RailItem::route) })
    val towardsRail = if (LocalLayoutDirection.current == LayoutDirection.Ltr) Key.DirectionLeft else Key.DirectionRight
    val towardsRailFocus = if (towardsRail == Key.DirectionLeft) FocusDirection.Left else FocusDirection.Right
    val haze = remember { HazeState() }
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var expanded by remember(currentRoute) { mutableStateOf(false) }
    var profilesOpen by remember(currentRoute) { mutableStateOf(false) }
    var restoreProfileHeader by remember(currentRoute) { mutableStateOf(false) }
    var createProfile by remember(currentRoute) { mutableStateOf(false) }
    var unlockProfile by remember(currentRoute) { mutableStateOf<UserProfile?>(null) }
    var selectingProfile by remember(currentRoute) { mutableStateOf(false) }
    var profileOptionsId by remember(currentRoute) { mutableStateOf<Int?>(null) }
    val profileOverlayOpen = createProfile || unlockProfile != null || profileOptionsId != null
    var restoreContent by remember(currentRoute) { mutableStateOf(false) }
    var contentHasFocus by remember { mutableStateOf(false) }
    val navigationKeys = remember { BigPictureNavigationKeyTracker() }
    val detailRailFocus = remember(currentRoute) { if (isDetail) BigPictureRailFocus() else null }
    DisposableEffect(detailRailFocus) {
        onDispose { detailRailFocus?.clear() }
    }
    var pastHero by remember { mutableStateOf(false) }
    var detailPastHero by remember(currentRoute) { mutableStateOf(false) }
    val reportPastHero: (Boolean) -> Unit = remember(isDetail, currentRoute) {
        { past -> if (isDetail) detailPastHero = past else pastHero = past }
    }
    val railPastHero = if (isDetail) detailPastHero else currentRoute == Screen.Home.route && pastHero
    // Only the expanded menu samples the page; rail focus and scrolling don't need a live copy.
    var videoVisible by remember(currentRoute) { mutableStateOf(false) }
    val reportVideoVisible: (Boolean) -> Unit = remember(currentRoute) { { videoVisible = it } }
    val useRailBlur = showRail && supportsBlur && expanded && !videoVisible
    val needsPillFocus = showRail && !hideRailPill && !isDetail && !expanded && !contentHasFocus && !railPastHero

    fun open() {
        if (showRail && !expanded) {
            detailRailFocus?.save()
            contentFocus.saveFocusedChild()
            restoreContent = false
            restoreProfileHeader = false
            expanded = true
        }
    }

    fun close() {
        restoreContent = detailRailFocus?.restore() != true
        profilesOpen = false
        expanded = false
    }

    fun closeProfiles() {
        if (selectingProfile) return
        restoreProfileHeader = true
        profilesOpen = false
    }

    fun selectProfile(profile: UserProfile) {
        if (selectingProfile || profileViewModel.isSelectingProfile) return
        selectingProfile = true
        profileViewModel.selectProfile(
            id = profile.id,
            onComplete = {
                unlockProfile = null
                close()
                selectingProfile = false
                onSidebarProfileSwitched()
            },
            onFailure = {
                selectingProfile = false
                unlockProfile = null
                Toast.makeText(context, R.string.account_error_generic_retry, Toast.LENGTH_SHORT).show()
            }
        )
    }

    fun requestRailOpenFromContent() {
        if (!navigationKeys.isRepeat) open()
    }

    LaunchedEffect(expanded, profilesOpen, selectedItem) {
        if (expanded && !profilesOpen) {
            withFrameNanos { }
            if (restoreProfileHeader) {
                profileFocus.requestFocus()
                restoreProfileHeader = false
            } else {
                itemFocus[selectedItem.route]?.requestFocus()
            }
        }
    }
    LaunchedEffect(expanded, restoreContent) {
        if (!expanded && restoreContent) {
            withFrameNanos { }
            val restored = detailRailFocus?.restore() == true
            detailRailFocus?.clear()
            if (!restored && !contentFocus.restoreFocusedChild()) {
                if (!runCatching { contentFallback.requestFocus() }.getOrDefault(false)) {
                    contentFocus.requestFocus()
                }
            }
            restoreContent = false
        }
    }

    // Empty or loading screens may have no focusable content. Keep the rail reachable
    // from the remote until the screen can take focus itself.
    LaunchedEffect(needsPillFocus, currentRoute) {
        if (needsPillFocus) {
            repeat(2) { withFrameNanos { } }
            pillFocus.requestFocus()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            if (event.key in RailOpenRequestKeys) {
                val native = event.nativeKeyEvent
                if (event.type == KeyEventType.KeyDown) {
                    navigationKeys.onKeyDown(native.deviceId, native.keyCode, native.eventTime, native.repeatCount)
                } else if (event.type == KeyEventType.KeyUp) {
                    navigationKeys.onKeyUp(native.deviceId, native.keyCode, native.eventTime)
                }
            }
            if (event.key != Key.Back || !longPressBackHeld.value) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyUp) longPressBackHeld.value = false
            true
        }
    ) {
        val scale = responsiveBigPictureScale(maxWidth, 1920.dp, minimum = 0.35f)
        val railTop = (36.dp * scale).coerceAtMost(maxHeight * 0.05f)
        val railStart = 33.dp * scale
        BackHandler(enabled = currentRoute == Screen.Home.route && !expanded) {
            if (!longPressBackHeld.value) {
                if (contentHasFocus) onExitApp() else open()
            }
        }
        Box(
            Modifier.fillMaxSize()
                .then(if (useRailBlur) Modifier.hazeSource(haze) else Modifier)
                .focusRequester(contentFocus)
                .onFocusChanged { contentHasFocus = it.hasFocus }
                .focusGroup()
                .onPreviewKeyEvent { event ->
                    if (!showRail || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    if (event.key == Key.Back && !expanded && event.nativeKeyEvent.isLongPress) {
                        longPressBackHeld.value = true
                        open()
                        return@onPreviewKeyEvent true
                    }
                    expanded && event.key in RailMovementKeys
                }
                .onKeyEvent { event ->
                    if (!showRail || expanded || event.type != KeyEventType.KeyDown || event.key != towardsRail) {
                        return@onKeyEvent false
                    }
                    if (!focusManager.moveFocus(towardsRailFocus)) requestRailOpenFromContent()
                    true
                }
        ) {
            CompositionLocalProvider(
                LocalSidebarExpanded provides expanded,
                LocalContentFocusRequester provides contentFallback,
                LocalBigPicturePastHero provides reportPastHero,
                LocalBigPictureVideoVisible provides reportVideoVisible,
                LocalBigPictureIntroActive provides reportIntro,
                LocalBigPictureNavigationKeyIsRepeat provides { navigationKeys.isRepeat },
                LocalBigPictureRailFocus provides detailRailFocus,
                LocalBigPictureOpenRail provides { requestRailOpenFromContent() },
                LocalReportShelfHandoff provides reportShelfHandoff
            ) {
                NuvioNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    hideBuiltInHeaders = true,
                    activeProfileAvatarUrl = activeProfileAvatarImageUrl,
                    onSwitchProfile = onSwitchProfile
                )
            }
        }

        BackHandler(enabled = showRail && expanded && !profileOverlayOpen) {
            if (!longPressBackHeld.value && !selectingProfile) {
                if (profilesOpen) closeProfiles() else close()
            }
        }

        if (showRail) {
            BigPictureRail(
                items = items,
                selectedItem = selectedItem,
                itemFocus = itemFocus,
                profileFocus = profileFocus,
                profileName = activeProfileName,
                profileAvatar = activeProfileAvatarImageUrl,
                profilesOpen = profilesOpen,
                profileOverlayOpen = profileOverlayOpen,
                expanded = expanded,
                pastHero = railPastHero,
                hidePill = hideRailPill,
                pillModifier = Modifier.focusRequester(pillFocus)
                    .focusProperties { canFocus = needsPillFocus }
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == towardsRail) {
                            requestRailOpenFromContent()
                            true
                        } else {
                            false
                        }
                    },
                hazeState = haze.takeIf { useRailBlur },
                staticVideoGlass = videoVisible,
                scale = scale,
                panelMaxHeight = maxHeight - railTop - 16.dp * scale,
                modifier = Modifier.align(Alignment.TopStart).offset(railStart, railTop),
                onOpen = ::open,
                onClose = {
                    if (!navigationKeys.isRepeat && !selectingProfile && !profileOverlayOpen) {
                        if (profilesOpen) closeProfiles() else close()
                    }
                },
                onSelectProfile = {
                    if (expanded && !profilesOpen) profilesOpen = true
                },
                profilePicker = {
                    SidebarProfilePicker(
                        profiles = profiles,
                        activeProfileId = activeProfileId,
                        focusEnabled = profilesOpen && !profileOverlayOpen,
                        selectionEnabled = profileLocks != null && !selectingProfile,
                        canAddProfile = profileViewModel.canAddProfile,
                        scale = scale,
                        maxHeight = maxHeight - railTop - 16.dp * scale,
                        hazeState = haze.takeIf { useRailBlur },
                        avatarUrl = { profile ->
                            profile.avatarUrl?.takeIf(String::isNotBlank)
                                ?: avatarCatalog.firstOrNull { it.id == profile.avatarId }?.imageUrl
                                ?: profileViewModel.getAvatarImageUrl(profile.avatarId)
                        },
                        onBack = ::closeProfiles,
                        onAddProfile = { if (profilesOpen && !profileOverlayOpen) createProfile = true },
                        onProfileOptions = if (activeProfileId == 1) { profile -> profileOptionsId = profile.id } else null,
                        onProfileClick = { profile ->
                            if (profilesOpen && !profileOverlayOpen && !selectingProfile) {
                                val locks = profileViewModel.profilePinEnabled.value
                                if (profile.id == profileViewModel.activeProfileId.value) {
                                    close()
                                } else if (locks?.get(profile.id) == true) {
                                    unlockProfile = profile
                                } else if (locks != null) {
                                    selectProfile(profile)
                                }
                            }
                        }
                    )
                },
                onSelectItem = { item ->
                    keyboard?.hide()
                    if (navigateToDrawerRoute(navController, item.route)) {
                        detailRailFocus?.clear()
                        restoreContent = false
                        expanded = false
                        onNavigate(item.route)
                    } else {
                        close()
                    }
                }
            )
        }

        profileOptionsId?.let { id ->
            ProfileSelectionScreen(
                onProfileSelected = {},
                screenMode = ProfileSelectionMode.Management,
                viewModel = profileViewModel,
                initialOptionsProfileId = id,
                optionsOpenedByLongPress = true,
                onBackPress = { profileOptionsId = null },
                onProfileOptionsDismiss = { profileOptionsId = null }
            )
        }
        if (createProfile) {
            ProfileSelectionScreen(
                onProfileSelected = {},
                viewModel = profileViewModel,
                onBackPress = { createProfile = false },
                onCreateOverlayDismiss = { createProfile = false }
            )
        }
        unlockProfile?.let { profile ->
            SidebarProfileUnlock(
                profile = profile,
                viewModel = profileViewModel,
                onDismiss = { if (!selectingProfile) unlockProfile = null },
                onUnlocked = { selectProfile(profile) }
            )
        }
    }
}

private val RailMovementKeys = setOf(
    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter,
    Key.Enter, Key.NumPadEnter
)

private val RailOpenRequestKeys = setOf(
    Key.DirectionLeft, Key.DirectionRight, Key.ButtonL1, Key.ButtonR1
)

@Composable
private fun BigPictureRail(
    items: List<RailItem>,
    selectedItem: RailItem,
    itemFocus: Map<String, FocusRequester>,
    profileFocus: FocusRequester,
    profileName: String,
    profileAvatar: String?,
    profilesOpen: Boolean,
    profileOverlayOpen: Boolean,
    expanded: Boolean,
    pastHero: Boolean,
    hidePill: Boolean,
    pillModifier: Modifier,
    hazeState: HazeState?,
    staticVideoGlass: Boolean,
    scale: Float,
    panelMaxHeight: Dp,
    modifier: Modifier,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onSelectProfile: () -> Unit,
    profilePicker: @Composable () -> Unit,
    onSelectItem: (RailItem) -> Unit
) {
    val density = LocalDensity.current
    val selectedIndex = items.indexOf(selectedItem)
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    val indicatorIndex = focusedIndex ?: selectedIndex
    val layoutDirection = LocalLayoutDirection.current
    val anchor = TransformOrigin(if (layoutDirection == LayoutDirection.Ltr) 0f else 1f, 0f)
    val pickerProgress = updateTransition(profilesOpen, label = "Sidebar profiles")
    val menuVisibility by pickerProgress.animateFloat(
        transitionSpec = { tween(200, easing = RailEase) },
        label = "Sidebar menu opacity"
    ) { if (it) 0f else 1f }
    val menuInteractive = expanded && !profilesOpen && !profileOverlayOpen
    val iconOnly = pastHero && !expanded
    var parked by remember { mutableStateOf(false) }
    LaunchedEffect(iconOnly) {
        if (iconOnly) delay(420)
        parked = iconOnly
    }
    val slide = remember { Animatable(0f) }
    LaunchedEffect(parked, expanded) {
        slide.animateTo(if (parked && !expanded) 1f else 0f, tween(450, easing = RailSlideEase))
    }

    val transition = updateTransition(expanded, label = "Big Picture rail")
    val reveal by transition.animateFloat(
        transitionSpec = { tween(if (targetState) RAIL_OPEN_MS else RAIL_CLOSE_MS, easing = RailEase) },
        label = "Menu reveal"
    ) { if (it) 1f else 0f }
    val shade by transition.animateFloat(
        transitionSpec = { tween(if (targetState) RAIL_OPEN_MS else RAIL_CLOSE_MS, easing = RailEase) },
        label = "Backdrop shade"
    ) { if (it) 0.27f else 0f }

    if (hidePill && !expanded && reveal <= 0f) return

    if (expanded || transition.currentState) {
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color(0xFF080A0E).copy(alpha = shade)) }
                .then(if (expanded) Modifier.focusProperties { canFocus = false }.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                ) else Modifier)
        )
    }

    val pillHeight = 55.dp * scale
    val railWidth = 304.dp * scale
    val padding = 13.dp * scale
    val profileHeight = 70.dp * scale
    val gap = 7.dp * scale
    val itemHeight = 58.dp * scale
    val platformItemHeight = itemHeight
    val platformGap = gap
    val platformSectionHeight = 34.dp * scale
    val firstPlatform = items.indexOfFirst { it.platform != null }.let { if (it < 0) items.size else it }
    val hasPlatformItems = firstPlatform < items.size
    val expandedHeight = (padding * 2 + profileHeight + (itemHeight + gap) * firstPlatform +
        (if (hasPlatformItems) platformSectionHeight else 0.dp) +
        (platformItemHeight + platformGap) * (items.size - firstPlatform))
        .coerceAtMost(panelMaxHeight)
    val labelSize = TextStyle(fontFamily = InterFamily, fontSize = (22f * scale).sp, fontWeight = FontWeight.ExtraBold)
    val measuredText = rememberTextMeasurer().measure(selectedItem.label, labelSize, maxLines = 1)
    val textWidth = with(density) { measuredText.size.width.toDp() }
    val width by transition.animateDp(
        transitionSpec = { tween(if (targetState) RAIL_OPEN_MS else RAIL_CLOSE_MS, easing = RailEase) }, label = "Rail width"
    ) {
        when {
            it -> railWidth
            iconOnly -> 50.dp * scale
            else -> pillHeight + textWidth + 18.dp * scale
        }
    }
    val height by transition.animateDp(
        transitionSpec = { tween(if (targetState) RAIL_OPEN_MS else RAIL_CLOSE_MS, easing = RailEase) }, label = "Rail height"
    ) { if (it) expandedHeight else pillHeight }
    val corner by transition.animateDp(
        transitionSpec = { tween(if (targetState) RAIL_OPEN_MS else RAIL_CLOSE_MS, easing = RailEase) }, label = "Rail corner"
    ) { (if (it) 46 else 50).dp * scale }
    val shape = RoundedCornerShape(corner)

    Box(modifier.graphicsLayer {
        translationX = slide.value * (width + 88.dp).toPx() * if (layoutDirection == LayoutDirection.Ltr) -1 else 1
    }) {
        if (!expanded && !hidePill && reveal < 0.08f) {
            Icon(
                painterResource(R.drawable.bp_rail_back), null,
                Modifier.offset(x = (if (iconOnly) -18 else -14).dp * scale, y = 12.5.dp * scale)
                    .size(13.dp * scale, 30.dp * scale),
                tint = Color.White.copy(alpha = 0.96f)
            )
        }
        Box(
            Modifier.size(width, height)
                .graphicsLayer {
                    alpha = menuVisibility
                    transformOrigin = anchor
                    scaleX = 0.92f + 0.08f * menuVisibility
                    scaleY = scaleX
                }
                .shadow(8.dp * scale, shape)
                .clip(shape)
                .then(if (hazeState != null) Modifier.hazeEffect(hazeState) {
                    blurRadius = 60.dp * scale
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(0.25f)
                } else Modifier.background(if (staticVideoGlass) StaticVideoGlass else Color(0xE6232325)))
                .background(Color.White.copy(alpha = if (staticVideoGlass) 0f else 0.12f))
                .border(1.dp * scale, Color(0xFFE1E6EE).copy(alpha = 0.09f), shape)
        ) {
            if (!expanded && !hidePill && reveal < 0.18f) {
                Row(
                    Modifier.height(pillHeight).fillMaxWidth()
                        .then(pillModifier)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onOpen),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(pillHeight), contentAlignment = Alignment.Center) {
                        RailIcon(selectedItem, scale, Color.White.copy(alpha = 0.92f), collapsed = true)
                    }
                    if (!iconOnly) {
                        RailText(selectedItem.label, 22f, scale, FontWeight.ExtraBold, Color.White)
                    }
                }
            }

            if (expanded || reveal > 0f) {
                val positionIndex = indicatorIndex.coerceAtLeast(0)
                val scroll = rememberScrollState()
                val rowBounds = remember(items) { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
                var listViewportBounds by remember(items) { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                val platformFocused = hasPlatformItems && positionIndex >= firstPlatform
                val estimatedHighlightTop = if (platformFocused) {
                    (itemHeight + gap) * firstPlatform + platformSectionHeight +
                        (platformItemHeight + platformGap) * (positionIndex - firstPlatform)
                } else {
                    (itemHeight + gap) * positionIndex
                }
                val highlightedRoute = items.getOrNull(positionIndex)?.route
                val measuredRowBounds = highlightedRoute?.let(rowBounds::get)
                val highlightTop = if (measuredRowBounds != null && listViewportBounds != null) {
                    with(density) {
                        (measuredRowBounds.top - listViewportBounds!!.top).toDp() + scroll.value.toDp()
                    }
                } else {
                    estimatedHighlightTop
                }
                val highlightHeight = measuredRowBounds?.let { with(density) { it.height.toDp() } }
                    ?: if (platformFocused) platformItemHeight else itemHeight
                val focusTop by animateDpAsState(
                    targetValue = highlightTop,
                    animationSpec = tween(160, easing = RailEase),
                    label = "Focus position"
                )
                val focusHeight by animateDpAsState(
                    targetValue = highlightHeight,
                    animationSpec = tween(160, easing = RailEase),
                    label = "Focus size"
                )
                Column(
                    Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).size(railWidth, expandedHeight)
                        .graphicsLayer {
                            alpha = ((reveal - 0.14f) / 0.86f).coerceIn(0f, 1f)
                            translationX = (-10.dp * scale).toPx() * (1f - reveal)
                        }
                        .padding(padding)
                        .onPreviewKeyEvent { event ->
                            if (!menuInteractive || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionLeft, Key.DirectionRight -> {
                                    onClose()
                                    true
                                }
                                Key.DirectionUp, Key.DirectionDown -> {
                                    val step = if (event.key == Key.DirectionDown) 1 else -1
                                    val next = (indicatorIndex + 1 + step).mod(items.size + 1) - 1
                                    if (next == -1) profileFocus.requestFocus()
                                    else itemFocus[items[next].route]?.requestFocus()
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusGroup()
                ) {
                    RailProfile(
                        profileName, profileAvatar, scale,
                        Modifier.fillMaxWidth().height(profileHeight).focusRequester(profileFocus),
                        menuInteractive,
                        onFocused = { if (it) focusedIndex = -1 },
                        onClick = onSelectProfile
                    )
                    Spacer(Modifier.height(gap))
                    Box(
                        Modifier.fillMaxWidth()
                            .onGloballyPositioned { listViewportBounds = it.boundsInWindow() }
                            .verticalScroll(scroll)
                    ) {
                        if (indicatorIndex >= 0) {
                            Box(
                                Modifier.offset { IntOffset(0, focusTop.roundToPx()) }.fillMaxWidth()
                                    .height(focusHeight)
                                    .background(RailWhite, CircleShape)
                            )
                        }
                        Column {
                            items.forEachIndexed { index, item ->
                                key(item.route) {
                                    if (index == firstPlatform) {
                                        Box(
                                            Modifier.fillMaxWidth().height(platformSectionHeight)
                                                .padding(start = 16.dp * scale),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            RailText(
                                                stringResource(R.string.big_picture_platforms), 16f, scale, FontWeight.Bold,
                                                Color.White.copy(alpha = 0.48f)
                                            )
                                        }
                                    }
                                    val highlighted = indicatorIndex == index
                                    val tint = if (highlighted) Color(0xFF08080A) else Color.White.copy(alpha = 0.86f)
                                    Row(
                                        Modifier.fillMaxWidth().height(if (item.platform == null) itemHeight else platformItemHeight)
                                            .then(if (item == selectedItem && !highlighted) {
                                                Modifier.background(Color.White.copy(alpha = 0.10f), CircleShape)
                                            } else Modifier)
                                            .focusRequester(itemFocus.getValue(item.route))
                                            .onGloballyPositioned { rowBounds[item.route] = it.boundsInWindow() }
                                            .focusProperties { canFocus = menuInteractive }
                                            .onFocusChanged { if (it.isFocused) focusedIndex = index }
                                            .selectable(
                                                selected = item == selectedItem,
                                                enabled = menuInteractive,
                                                role = Role.Tab,
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { onSelectItem(item) }
                                            )
                                            .padding(start = 7.dp * scale, end = 17.dp * scale),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(46.dp * scale), contentAlignment = Alignment.Center) {
                                            RailIcon(item, scale, tint)
                                        }
                                        RailText(item.label, 20f, scale, if (highlighted) FontWeight.SemiBold else FontWeight.Medium, tint, Modifier.padding(start = 5.dp * scale))
                                    }
                                    if (index != items.lastIndex) {
                                        Spacer(Modifier.height(if (item.platform == null) gap else platformGap))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = expanded && profilesOpen,
            enter = fadeIn(tween(180, delayMillis = 45)) +
                scaleIn(tween(265, easing = RailEase), initialScale = 0.86f, transformOrigin = anchor),
            exit = fadeOut(tween(150)) +
                scaleOut(tween(190, easing = RailEase), targetScale = 0.9f, transformOrigin = anchor)
        ) {
            profilePicker()
        }
    }

    LaunchedEffect(expanded) {
        if (!expanded) focusedIndex = null
    }
}

@Composable
private fun RailIcon(item: RailItem, scale: Float, tint: Color, collapsed: Boolean = false) {
    if (item.platform != null) {
        AsyncImage(item.platform.railArt, null, Modifier.size(33.dp * scale), contentScale = ContentScale.Fit)
        return
    }
    val size = if (item.icon == R.drawable.bp_rail_library && !collapsed) 22 else 26
    Icon(painterResource(item.icon), null, Modifier.size(size.dp * scale), tint = tint)
}

@Composable
private fun RailProfile(
    profileName: String,
    avatar: String?,
    scale: Float,
    modifier: Modifier,
    expanded: Boolean,
    onFocused: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val switchProfileLabel = stringResource(R.string.bp_rail_switch_profile)
    val context = LocalContext.current
    val clock = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    var time by remember(clock) { mutableStateOf(clock.format(Date())) }
    LaunchedEffect(clock) {
        while (true) {
            time = clock.format(Date())
            delay(1000L * (60 - System.currentTimeMillis() / 1000L % 60))
        }
    }
    Row(
        modifier.focusProperties { canFocus = expanded }
            .onFocusChanged {
                focused = it.isFocused
                onFocused(it.isFocused)
            }
            .semantics { contentDescription = switchProfileLabel }
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent, CircleShape)
            .clickable(
                enabled = expanded,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 8.dp * scale, end = 12.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            Modifier.size(50.dp * scale).shadow(6.dp * scale, CircleShape).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF9A9A9A), Color(0xFF707070)))),
            contentAlignment = Alignment.Center
        ) {
            RailText(profileName.take(1).uppercase(), 14f, scale, FontWeight.ExtraBold, Color.White.copy(alpha = 0.94f))
            if (avatar != null) AsyncImage(profileAvatarImageModel(avatar), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        RailText(
            profileName, 19f, scale, FontWeight.Medium, Color.White.copy(alpha = if (focused) 1f else 0.78f),
            Modifier.weight(1f).padding(start = 11.dp * scale, end = 4.dp * scale)
        )
        RailText(time, 18f, scale, FontWeight.Medium, Color.White.copy(alpha = 0.48f))
    }
}

@Composable
private fun RailText(
    text: String,
    size: Float,
    scale: Float,
    weight: FontWeight,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text, modifier, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFamily = InterFamily, fontSize = (size * scale).sp, fontWeight = weight)
    )
}
