package app.orubus.talisman.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/**
 * 3x3 pattern lock drawn as a glowy arc. Emits dot indices like "0-1-2-4-5-8".
 */
@Composable
fun PatternView(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPatternEntered: (String) -> Unit,
    onPatternChanged: (MutableList<Int>) -> Unit = {}
) {
    val accent = LocalAccent.current
    var selected by remember { mutableStateOf(mutableListOf<Int>()) }
    var current by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .size(280.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { pos ->
                        selected = mutableListOf()
                        dragging = true
                        current = pos
                        hitDot(pos, size.width.toFloat())?.let { selected.add(it) }
                        onPatternChanged(selected)
                    },
                    onDrag = { change, _ ->
                        current = change.position
                        hitDot(change.position, size.width.toFloat())?.let { dot ->
                            if (dot !in selected) {
                                selected.add(dot)
                                onPatternChanged(selected)
                            }
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        if (selected.size >= 2) onPatternEntered(selected.joinToString("-"))
                        selected = mutableListOf()
                    }
                )
            }
    ) {
        val w = size.width
        val cell = w / 3f
        val r = cell * 0.14f
        val dotCenters = List(9) { i ->
            Offset(cell * (i % 3) + cell / 2f, cell * (i / 3) + cell / 2f)
        }

        // path through selected dots + live finger position
        if (selected.isNotEmpty()) {
            val path = androidx.compose.ui.graphics.Path()
            selected.forEachIndexed { idx, dot ->
                val c = dotCenters[dot]
                if (idx == 0) path.moveTo(c.x, c.y) else path.lineTo(c.x, c.y)
            }
            if (dragging) path.lineTo(current.x, current.y)
            drawPath(
                path,
                color = accent.primarySoft.copy(alpha = 0.9f),
                style = Stroke(width = cell * 0.07f, cap = StrokeCap.Round)
            )
        }

        dotCenters.forEachIndexed { i, c ->
            val active = i in selected
            if (active) {
                drawCircle(accent.primary.copy(alpha = 0.35f), radius = r * 2.2f, center = c)
                drawCircle(accent.primarySoft, radius = r, center = c)
            } else {
                drawCircle(Color.White.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(width = 3f))
            }
        }
    }
}

private fun hitDot(pos: Offset, size: Float): Int? {
    val cell = size / 3f
    val col = (pos.x / cell).toInt().coerceIn(0, 2)
    val row = (pos.y / cell).toInt().coerceIn(0, 2)
    val center = Offset(cell * col + cell / 2f, cell * row + cell / 2f)
    val dist = sqrt(
        (pos.x - center.x) * (pos.x - center.x) + (pos.y - center.y) * (pos.y - center.y)
    )
    return if (dist <= cell * 0.55f) row * 3 + col else null
}
