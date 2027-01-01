package ussbapkit.module

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun QueueReorderHandle(onMove: (Double) -> Unit, onFinish: (Boolean) -> Unit) {
    val move by rememberUpdatedState(onMove)
    val finish by rememberUpdatedState(onFinish)
    var dragging by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.size(44.dp).semantics { contentDescription = "長押しして並べ替え" }
            .pointerInput(Unit) {
                var distance = 0f
                detectDragGesturesAfterLongPress(
                    onDragStart = { distance = 0f; dragging = true; move(0.0) },
                    onDragCancel = { dragging = false; finish(false) },
                    onDragEnd = { dragging = false; finish(true) },
                    onDrag = { change, amount ->
                        change.consume()
                        distance += amount.y
                        move(distance.toDp().value.toDouble())
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("≡", color = if (dragging) Color.White else Color.LightGray, fontSize = 24.sp)
    }
}
