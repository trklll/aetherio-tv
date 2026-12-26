package com.nuvio.tv.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.asPainter
import androidx.compose.foundation.Image
import com.nuvio.tv.LocalBigPictureOpenRail
import com.nuvio.tv.bigPictureRailFocusTarget
import com.nuvio.tv.data.mediaserver.ServerCatalog
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.components.DetailArtworkPlaceholder
import com.nuvio.tv.ui.components.DetailEntryArtwork
import com.nuvio.tv.ui.components.rememberDetailArtworkTint
import androidx.compose.ui.graphics.Color
import com.nuvio.tv.ui.screens.detail.requestFocusAfterFrames
import com.nuvio.tv.ui.screens.home.ModernCarouselItem
import com.nuvio.tv.ui.screens.home.ModernPayload
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

private const val PAGE_GUTTER = 0.0625f
private const val PAGE_TOP = 0.035f
private const val PAGE_GAP = 0.02f
private const val NEIGHBOR_ALPHA = 0.65f
private const val NEIGHBOR_HANDOFF_START = 0.88f
private const val NEIGHBOR_HANDOFF_END = 0.98f
internal const val SHELF_PAGE_STRIDE = 1f - 2f * PAGE_GUTTER + PAGE_GAP
internal const val SHELF_STEP_MS = 460
internal val shelfMotionEasing = CubicBezierEasing(0.16f, 0.67f, 0.26f, 1f)
internal val shelfBackground = DetailArtworkPlaceholder

private object ReferenceMotionScale : MotionDurationScale {
    override val scaleFactor = 1f
}

private suspend fun withShelfMotion(block: suspend () -> Unit) {
    // Keep the measured timings on TVs running at 0.5×, while respecting disabled animation.
    val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    if (scale > 0f && scale < 1f) {
        withContext(ReferenceMotionScale) { block() }
    } else {
        block()
    }
}

internal data class HomeShelfCard(
    val key: String,
    val title: String,
    val artwork: String?,
    val backdrop: String?,
    val frame: Rect?,
    val itemId: String,
    val itemType: String,
    val addonBaseUrl: String?,
    val platformId: String? = null
) {
    fun route(sessionId: Int, index: Int) = Screen.Detail.createRoute(
        itemId, itemType, addonBaseUrl,
        heroBackdropUrl = backdrop,
        platformId = platformId,
        shelfSession = sessionId,
        shelfIndex = index
    )

    companion object {
        fun fromPreview(
            item: MetaPreview, key: String, artwork: String?, frame: Rect?, platformId: String? = null
        ): HomeShelfCard? {
            if (ServerCatalog.isCollection(item.id, item.apiType)) return null
            return HomeShelfCard(
                key, item.name, artwork, item.backdropUrl ?: artwork, frame,
                item.id, item.apiType, item.sourceAddonBaseUrl, platformId
            )
        }

        fun fromCatalog(card: ModernCarouselItem, artwork: String?, frame: Rect?): HomeShelfCard? {
            val item = card.payload as? ModernPayload.Catalog ?: return null
            if (ServerCatalog.isCollection(item.itemId, item.itemType)) return null
            val backdrop = card.heroPreview.backdrop
                ?.takeUnless { it.isBlank() || it.isPlaceholder() } ?: artwork
            return HomeShelfCard(
                card.key, card.title, artwork, backdrop, frame, item.itemId, item.itemType, item.addonBaseUrl
            )
        }
    }
}

internal data class HomeShelfSelection(
    val rowKey: String,
    val cardKey: String,
    val cards: List<HomeShelfCard>
)

internal data class HomeShelfReturn(val rowKey: String, val cardKey: String)

internal class HomeShelfSession(val id: Int, val sourceRoute: String, val selection: HomeShelfSelection) {
    var stepDirection = 0
    var focusedIndex by mutableIntStateOf(-1)
    private val backdropOrder = LinkedHashSet<Int>()
    val backdrops = mutableStateMapOf<Int, ShelfBackdrop>()

    fun cacheBackdrop(index: Int, backdrop: ShelfBackdrop) {
        backdropOrder.remove(index)
        backdropOrder.add(index)
        backdrops[index] = backdrop

        // The outgoing detail becomes one of the focused panel's neighbors. Keep all
        // three visible backdrops alive while prefetch fills the rest of the cache.
        if (backdropOrder.size > 9) {
            val count = selection.cards.size
            val left = wrappedShelfIndex(focusedIndex, -1, count)
            val right = wrappedShelfIndex(focusedIndex, 1, count)
            val oldest = backdropOrder.first { it != focusedIndex && it != left && it != right }
            backdropOrder.remove(oldest)
            backdrops.remove(oldest)
        }
    }
}

