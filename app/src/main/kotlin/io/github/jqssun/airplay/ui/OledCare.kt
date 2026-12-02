package io.github.jqssun.airplay.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.delay

/**
 * Subtle, slow orbital pixel shift for static idle/music screens on 65" OLED TVs.
 */
@Composable
fun Modifier.oledPixelShift(enabled: Boolean): Modifier {
    if (!enabled) return this
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SHIFT_INTERVAL_MS)
            step = (step + 1) % OFFSETS_DP.size
        }
    }
    val (targetX, targetY) = OFFSETS_DP[step]
    val animX by animateDpAsState(targetX.dp, tween(2400), label = "oledShiftX")
    val animY by animateDpAsState(targetY.dp, tween(2400), label = "oledShiftY")
    return this.offset { IntOffset(animX.roundToPx(), animY.roundToPx()) }
}

private const val SHIFT_INTERVAL_MS = 45_000L
private val OFFSETS_DP = listOf(
    0 to 0,
    6 to -4,
    10 to 2,
    4 to 6,
    -6 to 4,
    -10 to -2,
    -4 to -6,
)
