package com.debtledger.app.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex

/** قائمة قصيرة قابلة لإعادة الترتيب بالسحب والإفلات عبر مقبض يُمرَّر إلى الصف. */
@Composable
fun <T> ReorderList(
    items: List<T>,
    key: (T) -> Any,
    rowHeight: Dp,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (item: T, handle: Modifier) -> Unit,
) {
    var list by remember(items) { mutableStateOf(items) }
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }

    Column(modifier.fillMaxWidth()) {
        list.forEach { item ->
            val k = key(item)
            val dragging = dragKey == k
            val handle = Modifier.pointerInput(k) {
                detectDragGestures(
                    onDragStart = { dragKey = k; dragOffset = 0f },
                    onDrag = { change, amount ->
                        change.consume()
                        dragOffset += amount.y
                        val idx = list.indexOfFirst { key(it) == k }
                        if (idx >= 0) {
                            if (dragOffset > rowPx * 0.5f && idx < list.lastIndex) {
                                val m = list.toMutableList(); m.add(idx + 1, m.removeAt(idx))
                                list = m; dragOffset -= rowPx
                            } else if (dragOffset < -rowPx * 0.5f && idx > 0) {
                                val m = list.toMutableList(); m.add(idx - 1, m.removeAt(idx))
                                list = m; dragOffset += rowPx
                            }
                        }
                    },
                    onDragEnd = { dragKey = null; dragOffset = 0f; onReorder(list) },
                    onDragCancel = { dragKey = null; dragOffset = 0f; onReorder(list) },
                )
            }
            Box(
                Modifier.fillMaxWidth().height(rowHeight)
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragOffset else 0f },
            ) { row(item, handle) }
        }
    }
}
