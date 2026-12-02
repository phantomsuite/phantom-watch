package dev.phantomwatch.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import dev.phantomwatch.R
import dev.phantomwatch.core.AppLog
import dev.phantomwatch.player.ClipCache
import dev.phantomwatch.player.ClipResolver
import dev.phantomwatch.player.Preview
import dev.phantomwatch.player.TrailerAudio
import dev.phantomwatch.player.TrailerCache
import dev.phantomwatch.player.TrailerBridge
import dev.phantomwatch.player.loadControl
import dev.phantomwatch.player.playerClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// poster shows while it resolves or if youtube refuses
@Composable
internal fun TrailerHero(
    preview: Preview,
    poster: String?,
    modifier: Modifier = Modifier,
    onSurface: (TextureView?) -> Unit = {},
    audio: TrailerAudio? = null,
    fit: Boolean = false,
) {
    val chrome = LocalTrailerChrome.current
    val ctx = LocalContext.current
    val feed = preview is Preview.Reel
    var stream by remember(preview.key) { mutableStateOf<Resolved?>(null) }
    var muted by remember { mutableStateOf(false) }
    var paused by remember(preview.key) { mutableStateOf(false) }
    var started by remember(preview.key) { mutableStateOf(false) }
    var buffering by remember(preview.key) { mutableStateOf(true) }
    var pos by remember(preview.key) { mutableStateOf(0L) }
    // read inside draw scope only so a frame tick repaints bar without recomposing
    val frac = remember(preview.key) { mutableFloatStateOf(0f) }
    // prewarmed clip only needs enough lead to start on swipe, rest gets stolen
    // from the clip actually playing
    val exo = remember(preview.key) {
        val b = if (audio != null) ExoPlayer.Builder(ctx, audio.renderers(ctx)) else ExoPlayer.Builder(ctx)
        val cap = if (chrome.prewarm) 12_000 else 30_000
        b.setLoadControl(loadControl(cap, startMs = 800, minBufferMs = cap))
            .build().also { AppLog.d("trailer make ${preview.key} ${System.identityHashCode(it)}") }
    }
    val fade by animateFloatAsState(if (started) 1f else 0f, label = "trailerFade")

    fun toggle() {
        if (exo.playWhenReady) exo.pause() else exo.play()
        paused = !exo.playWhenReady
    }

    DisposableEffect(preview.key) {
        val l = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                started = true
            }

            override fun onPlayerError(error: PlaybackException) {
                AppLog.d("trailer err ${error.errorCodeName} ${error.message}")
                AppLog.d("trailer cause ${error.cause?.stackTraceToString()?.take(1200)}")
            }

            override fun onPlaybackStateChanged(state: Int) {
                AppLog.d("trailer state $state")
            }
        }
        exo.addListener(l)
        onDispose {
            exo.removeListener(l)
            AppLog.d("trailer release ${preview.key}")
            exo.release()
            onSurface(null)
        }
    }
    LaunchedEffect(preview) {
        stream = when (preview) {
            is Preview.Reel ->
                ClipResolver.episode(preview.dramaId, preview.episode)?.let { Resolved.Hls(it, true) }
            is Preview.YouTube -> {
                TrailerBridge.warm()
                TrailerBridge.resolve(preview.videoId)?.let { r ->
                    when {
                        r.hls != null -> Resolved.Hls(r.hls, true)
                        r.video != null && r.audio != null -> Resolved.Split(r.video, r.audio)
                        else -> null
                    }
                }
            }
        }
    }
    // keyed on url, same stream twice must not reload source while playing
    LaunchedEffect(stream) {
        val s = stream ?: return@LaunchedEffect
        AppLog.d("trailer src ${if (s is Resolved.Hls) "hls" else "adaptive"} audio=${audio != null}")
        exo.setMediaSource(source(ctx, s, feed))
        exo.volume = if (muted || chrome.prewarm) 0f else 1f
        exo.repeatMode = Player.REPEAT_MODE_ONE
        exo.playWhenReady = !chrome.prewarm
        exo.prepare()
    }
    LaunchedEffect(stream) {
        while (isActive) {
            pos = exo.currentPosition.coerceAtLeast(0)
            buffering = exo.playbackState == Player.STATE_BUFFERING || exo.playbackState == Player.STATE_IDLE
            delay(250)
        }
    }
    LaunchedEffect(stream) {
        while (isActive) {
            withFrameNanos { }
            val d = exo.duration
            if (d > 0) frac.floatValue = (exo.currentPosition.toFloat() / d).coerceIn(0f, 1f)
        }
    }
    LaunchedEffect(muted) {
        exo.volume = if (muted || chrome.prewarm) 0f else 1f
    }
    // buffered clip takes over when swipe lands on it
    LaunchedEffect(chrome.prewarm, chrome.paused, stream) {
        if (stream == null) return@LaunchedEffect
        exo.volume = if (muted || chrome.prewarm) 0f else 1f
        exo.playWhenReady = !chrome.prewarm && !chrome.paused
    }

    Box(modifier) {
        if (poster != null && !(fit && started)) {
            AsyncImage(model = poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(if (fit) Color.Black else SurfaceColor))
        }
        if (stream != null) {
            AndroidView(
                factory = { c ->
                    val v = LayoutInflater.from(c).inflate(R.layout.trailer_view, null) as PlayerView
                    v.player = exo
                    onSurface(v.videoSurfaceView as? TextureView)
                    v
                },
                update = { v ->
                    v.player = exo
                    v.resizeMode = if (fit) AspectRatioFrameLayout.RESIZE_MODE_FIT else AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                },
                modifier = Modifier.fillMaxSize().alpha(fade),
            )
        }
        Box(Modifier.fillMaxSize().pointerInput(stream) {
            detectTapGestures { if (stream != null) toggle() }
        })
        if (stream != null && buffering && poster == null) {
            CircularProgressIndicator(
                color = Cyan,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(40.dp),
            )
        }
        if (stream != null && paused && !buffering) {
            Box(
                Modifier.align(Alignment.Center).size(54.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = stringResource(R.string.common_play),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (stream != null) {
            IconButton(
                onClick = { muted = !muted },
                modifier = (if (chrome.muteBottom != null) {
                    Modifier.align(Alignment.BottomEnd).padding(end = chrome.muteEnd, bottom = chrome.muteBottom)
                } else {
                    Modifier.align(Alignment.TopEnd).padding(top = 12.dp + chrome.topInset, end = 12.dp)
                })
                    .size(34.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.42f)),
            ) {
                Icon(
                    painter = painterResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_on),
                    contentDescription = if (muted) stringResource(R.string.player_unmute) else stringResource(R.string.player_mute),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (chrome.progress && stream != null) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.62f)))
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp + chrome.bottomInset),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.weight(1f).height(3.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.26f))
                        .drawBehind {
                            val done = size.width * frac.floatValue
                            if (done <= 0f) return@drawBehind
                            drawRoundRect(
                                color = Color.White,
                                size = Size(done, size.height),
                                cornerRadius = CornerRadius(size.height / 2f),
                            )
                            drawCircle(Color.White, size.height * 1.7f, Offset(done, size.height / 2f))
                        },
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    playerClock(pos),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                )
            }
        }
    }
}

// youtube hands hls or split tracks, a reel is always one hls episode
private sealed interface Resolved {
    data class Hls(val url: String, val isHls: Boolean) : Resolved
    data class Split(val video: String, val audio: String) : Resolved
}

private fun source(ctx: Context, r: Resolved, feed: Boolean): MediaSource = when (r) {
    is Resolved.Split -> {
        val factory = ProgressiveMediaSource.Factory(TrailerCache.dataSource(ctx))
        MergingMediaSource(
            factory.createMediaSource(MediaItem.fromUri(r.video)),
            factory.createMediaSource(MediaItem.fromUri(r.audio)),
        )
    }
    is Resolved.Hls -> {
        val ds = if (feed) ClipCache.dataSource(ctx) else TrailerCache.dataSource(ctx)
        val item = MediaItem.Builder().setUri(r.url).apply {
            if (r.isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
        }.build()
        DefaultMediaSourceFactory(ds).createMediaSource(item)
    }
}
