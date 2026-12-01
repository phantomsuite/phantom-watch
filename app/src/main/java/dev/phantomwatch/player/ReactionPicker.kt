package dev.phantomwatch.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import dev.phantomwatch.R
import dev.phantomwatch.social.Social
import dev.phantomwatch.ui.ReactionArt
import dev.phantomwatch.ui.ReactionFiles
import dev.phantomwatch.ui.Slate300
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout


// popup coordinates use window origin
private object ScreenOrigin : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset.Zero
}

private val QuintOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PillSlot = 40.dp
private val PillWidth = PillSlot * ReactionFiles.size + 2.dp * (ReactionFiles.size - 1) + 20.dp
private val PillHeight = 56.dp

@Composable
internal fun ThumbButton(
    up: Boolean, stats: Social.Stats, size: Dp,
    onVote: (Int) -> Unit,
) {
    val selected = stats.mine == if (up) Social.LIKE else Social.DISLIKE
    val reaction = if (up) ReactionFiles.getOrNull(stats.mine - Social.REACTION) else null
    val shown = selected || reaction != null
    val picker = remember { ThumbPickerState() }
    val label = stringResource(if (up) R.string.player_like else R.string.player_dislike)
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .onGloballyPositioned { picker.anchor = it }
            .clickable(
                enabled = !up,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onVote(Social.DISLIKE) }
            .then(if (up) Modifier.reactionGesture(picker, stats.mine, onVote) else Modifier)
            .semantics {
                role = Role.Button
                contentDescription = label
                onClick(label) {
                    if (up) onVote(stats.mine.takeIf { it > 0 } ?: Social.LIKE)
                    else onVote(Social.DISLIKE)
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        ThumbArtwork(up, reaction, shown, selected, size)
    }
    val rect = picker.anchor?.boundsInWindow()
    if (picker.open && rect != null) {
        ReactionPill(
            anchor = rect,
            hover = picker.hover,
            onLayout = { picker.pillRect = it },
            onPick = { index ->
                picker.open = false
                picker.hover = null
                onVote(Social.reactionValue(index))
            },
            onDismiss = {
                picker.open = false
                picker.hover = null
            },
        )
    }
}

private class ThumbPickerState {
    var anchor by mutableStateOf<LayoutCoordinates?>(null)
    var open by mutableStateOf(false)
    var hover by mutableStateOf<Int?>(null)
    var pillRect by mutableStateOf<Rect?>(null)
}

private fun Modifier.reactionGesture(
    picker: ThumbPickerState,
    mine: Int,
    onVote: (Int) -> Unit,
) = pointerInput(mine) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val upChange = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
        } catch (_: PointerEventTimeoutCancellationException) {
            null
        }
        if (upChange != null) {
            onVote(mine.takeIf { it > 0 } ?: Social.LIKE)
            return@awaitEachGesture
        }
        down.consume()
        picker.open = true
        try {
            drag(down.id) { change ->
                if (!change.isConsumed) {
                    val pos = picker.anchor?.localToWindow(change.position)
                    picker.hover = pillSlot(pos, picker.pillRect)
                }
            }
        } finally {
            val slot = picker.hover
            picker.hover = null
            picker.pillRect = null
            if (slot != null) {
                picker.open = false
                onVote(Social.reactionValue(slot))
            }
        }
    }
}