internal fun wrappedShelfIndex(index: Int, step: Int, count: Int): Int? =
    if (count > 1) (index + step).mod(count) else null

internal data class HomeShelfHandoff(
    val session: HomeShelfSession,
    val index: Int,
    val opening: Boolean
)

internal class HomeShelfNavigation(
    private val sourceRoute: () -> String?,
    private val openDetail: (String) -> Unit,
    private val popDetail: () -> Unit
) {
    var session by mutableStateOf<HomeShelfSession?>(null)
        private set
    private var nextSession = 0
    var handoff by mutableStateOf<HomeShelfHandoff?>(null)
        private set
    var pageReady by mutableStateOf(false)
        private set
    var returnSelection by mutableStateOf<HomeShelfReturn?>(null)
        private set
    var returnFrame by mutableStateOf<Rect?>(null)
        private set

    fun open(selection: HomeShelfSelection): Boolean {
        if (handoff != null) return true
        val index = selection.cards.indexOfFirst { it.key == selection.cardKey }
        val card = selection.cards.getOrNull(index) ?: return false
        if (card.frame?.let { it.width > 0f && it.height > 0f } != true) return false
        val source = sourceRoute() ?: return false
        val active = HomeShelfSession(++nextSession, source, selection)
        session = active
        returnSelection = null
        returnFrame = null
        pageReady = false
        handoff = HomeShelfHandoff(active, index, opening = true)
        return true
    }

    fun mountPage(motion: HomeShelfHandoff) {
        motion.session.focusedIndex = motion.index
        openDetail(motion.session.selection.cards[motion.index].route(motion.session.id, motion.index))
    }

    fun markPageReady(active: HomeShelfSession, index: Int) {
        if (handoff?.session === active && handoff?.index == index) pageReady = true
    }

    fun close(active: HomeShelfSession, index: Int) {
        if (handoff != null) return
        handoff = HomeShelfHandoff(active, index, opening = false)
    }

    fun returnHome(motion: HomeShelfHandoff) {
        val selection = motion.session.selection
        returnSelection = HomeShelfReturn(selection.rowKey, selection.cards[motion.index].key)
        popDetail()
    }

    fun updateReturnFrame(rowKey: String, cardKey: String, frame: Rect) {
        val motion = handoff?.takeUnless { it.opening } ?: return
        val selection = motion.session.selection
        if (selection.rowKey == rowKey && selection.cards[motion.index].key == cardKey &&
            frame.width > 0f && frame.height > 0f
        ) returnFrame = frame
    }

    fun consumeReturn(target: HomeShelfReturn) {
        if (returnSelection == target) returnSelection = null
    }

    fun finish(motion: HomeShelfHandoff) {
        if (handoff != motion) return
        handoff = null
        if (!motion.opening || motion.session.focusedIndex < 0) session = null
    }
}

internal val LocalHomeShelfNavigation = staticCompositionLocalOf<HomeShelfNavigation?> { null }
internal val LocalReportShelfHandoff = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

private fun panelFrame(width: Float, height: Float, expansion: Float = 0f): Rect {
    val inset = 1f - expansion
    return Rect(width * PAGE_GUTTER * inset, height * PAGE_TOP * inset, width * (1f - PAGE_GUTTER * inset), height)
}

