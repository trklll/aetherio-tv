@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.tv.material3.ExperimentalTvMaterial3Api::class
)

package com.nuvio.tv.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.nuvio.tv.bigPictureRailFocusTarget
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.domain.model.MetaCompany
import com.nuvio.tv.ui.components.NuvioLazyRow
import com.nuvio.tv.ui.components.contentRowTitleColor

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CompanyLogosSection(
    title: String,
    companies: List<MetaCompany>,
    listState: LazyListState,
    onCompanyClick: (MetaCompany) -> Unit = {},
    restoreCompanyId: Int? = null,
    restoreFocusToken: Int = 0,
    lastFocusedCompanyId: Int? = null,
    onLastFocusedCompanyIdChange: (Int) -> Unit = {},
    onRestoreFocusHandled: () -> Unit = {},
    upFocusRequester: FocusRequester? = null,
    sectionFocusRequester: FocusRequester? = null,
    windowResetKey: String? = null,
    modifier: Modifier = Modifier,
    downFocusRequester: FocusRequester? = null,
    allowHorizontalExit: Boolean = false,
    headerAlpha: () -> Float = { 1f },
    onRowFocusChanged: (Boolean) -> Unit = {}
) {
    if (companies.isEmpty()) return
    val layout = currentBigPictureDetailLayout()

    val companyWindowIds = remember(companies) { companies.map { companyWindowId(it) } }
    listState.keepDetailRowWindow(
        itemIds = companyWindowIds,
        lazyKeyAt = { index ->
            companies.getOrNull(index)?.let { companyLazyKey(title, index, it) }
        },
        resetKey = windowResetKey
    )
    val firstItemFocusRequester = remember { FocusRequester() }
    val restoreFocusRequester = remember { FocusRequester() }
    val itemFocusRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    val lastFocusedRequester = remember(lastFocusedCompanyId, companies, restoreCompanyId) {
        when {
            lastFocusedCompanyId == null -> firstItemFocusRequester
            lastFocusedCompanyId == restoreCompanyId -> restoreFocusRequester
            lastFocusedCompanyId == companies.firstOrNull()?.tmdbId -> firstItemFocusRequester
            else -> itemFocusRequesters.getOrPut(lastFocusedCompanyId) { FocusRequester() }
        }
    }
    LaunchedEffect(companies) {
        val validIds = companies.mapNotNullTo(mutableSetOf()) { it.tmdbId }
        itemFocusRequesters.keys.retainAll(validIds)
    }

    var holdRestoreScrollSuppress by remember { mutableStateOf(false) }
    var rowHasFocus by remember { mutableStateOf(false) }
    val suppressRestoreScroll =
        holdRestoreScrollSuppress || (restoreCompanyId != null && restoreFocusToken > 0)
    var restorePending by remember(restoreCompanyId, restoreFocusToken) {
        mutableStateOf(suppressRestoreScroll)
    }
    var placedFocused by remember(restoreCompanyId, restoreFocusToken) { mutableStateOf(false) }
    val restoreNoScrollResponder = remember {
        object : BringIntoViewResponder {
            override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
        }
    }
    LaunchedEffect(restoreCompanyId, restoreFocusToken) {
        if (restoreFocusToken <= 0 || restoreCompanyId == null) return@LaunchedEffect
        holdRestoreScrollSuppress = true
        restoreFocusRequester.requestFocusAfterFrames(frames = 0)
        holdRestoreScrollSuppress = false
    }

    Column(
        modifier = modifier
            .padding(vertical = layout.dp(12))
    ) {
        Text(
            title, color = contentRowTitleColor(rowHasFocus),
            style = detailTextStyle(19, 21, androidx.compose.ui.text.font.FontWeight.Bold),
            modifier = Modifier.padding(bottom = layout.dp(13)).graphicsLayer { alpha = headerAlpha() }
        )

        NuvioLazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (allowHorizontalExit) Modifier else Modifier.detailRowNavigation())
                .then(if (sectionFocusRequester != null) Modifier.focusRequester(sectionFocusRequester) else Modifier)
                .onFocusChanged { state ->
                    rowHasFocus = state.hasFocus
                    onRowFocusChanged(state.hasFocus)
                }
                .focusRestorer {
                    when {
                        restorePending -> restoreFocusRequester
                        else -> lastFocusedRequester
                    }
                }
                .focusGroup(),
            state = listState,
            contentPadding = PaddingValues(horizontal = layout.dp(7), vertical = layout.dp(7)),
            horizontalArrangement = Arrangement.spacedBy(layout.shelfItemGap)
        ) {
            itemsIndexed(
                items = companies,
                key = { index, company -> companyLazyKey(title, index, company) }
            ) { index, company ->
                val companyId = company.tmdbId
                val isRestoreTarget =
                    restoreFocusToken > 0 && companyId != null && companyId == restoreCompanyId
                val isFirstItem = index == 0
                val focusRequester = when {
                    isRestoreTarget -> restoreFocusRequester
                    isFirstItem -> firstItemFocusRequester
                    companyId != null -> remember(companyId) {
                        itemFocusRequesters.getOrPut(companyId) { FocusRequester() }
                    }
                    else -> null
                }
                Box(
                    modifier = if (isRestoreTarget && suppressRestoreScroll) {
                        Modifier.bringIntoViewResponder(restoreNoScrollResponder)
                            .onPlaced {
                                if (placedFocused) return@onPlaced
                                placedFocused = true
                                focusRequester?.let { runCatching { it.requestFocus() } }
                            }
                    } else {
                        Modifier
                    }
                ) {
                    CompanyLogoCard(
                        company = company,
                        focusRequester = focusRequester,
                        upFocusRequester = upFocusRequester,
                        downFocusRequester = downFocusRequester,
                        onFocused = {
                            companyId?.let(onLastFocusedCompanyIdChange)
                            if (isRestoreTarget) {
                                restorePending = false
                                onRestoreFocusHandled()
                            }
                        },
                        onClick = { onCompanyClick(company) }
                    )
                }
            }
        }
    }
}

