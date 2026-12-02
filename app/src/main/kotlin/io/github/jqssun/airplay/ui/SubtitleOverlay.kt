package io.github.jqssun.airplay.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jqssun.airplay.renderer.SubtitleSize

@Composable
fun BoxScope.SubtitleOverlay(
    cues: List<String>,
    size: SubtitleSize,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (cues.isEmpty()) return
    val tv = isTv()
    val bottomPadding by animateDpAsState(
        targetValue = when {
            controlsVisible && tv -> 172.dp
            controlsVisible -> 136.dp
            tv -> 48.dp
            else -> 28.dp
        },
        animationSpec = tween(220),
        label = "subtitleBottomOffset",
    )
    val fontSize = (if (tv) size.tvSp else size.phoneSp).sp

    Column(
        modifier = modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = if (tv) 84.dp else 24.dp)
            .padding(bottom = bottomPadding)
            .widthIn(max = 960.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cues.forEach { text ->
            Text(
                text = text,
                color = Color.White,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.25f,
                    fontWeight = FontWeight.Medium,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.9f),
                        offset = Offset(0f, 2f),
                        blurRadius = 6f,
                    ),
                ),
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}