@Composable
private fun ThumbArtwork(up: Boolean, reaction: String?, shown: Boolean, selected: Boolean, size: Dp) {
    val fill by animateFloatAsState(if (selected) 1f else 0f, tween(160), label = "thumb")
    val tint by animateColorAsState(if (shown) Color.White else Slate300, tween(160), label = "tint")
    val pop = remember { Animatable(1f) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(shown) {
        if (!loaded) {
            loaded = true
            return@LaunchedEffect
        }
        if (selected) {
            pop.snapTo(1.32f)
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }
    AnimatedContent(
        targetState = reaction,
        transitionSpec = {
            (fadeIn(tween(160)) + scaleIn(tween(220), initialScale = 0.72f)) togetherWith
                (fadeOut(tween(100)) + scaleOut(tween(140), targetScale = 0.82f))
        },
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size + 4.dp),
        label = "reaction",
    ) { target ->
        if (target != null) {
            ReactionArt(target, size + 4.dp, static = true)
        } else {
            Icon(
                painter = painterResource(if (up) R.drawable.ic_like else R.drawable.ic_dislike),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(size),
            )
        }
    }
    Icon(
        painter = painterResource(if (up) R.drawable.ic_like_filled else R.drawable.ic_dislike_filled),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(size).graphicsLayer {
            alpha = fill
            val scale = (0.72f + 0.28f * fill) * pop.value
            scaleX = scale
            scaleY = scale
        },
    )
}

private fun pillSlot(pos: Offset?, rect: Rect?): Int? {
    if (pos == null || rect == null || rect.width <= 0f) return null
    if (pos.x < rect.left - 8f || pos.x > rect.right + 8f) return null
    if (pos.y < rect.top - 32f || pos.y > rect.bottom + 32f) return null
    val n = ReactionFiles.size
    return ((pos.x - rect.left) / (rect.width / n)).toInt().coerceIn(0, n - 1)
}

@Composable
private fun ReactionPill(
    anchor: Rect,
    hover: Int?,
    onLayout: (Rect) -> Unit,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(140), label = "pill")
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var localHover by remember { mutableStateOf<Int?>(null) }
    val active = localHover ?: hover
    LaunchedEffect(active) {
        if (active != null) runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    Popup(
        popupPositionProvider = ScreenOrigin,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true, clippingEnabled = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val left = with(density) { (anchor.center.x - PillWidth.toPx() / 2).toDp() }
                .coerceIn(8.dp, (maxWidth - PillWidth - 8.dp).coerceAtLeast(8.dp))
            val top = with(density) { (anchor.top - PillHeight.toPx() - 10.dp.toPx()).toDp() }
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            )
            ReactionSlots(
                state = ReactionSlotState(active, alpha, left, top),
                onLayout = onLayout,
                onHover = { localHover = it },
                onPick = onPick,
            )
        }
    }
}

private data class ReactionSlotState(val active: Int?, val alpha: Float, val left: Dp, val top: Dp)

@Composable
private fun ReactionSlots(
    state: ReactionSlotState,
    onLayout: (Rect) -> Unit,
    onHover: (Int?) -> Unit,
    onPick: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.offset(x = state.left, y = state.top)
            .graphicsLayer { this.alpha = state.alpha }
            .shadow(10.dp, RoundedCornerShape(30.dp))
            .background(Color(0xFF2E2E33), RoundedCornerShape(30.dp))
            .pointerInput(ReactionFiles.size) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        onHover(when (event.type) {
                            PointerEventType.Move, PointerEventType.Enter -> {
                                val x = event.changes.first().position.x
                                (x / (size.width.toFloat() / ReactionFiles.size)).toInt()
                                    .coerceIn(0, ReactionFiles.size - 1)
                            }
                            PointerEventType.Exit, PointerEventType.Release -> null
                            else -> state.active
                        })
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .onGloballyPositioned {
                onLayout(Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())))
            },
    ) {
        ReactionFiles.forEachIndexed { i, file ->
            PillSlotView(file, state.active == i, i * 30) { onPick(i) }
        }
    }
}

@Composable
private fun PillSlotView(file: String, focused: Boolean, delayMs: Int, onPick: () -> Unit) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        pop.animateTo(1f, tween(150, easing = QuintOut))
    }
    val fade by animateFloatAsState(
        if (focused) 1f else 0f,
        spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "slot",
    )
    Box(
        Modifier.zIndex(if (focused) 1f else 0f).size(PillSlot).graphicsLayer {
            val s = pop.value * (1f + fade * 0.3f)
            scaleX = s
            scaleY = s
            alpha = pop.value
        }
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onPick),
        contentAlignment = Alignment.Center,
    ) { ReactionArt(file, 34.dp, playing = focused) }
}
