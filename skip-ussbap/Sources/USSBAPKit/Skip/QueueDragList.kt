package ussbapkit.module

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import skip.ui.ComposeContext
import skip.ui.View

@Composable
internal fun QueueDragList(context: ComposeContext, count: Int, onDrop: (Int, Int) -> Unit, row: (Int) -> View) {
    val list = rememberLazyListState()
    val drop by rememberUpdatedState(onDrop)
    var source by remember { mutableIntStateOf(-1) }
    var destination by remember { mutableIntStateOf(-1) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var grabOffset by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val edge = with(density) { 64.dp.toPx() }
    val rowHeight = with(density) { 61.dp.toPx() }
    val accent = Color(0xFF8CEBFF)

    fun target(): Int {
        val center = pointerY - grabOffset + rowHeight / 2
        return list.layoutInfo.visibleItemsInfo.minByOrNull {
            abs(it.offset + it.size / 2f - center)
        }?.index ?: source
    }

    LaunchedEffect(source) {
        if (source < 0) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        while (source >= 0) {
            val frame = withFrameNanos { it }
            val seconds = ((frame - lastFrame) / 1e9f).coerceAtMost(0.05f)
            lastFrame = frame
            val viewport = list.layoutInfo.viewportSize.height
            val speed = when {
                pointerY < edge -> -((edge - pointerY) / edge).coerceIn(0f, 1f)
                pointerY > viewport - edge -> ((pointerY - viewport + edge) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed != 0f) list.scrollBy(speed * rowHeight * 14f * seconds)
            destination = target()
        }
    }

    Box(context.modifier.fillMaxSize().clipToBounds().pointerInput(count) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val left = 16.dp.toPx()
            if (down.position.x !in left..(left + 44.dp.toPx())) return@awaitEachGesture
            val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val hit = list.layoutInfo.visibleItemsInfo.firstOrNull {
                press.position.y >= it.offset && press.position.y < it.offset + it.size
            } ?: return@awaitEachGesture
            press.consume()
            pointerY = press.position.y
            grabOffset = pointerY - hit.offset
            source = hit.index
            destination = hit.index
            try {
                val completed = drag(press.id) { change ->
                    pointerY = change.position.y
                    destination = target()
                    change.consume()
                }
                val to = target()
                if (completed && to in 0 until count && to != hit.index) drop(hit.index, to)
            } finally {
                source = -1
                destination = -1
            }
        }
    }) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            items(count) { index ->
                Box(Modifier.fillMaxWidth().height(61.dp).drawBehind {
                    val marked = index == destination && source >= 0 && index != source
                    val y = if (marked && index < source) 0f else size.height - 1.dp.toPx()
                    drawLine(if (marked) accent else Color.White.copy(alpha = 0.12f),
                        Offset(if (marked) 16.dp.toPx() else 68.dp.toPx(), y),
                        Offset(size.width - 16.dp.toPx(), y),
                        strokeWidth = if (marked) 2.dp.toPx() else 1.dp.toPx())
                }) {
                    if (source != index) row(index).Compose(context.content())
                }
            }
        }
        val dragged = source
        if (dragged in 0 until count) {
            Box(Modifier.fillMaxWidth().height(61.dp)
                .graphicsLayer { translationY = pointerY - grabOffset }
                .background(Color(0xFF252830))) {
                row(dragged).Compose(context.content())
            }
        }
    }
}
