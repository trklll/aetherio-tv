@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import com.nuvio.tv.bigPictureRailFocusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.remote.api.TmdbDetailReview
import java.text.NumberFormat
import com.nuvio.tv.ui.components.NuvioLazyRow

private val reviewWhitespace = Regex("\\s+")

@Composable
internal fun DetailReviews(
    reviews: List<TmdbDetailReview>,
    listState: LazyListState,
    entryFocus: FocusRequester,
    upFocus: FocusRequester?,
    downFocus: FocusRequester?,
    onOpen: (String, FocusRequester) -> Unit,
    onRowFocusChanged: (Boolean) -> Unit = {}
) {
    val layout = currentBigPictureDetailLayout()
    var rowHasFocus by remember { mutableStateOf(false) }
    DetailRowTitle(stringResource(R.string.big_picture_detail_reviews), focused = rowHasFocus)
    Text(
        stringResource(R.string.big_picture_detail_reviews_subtitle),
        style = detailTextStyle(12, 16), color = Color.White.copy(alpha = 0.42f),
        modifier = Modifier.padding(start = layout.shelfGutter, top = layout.dp(6), bottom = layout.dp(12))
    )
    NuvioLazyRow(
        state = listState,
        modifier = Modifier.detailRowNavigation().onFocusChanged { state ->
            rowHasFocus = state.hasFocus
            onRowFocusChanged(state.hasFocus)
        },
        contentPadding = PaddingValues(horizontal = layout.shelfGutter, vertical = layout.dp(5)),
        horizontalArrangement = Arrangement.spacedBy(layout.shelfItemGap)
    ) {
        itemsIndexed(reviews, key = { _, review -> review.id }) { index, review ->
            val text = review.content.orEmpty().replace(reviewWhitespace, " ").trim()
            val focus = if (index == 0) entryFocus else remember(review.id) { FocusRequester() }
            Card(
                onClick = { onOpen(text, focus) },
                modifier = Modifier.width(layout.dp(320)).heightIn(min = layout.dp(144))
                    .bigPictureRailFocusTarget(focus)
                    .focusProperties {
                        if (upFocus != null) up = upFocus
                        if (downFocus != null) down = downFocus
                    },
                shape = CardDefaults.shape(RoundedCornerShape(layout.dp(14))),
                colors = CardDefaults.colors(
                    containerColor = Color.Black.copy(alpha = 0.65f),
                    focusedContainerColor = Color.Black.copy(alpha = 0.72f)
                ),
                scale = CardDefaults.scale(focusedScale = 1.05f)
            ) {
                Column(
                    Modifier.padding(layout.dp(16)), verticalArrangement = Arrangement.spacedBy(layout.dp(10))
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                review.authorDetails?.name?.takeIf(String::isNotBlank)
                                    ?: review.author?.takeIf(String::isNotBlank)
                                    ?: stringResource(R.string.big_picture_detail_review_author),
                                style = detailTextStyle(13, 17, FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            review.authorDetails?.username?.takeIf(String::isNotBlank)?.let {
                                Text(
                                    "@$it", style = detailTextStyle(11, 15),
                                    color = Color.White.copy(alpha = 0.36f), maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        review.authorDetails?.rating?.takeIf { it in 0f..10f }?.let {
                            val rating = NumberFormat.getNumberInstance().format(it)
                            Text(
                                "$rating/10", style = detailTextStyle(11, 15, FontWeight.SemiBold),
                                modifier = Modifier.background(Color.White.copy(alpha = 0.10f), CircleShape)
                                    .padding(horizontal = layout.dp(8), vertical = layout.dp(4)),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                    Text(
                        text, style = detailTextStyle(13, 19.5),
                        color = Color.White.copy(alpha = 0.66f), maxLines = 4, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(R.string.big_picture_detail_review_label),
                        style = detailTextStyle(11, 15, FontWeight.Medium), color = Color.White.copy(alpha = 0.38f)
                    )
                }
            }
        }
    }
}
