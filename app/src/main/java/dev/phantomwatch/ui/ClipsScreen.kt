package dev.phantomwatch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.phantomwatch.R
import dev.phantomwatch.core.ioDispatcher
import dev.phantomwatch.player.Preview
import dev.phantomwatch.provider.DramaBear
import kotlinx.coroutines.withContext

private enum class ClipStage { Idle, Prewarm, Active }

private data class ClipFrame(val tabClear: Dp, val side: Dp)

private data class ClipState(val stage: ClipStage, val paused: Boolean)

// one player at a time, pager that composes player per page churns codec and stalls
@Composable
fun ClipsScreen(
    paused: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var dramas by remember { mutableStateOf<List<DramaBear.Drama>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    // picked episode stays on page until tab left
    val picked = remember { mutableStateMapOf<Int, Int>() }
    var sheet by remember { mutableStateOf<DramaBear.Drama?>(null) }
    val density = LocalDensity.current
    val dir = LocalLayoutDirection.current
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    // tab pill floats over feed at navBottom + 8 + 64 so chrome starts 16 above
    val tabClear = navBottom + 76.dp
    val side = with(density) {
        maxOf(WindowInsets.navigationBars.getRight(this, dir), WindowInsets.displayCutout.getRight(this, dir)).toDp()
    }
    val frame = ClipFrame(tabClear, side)

    LaunchedEffect(Unit) {
        dramas = withContext(ioDispatcher) { DramaBear.catalog() }
        loading = false
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        when {
            loading -> CircularProgressIndicator(color = Cyan, strokeWidth = 3.dp, modifier = Modifier.align(Alignment.Center).size(32.dp))
            dramas.isEmpty() -> Text(
                stringResource(R.string.clips_empty), color = Slate400, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
            else -> {
                val pager = rememberPagerState(pageCount = { dramas.size })
                val warm = pager.currentPage + 1
                VerticalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { page ->
                    val drama = dramas[page]
                    ClipPage(
                        drama = drama,
                        episode = picked[drama.id] ?: 1,
                        state = ClipState(
                            stage = when (page) {
                                pager.currentPage -> ClipStage.Active
                                warm -> ClipStage.Prewarm
                                else -> ClipStage.Idle
                            },
                            paused = paused,
                        ),
                        frame = frame,
                        onEpisodes = { sheet = drama },
                    )
                }
            }
        }
    }
    sheet?.let { drama ->
        EpisodesSheet(
            drama = drama,
            current = picked[drama.id] ?: 1,
            onPick = {
                picked[drama.id] = it
                sheet = null
            },
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun ClipPage(
    drama: DramaBear.Drama,
    episode: Int,
    state: ClipState,
    frame: ClipFrame,
    onEpisodes: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val reel = minOf(640.dp, maxHeight * 0.85f)
        Box(Modifier.align(Alignment.Center).width(reel).fillMaxHeight().clipToBounds()) {
            ClipVideo(drama, episode, state, frame)
            ClipOverlay(drama, episode, frame, onEpisodes)
        }
    }
}

@Composable
private fun ClipVideo(drama: DramaBear.Drama, episode: Int, state: ClipState, frame: ClipFrame) {
    if (state.stage != ClipStage.Idle) {
        CompositionLocalProvider(
            LocalTrailerChrome provides TrailerChrome(
                bottomInset = frame.tabClear,
                muteBottom = frame.tabClear + 132.dp,
                muteEnd = 42.dp + frame.side,
                prewarm = state.stage == ClipStage.Prewarm,
                paused = state.paused,
            ),
        ) {
            TrailerHero(
                preview = Preview.Reel(drama.id, episode),
                poster = drama.cover,
                modifier = Modifier.fillMaxSize(),
                fit = true,
            )
        }
    } else {
        AsyncImage(
            model = drama.cover, contentDescription = null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
    }
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.42f),
                0.22f to Color.Transparent,
                0.5f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.94f),
            ),
        ),
    )
}

@Composable
private fun BoxScope.ClipOverlay(
    drama: DramaBear.Drama,
    episode: Int,
    frame: ClipFrame,
    onEpisodes: () -> Unit,
) {
    Column(
        Modifier.align(Alignment.BottomStart)
            .padding(start = 16.dp, end = 108.dp + frame.side, bottom = frame.tabClear + 48.dp)
            .fillMaxWidth(),
    ) {
        Column(Modifier.clickable(onClick = onEpisodes)) {
            Text(
                drama.title, color = Color.White, fontSize = 23.sp, lineHeight = 27.sp,
                fontFamily = Lilita, fontWeight = FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.clips_episodes, episode, drama.eps.coerceAtLeast(1)),
                color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp,
                modifier = Modifier.padding(top = 7.dp),
            )
        }
    }
    ClipPoster(drama, frame, onEpisodes)
}

@Composable
private fun BoxScope.ClipPoster(drama: DramaBear.Drama, frame: ClipFrame, onEpisodes: () -> Unit) {
    AsyncImage(
        model = drama.cover, contentDescription = drama.title, contentScale = ContentScale.Crop,
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 15.dp + frame.side, bottom = frame.tabClear + 34.dp)
            .size(88.dp).clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            .clickable(onClick = onEpisodes),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EpisodesSheet(
    drama: DramaBear.Drama,
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Text(
            stringResource(R.string.player_episodes), color = Color.White, fontSize = 16.sp,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        ) {
            items(drama.eps.coerceAtLeast(1)) { i ->
                val n = i + 1
                val on = n == current
                Box(
                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (on) Cyan.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                        .border(1.dp, if (on) Cyan else Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .clickable { onPick(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$n", color = if (on) Color.White else Color.White.copy(alpha = 0.82f),
                        fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
