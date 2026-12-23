package com.nuvio.tv.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.bigPictureRailFocusTarget
import com.nuvio.tv.data.mediaserver.ServerCatalog
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.ModernPayload

// Fractions measured against the 1920 × 1080 reference. The adjacent pages
// share the height of the selected page, with just their inner edges showing.
private const val PAGE_GUTTER = 0.0625f
private const val PAGE_TOP = 0.035f
private const val PAGE_GAP = 0.020f
internal const val SHELF_PAGE_STRIDE = 1f - 2f * PAGE_GUTTER + PAGE_GAP
internal const val SHELF_OPEN_MS = 340
internal const val SHELF_CLOSE_MS = 300
internal const val SHELF_STEP_MS = 330
internal val shelfMotionEasing = CubicBezierEasing(0.21f, 0.72f, 0.25f, 1f)

internal data class HomeShelfCard(
    val key: String,
    val title: String,
    val artwork: String?,
    val backdrop: String?,
    val frame: Rect?,
    val item: ModernPayload.Catalog
) {
    fun route(sessionId: Int, index: Int) = Screen.Detail.createRoute(
        item.itemId, item.itemType, item.addonBaseUrl,
        heroBackdropUrl = backdrop,
        shelfSession = sessionId,
        shelfIndex = index
    )

    companion object {
        fun fromCatalog(card: ModernCarouselItem, artwork: String?, frame: Rect?): HomeShelfCard? {
            val item = card.payload as? ModernPayload.Catalog ?: return null
            if (ServerCatalog.isCollection(item.itemId, item.itemType)) return null
            val backdrop = card.heroPreview.backdrop
                ?.takeUnless { it.isBlank() || it.isPlaceholder() } ?: artwork
            return HomeShelfCard(card.key, card.title, artwork, backdrop, frame, item)
        }
    }
}

internal data class HomeShelfSelection(
    val rowKey: String,
    val cardKey: String,
    val cards: List<HomeShelfCard>
)

internal data class HomeShelfReturn(val rowKey: String, val cardKey: String)

internal class HomeShelfSession(val id: Int, val selection: HomeShelfSelection, val firstIndex: Int) {
    var opening = true
    var closingEntry by mutableStateOf<String?>(null)
}

internal class HomeShelfNavigation(private val openDetail: (String) -> Unit) {
    var session: HomeShelfSession? = null
        private set
    private var nextSession = 0
    var returnSelection by mutableStateOf<HomeShelfReturn?>(null)
        private set

    fun open(selection: HomeShelfSelection): Boolean {
        val index = selection.cards.indexOfFirst { it.key == selection.cardKey }
        val card = selection.cards.getOrNull(index) ?: return false
        if (card.frame?.let { it.width > 0f && it.height > 0f } != true) return false
        val active = HomeShelfSession(++nextSession, selection, index)
        session = active
        returnSelection = null
        openDetail(card.route(active.id, index))
        return true
    }

    fun returningTo(session: HomeShelfSession, card: HomeShelfCard) {
        returnSelection = HomeShelfReturn(session.selection.rowKey, card.key)
    }

    fun consumeReturn(target: HomeShelfReturn) {
        if (returnSelection == target) {
            returnSelection = null
            session = null
        }
    }
}

internal val LocalHomeShelfNavigation = staticCompositionLocalOf<HomeShelfNavigation?> { null }