private fun companyWindowId(company: MetaCompany): String =
    "${company.tmdbId ?: company.name}:${company.name}"

private fun companyLazyKey(title: String, index: Int, company: MetaCompany): String =
    "$title-$index-${company.name}-${company.logo.orEmpty()}"

@Composable
private fun CompanyLogoCard(
    company: MetaCompany,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val layout = currentBigPictureDetailLayout()
    val context = LocalContext.current
    val density = LocalDensity.current
    val logoWidthPx = with(density) { layout.dp(146).roundToPx() }
    val logoHeightPx = with(density) { layout.dp(60).roundToPx() }
    val logoModel = remember(context, company.logo, logoWidthPx, logoHeightPx) {
        company.logo?.let { logo ->
            ImageRequest.Builder(context)
                .data(logo)
                .size(width = logoWidthPx, height = logoHeightPx)
                .build()
        }
    }
    var logoLoadFailed by remember(company.logo) { mutableStateOf(false) }

    Card(
        onClick = {
            if (company.tmdbId != null) {
                onClick()
            }
        },
        modifier = Modifier
            .width(layout.dp(168))
            .bigPictureRailFocusTarget(focusRequester)
            .focusProperties { if (downFocusRequester != null) down = downFocusRequester }
            .onPreviewKeyEvent { event ->
                if (
                    upFocusRequester != null &&
                    event.type == KeyEventType.KeyDown &&
                    event.key == Key.DirectionUp
                ) {
                    upFocusRequester.requestFocus()
                } else {
                    false
                }
            }
            .onFocusChanged { state ->
                if (state.isFocused) onFocused()
            },
        shape = CardDefaults.shape(shape = RoundedCornerShape(layout.dp(14))),
        colors = CardDefaults.colors(
            containerColor = Color(0xFF29292D),
            focusedContainerColor = Color(0xFF55555C)
        ),
        border = CardDefaults.border(focusedBorder = Border.None),
        scale = CardDefaults.scale(focusedScale = 1.03f)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(layout.dp(10)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.fillMaxWidth().height(layout.dp(58))
                    .background(Color(0xFFF3F3F5), RoundedCornerShape(layout.dp(10))),
                contentAlignment = Alignment.Center
            ) {
                if (logoModel != null && !logoLoadFailed) {
                    AsyncImage(
                        model = logoModel,
                        contentDescription = null,
                        onError = { logoLoadFailed = true },
                        modifier = Modifier.fillMaxSize().padding(horizontal = layout.dp(14), vertical = layout.dp(9)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(company.name.take(1).uppercase(), color = Color(0xFF242428),
                        style = detailTextStyle(25, 28, androidx.compose.ui.text.font.FontWeight.SemiBold))
                }
            }
            Text(
                text = company.name,
                style = detailTextStyle(14, 16, androidx.compose.ui.text.font.FontWeight.Medium),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = layout.dp(8))
            )
        }
    }
}
