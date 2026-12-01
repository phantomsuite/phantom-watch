package dev.phantomwatch.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.coroutines.delay

val ReactionFiles = listOf("a110.json", "a189.json", "a139.json", "a006.json", "a071.json", "a045.json", "a049.json")

@Composable
fun ReactionArt(file: String, size: Dp, playing: Boolean = false, static: Boolean = false) {
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("animated/$file"))
    var introDone by remember { mutableStateOf(static) }
    LaunchedEffect(composition, static) {
        if (static) return@LaunchedEffect
        composition?.let { delay((it.duration * 1000).toLong() + 120); introDone = true }
    }
    // inactive reactions stay on frame zero
    val hot = playing || (!static && !introDone)
    val anim by animateLottieCompositionAsState(
        composition = composition,
        iterations = if (playing) LottieConstants.IterateForever else 1,
        isPlaying = hot,
        restartOnPlay = true,
    )
    // art bounds differ by asset
    val scale = when (file) {
        "a110.json" -> 0.88f
        "a189.json" -> 0.89f
        else -> 1.02f
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        LottieAnimation(
            composition = composition,
            progress = { if (hot) anim else 0f },
            modifier = Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}