// Measure the page to the window it occupies. Images crop via ContentScale.Crop,
// and text and controls are laid out in native pixels rather than scaled on either axis.
private fun Modifier.shelfFrame(frame: (Float, Float) -> Rect): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val bounds = frame(width.toFloat(), height.toFloat())
    val child = measurable.measure(
        Constraints.fixed(bounds.width.roundToInt().coerceAtLeast(1), bounds.height.roundToInt().coerceAtLeast(1))
    )
    layout(width, height) {
        child.place(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}

@Composable
private fun shelfTint(card: HomeShelfCard, resolvedBackdrop: String? = null): Color =
    DetailEntryArtwork.color(resolvedBackdrop) ?: DetailEntryArtwork.color(card.backdrop)
        ?: DetailEntryArtwork.color(card.artwork) ?: shelfBackground

@Composable
private fun ShelfArtwork(backdrop: ShelfBackdrop?, modifier: Modifier = Modifier) {
    var displayed by remember { mutableStateOf(backdrop) }
    var incoming by remember { mutableStateOf<ShelfBackdrop?>(null) }
    val opacity = remember { Animatable(1f) }
    LaunchedEffect(backdrop) {
        val next = backdrop ?: return@LaunchedEffect
        if (displayed == null || displayed?.url == next.url) {
            displayed = next
            incoming = null
        } else {
            opacity.snapTo(0f)
            incoming = next
            withShelfMotion { opacity.animateTo(1f, tween(190, easing = shelfMotionEasing)) }
            displayed = next
            incoming = null
        }
    }
    val context = LocalContext.current
    Box(modifier) {
        displayed?.let {
            val painter = remember(it.image, context) { it.image.asPainter(context) }
            Image(painter, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        incoming?.let {
            val painter = remember(it.image, context) { it.image.asPainter(context) }
            Image(painter, null, Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value }, contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun ShelfNeighbors(
    session: HomeShelfSession,
    index: Int,
    progress: () -> Float,
    expansion: () -> Float,
    visibleSide: Int = 0,
    replacingSide: Int = 0,
    replacementProgress: () -> Float = { 1f }
) {
    val cards = session.selection.cards
    for (side in listOf(-1, 1)) {
        if (visibleSide != 0 && side != visibleSide) continue
        val neighborIndex = wrappedShelfIndex(index, side, cards.size) ?: continue
        val neighbor = cards[neighborIndex]
        val backdrop = session.backdrops[neighborIndex]
        val tint = shelfTint(neighbor, backdrop?.url)
        val replacing = side == replacingSide
        Box(
            Modifier.shelfFrame { width, height ->
                val reveal = progress()
                val offset = width * side * (SHELF_PAGE_STRIDE + (1f - reveal + expansion()) * PAGE_GUTTER)
                panelFrame(width, height).translate(offset, 0f)
            }.graphicsLayer {
                alpha = if (replacing) {
                    val handoff = (replacementProgress() - NEIGHBOR_HANDOFF_START) /
                        (NEIGHBOR_HANDOFF_END - NEIGHBOR_HANDOFF_START)
                    handoff.coerceIn(0f, 1f) * (1f - expansion())
                } else {
                    NEIGHBOR_ALPHA * progress() * (1f - expansion())
                }
            }.clip(RoundedCornerShape(14.dp)).drawBehind { drawRect(tint) }
        ) {
            ShelfArtwork(backdrop, Modifier.fillMaxSize())
            if (replacing) {
                // Match the regular preview's brightness without compositing two translucent
                // copies of the same artwork over each other during the handoff.
                Box(Modifier.fillMaxSize().background(shelfBackground.copy(alpha = 1f - NEIGHBOR_ALPHA)))
            }
        }
    }
}

@Composable
internal fun HomeShelfHandoffLayer(navigation: HomeShelfNavigation) {
    val motion = navigation.handoff ?: return
    val cards = motion.session.selection.cards
    val card = cards[motion.index]
    val backdrop = motion.session.backdrops[motion.index].takeUnless { motion.opening }
    val tint = rememberDetailArtworkTint(backdrop?.url ?: card.backdrop, card.artwork)
    val progress = remember(motion) { Animatable(if (motion.opening) 0f else 1f) }
    val opacity = remember(motion) { Animatable(if (motion.opening) 1f else 0f) }
    var originInWindow by remember(motion) { mutableStateOf(Offset.Zero) }
    var destinationCard by remember(motion) { mutableStateOf(card.frame) }
    var mounted by remember(motion) { mutableStateOf(!motion.opening) }
    var reversing by remember(motion) { mutableStateOf(false) }

    BackHandler {
        if (motion.opening && !mounted) reversing = true
    }
    LaunchedEffect(motion, reversing) {
        withFrameNanos { }
        if (reversing) {
            withShelfMotion { progress.animateTo(0f, tween(390, easing = shelfMotionEasing)) }
        } else if (motion.opening) {
            withShelfMotion { progress.animateTo(1f, tween(620, easing = shelfMotionEasing)) }
            mounted = true
            navigation.mountPage(motion)
            withTimeoutOrNull(1000) { snapshotFlow { navigation.pageReady }.first { it } }
            withShelfMotion { opacity.animateTo(0f, tween(160, easing = shelfMotionEasing)) }
        } else {
            withShelfMotion { opacity.animateTo(1f, tween(120, easing = shelfMotionEasing)) }
            navigation.returnHome(motion)
            withFrameNanos { }
            withFrameNanos { }
            destinationCard = navigation.returnFrame ?: card.frame
            withShelfMotion { progress.animateTo(0f, tween(480, easing = shelfMotionEasing)) }
        }
        navigation.finish(motion)
    }

    val neighborsReveal = { ((progress.value - 0.71f) / 0.29f).coerceIn(0f, 1f) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { originInWindow = it.positionInWindow() }
        .graphicsLayer { alpha = opacity.value }) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value }
            .background(shelfBackground))
        ShelfNeighbors(motion.session, motion.index, progress = neighborsReveal, expansion = { 0f })
        Box(
            Modifier.shelfFrame { width, height ->
                val panel = panelFrame(width, height)
                val anchor = destinationCard?.translate(-originInWindow)
                    ?: panel.deflate(width * 0.11f)
                lerp(anchor, panel, progress.value)
            }.graphicsLayer {
                if (destinationCard == null) alpha = progress.value
            }.clip(RoundedCornerShape(14.dp)).drawBehind { drawRect(tint.value) }
        ) {
            ShelfArtwork(backdrop, Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun HomeShelfPage(
    session: HomeShelfSession,
    index: Int,
    expanded: Boolean,
    stepDirection: Int,
    showLiveDetail: Boolean,
    outgoing: Boolean,
    exitProgress: State<Float>,
    enterProgress: State<Float>,
    onExpand: () -> Unit,
    onStep: (Int) -> Unit,
    content: @Composable () -> Unit
) {
    val cards = session.selection.cards
    val selected = cards[index]
    val backdrop = session.backdrops[index]
    val tint = if (showLiveDetail) rememberDetailArtworkTint(backdrop?.url ?: selected.backdrop, selected.artwork).value
        else shelfTint(selected, backdrop?.url)
    val expansion = remember { Animatable(if (expanded) 1f else 0f) }
    val focus = remember { FocusRequester() }
    val openRail = LocalBigPictureOpenRail.current
    LaunchedEffect(expanded, outgoing) {
        if (!expanded && !outgoing) focus.requestFocusAfterFrames(frames = 1)
    }
    LaunchedEffect(expanded, expansion) {
        withShelfMotion {
            expansion.animateTo(if (expanded) 1f else 0f, tween(420, easing = shelfMotionEasing))
        }
    }
    Box(Modifier.fillMaxSize()) {
        ShelfNeighbors(
            session, index,
            progress = { 1f },
            expansion = { expansion.value },
            visibleSide = if (outgoing) -stepDirection else 0,
            replacingSide = if (outgoing) 0 else -stepDirection,
            replacementProgress = { enterProgress.value }
        )
        Box(Modifier.shelfFrame { width, height -> panelFrame(width, height, expansion.value) }
            .graphicsLayer {
                clip = expansion.value < 1f
                shape = RoundedCornerShape(14.dp * (1f - expansion.value))
                alpha = 1f - (1f - NEIGHBOR_ALPHA) * exitProgress.value
            }.drawBehind { drawRect(tint) }
        ) {
            // Keep the panel artwork separate from the live detail. When the destination
            // is disposed, its neighbor preview still reads this same decoded artwork.
            if (backdrop == null && stepDirection != 0) {
                Text(
                    selected.title,
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 28.sp
                )
            }
            ShelfArtwork(backdrop, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { if (outgoing) alpha = 1f - exitProgress.value }
                    .focusProperties { onEnter = { if (!expanded) cancelFocusChange() } }
                    .focusGroup()
                    .then(if (expanded) Modifier else Modifier.clearAndSetSemantics {})
            ) {
                content()
            }
        }

        // Keep the outgoing focus target attached until the incoming page takes focus.
        if (!expanded) {
            Box(
                Modifier.fillMaxSize().bigPictureRailFocusTarget(focus)
                    .onPreviewKeyEvent { event ->
                        when (event.key) {
                            Key.DirectionLeft, Key.DirectionRight -> {
                                if (!outgoing && event.type == KeyEventType.KeyDown) {
                                    val step = if (event.key == Key.DirectionLeft) -1 else 1
                                    if (event.nativeKeyEvent.repeatCount == 0) {
                                        if (cards.size == 1 && step < 0) openRail() else onStep(step)
                                    }
                                }
                                true
                            }
                            Key.DirectionUp, Key.DirectionDown -> {
                                if (!outgoing && event.type == KeyEventType.KeyUp) onExpand()
                                true
                            }
                            else -> false
                        }
                    }
                    .semantics { contentDescription = selected.title }
                    .clickable(role = Role.Button) { if (!outgoing) onExpand() }
            )
        }
    }
}