@Composable
internal fun AnimatedVisibilityScope.HomeShelfPage(
    session: HomeShelfSession,
    index: Int,
    entryId: String,
    expanded: Boolean,
    artworkReady: Boolean,
    onExpand: () -> Unit,
    onStep: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val cards = session.selection.cards
    val selected = cards[index]
    val enteringFromHome = remember(entryId) { session.opening && session.firstIndex == index }
    val closingToHome = session.closingEntry == entryId
    val progress by transition.animateFloat(
        transitionSpec = {
            tween(
                if (targetState == EnterExitState.PostExit) SHELF_CLOSE_MS else SHELF_OPEN_MS,
                easing = shelfMotionEasing
            )
        },
        label = "Shelf card to detail"
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> if (enteringFromHome) 0f else 1f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (closingToHome) 0f else 1f
        }
    }
    LaunchedEffect(transition.currentState) {
        if (transition.currentState == EnterExitState.Visible) session.opening = false
    }

    val expansion by animateFloatAsState(
        if (expanded) 1f else 0f,
        tween(330, easing = shelfMotionEasing),
        label = "Expand shelf detail"
    )
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }
    val focus = remember { FocusRequester() }
    val openRail = LocalBigPictureOpenRail.current
    val context = LocalContext.current
    LaunchedEffect(expanded, entryId) {
        if (!expanded) focus.requestFocusAfterFrames()
    }

    val origin = selected.frame?.takeIf { it.width > 0f && it.height > 0f }
    val showingEntryArtwork = origin != null && (
        closingToHome || (enteringFromHome && transition.currentState == EnterExitState.PreEnter)
    )
    Box(Modifier.fillMaxSize().onGloballyPositioned { windowOrigin = it.positionInWindow() }) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress }
            .background(Color(0xFF292C2D)))
        for (side in listOf(-1, 1)) {
            val neighbor = cards.getOrNull(index + side) ?: continue
            val preview = remember(context, neighbor.backdrop) {
                ImageRequest.Builder(context).data(neighbor.backdrop).size(960, 540).crossfade(false).build()
            }
            AsyncImage(
                model = preview,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val sideDistance = SHELF_PAGE_STRIDE + expansion * PAGE_GUTTER
                    scaleX = 1f - 2f * PAGE_GUTTER
                    scaleY = 1f - PAGE_TOP
                    translationX = side * size.width * sideDistance
                    translationY = size.height * PAGE_TOP / 2f
                    alpha = 0.58f * progress * (1f - expansion)
                    shape = RoundedCornerShape(16.dp)
                    clip = true
                },
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val inset = 1f - expansion
                val destination = Rect(
                    size.width * PAGE_GUTTER * inset, size.height * PAGE_TOP * inset,
                    size.width * (1f - PAGE_GUTTER * inset), size.height
                )
                val source = origin?.translate(-windowOrigin) ?: destination
                val frame = lerp(source, destination, progress)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = frame.width / size.width
                scaleY = frame.height / size.height
                translationX = frame.left
                translationY = frame.top
                alpha = if (origin == null) progress else 1f
                shape = RoundedCornerShape((16.dp * inset).coerceAtLeast(0.dp))
                clip = true
            }.background(Color.Black)
        ) {
            if (!artworkReady) {
                AsyncImage(
                    model = selected.backdrop,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(Modifier.fillMaxSize().then(if (expanded) Modifier else Modifier.clearAndSetSemantics {})) {
                content()
            }
            if (showingEntryArtwork) {
                val artwork = selected.artwork
                val poster = remember(context, artwork) {
                    ImageRequest.Builder(context).data(artwork).crossfade(false).build()
                }
                if (artwork != null) {
                    AsyncImage(
                        model = poster,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = (1f - progress * 1.9f).coerceIn(0f, 1f)
                            // Cancel the non-uniform scale of the moving frame so
                            // the poster is cropped, rather than stretched into a landscape.
                            val inset = 1f - expansion
                            val sx = (origin?.width?.div(size.width) ?: 1f) * (1f - progress) +
                                (1f - 2f * PAGE_GUTTER * inset) * progress
                            val sy = (origin?.height?.div(size.height) ?: 1f) * (1f - progress) +
                                (1f - PAGE_TOP * inset) * progress
                            scaleX = maxOf(1f, sy / sx)
                            scaleY = maxOf(1f, sx / sy)
                        },
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        // The detail stays mounted under this focus target. Expanding it just
        // hands focus to the existing actions; it never navigates a second time.
        if (!expanded && !closingToHome) {
            Box(
                Modifier.fillMaxSize().bigPictureRailFocusTarget(focus)
                    .onPreviewKeyEvent { event ->
                        val step = when (event.key) {
                            Key.DirectionLeft -> -1
                            Key.DirectionRight -> 1
                            else -> 0
                        }
                        when {
                            step != 0 -> {
                                if (event.type == KeyEventType.KeyDown) {
                                    if (step == -1 && index == 0) openRail() else onStep(step)
                                }
                                true
                            }
                            event.key == Key.DirectionDown -> {
                                if (event.type == KeyEventType.KeyUp) onExpand()
                                true
                            }
                            event.key == Key.DirectionUp -> true
                            else -> false
                        }
                    }
                    .semantics { contentDescription = selected.title }
                    .clickable(role = Role.Button, onClick = onExpand)
            )
        }
    }
}
