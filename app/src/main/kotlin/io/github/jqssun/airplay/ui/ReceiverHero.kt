package io.github.jqssun.airplay.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jqssun.airplay.DisplayCapabilities
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.discovery.LanStatus
import io.github.jqssun.airplay.discovery.LanTransport
import io.github.jqssun.airplay.renderer.VideoStreamFormatter
import io.github.jqssun.airplay.service.AirPlayService.ServerState

@Composable
internal fun ReceiverStatus(state: ServerState, connections: Int = 0) {
    val color = when (state) {
        ServerState.RUNNING -> MaterialTheme.colorScheme.tertiary
        ServerState.ERROR -> MaterialTheme.colorScheme.error
        ServerState.STOPPED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.12f), shape = CircleShape) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(
                when (state) {
                    ServerState.RUNNING -> if (connections > 0) stringResource(R.string.connected_count, connections)
                        else stringResource(R.string.ready_label)
                    ServerState.ERROR -> stringResource(R.string.error_label)
                    ServerState.STOPPED -> stringResource(R.string.stopped_label)
                },
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReceiverHero(
    name: String,
    state: ServerState,
    displayCaps: DisplayCapabilities = DisplayCapabilities(),
    lanStatus: LanStatus = LanStatus(),
    codecSummary: String = "",
    requirePin: Boolean = false,
    oledPixelShift: Boolean = false,
) {
    val tv = isTv()
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val accentGlow = if (state == ServerState.RUNNING) primary.copy(alpha = 0.14f) else Color.Transparent

    // Scroll only on compact/tall-text layouts; no focusable decoration competes with Start.
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accentGlow, surface),
                    radius = 900f,
                )
            )
            .padding(if (tv) 32.dp else 20.dp)
    ) {
        val wide = maxWidth >= 540.dp
        val glyph: @Composable () -> Unit = {
            ReceiverGlyph(running = state == ServerState.RUNNING, modifier = Modifier.size(if (wide) 156.dp else 88.dp))
        }
        val details: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReceiverStatus(state)
                    if (requirePin) {
                        CapabilityPill(
                            icon = Icons.Rounded.Lock,
                            text = stringResource(R.string.pin_badge),
                            accent = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    name,
                    style = if (tv) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(when (state) {
                        ServerState.RUNNING -> R.string.receiver_ready_title
                        ServerState.STOPPED -> R.string.server_stopped
                        ServerState.ERROR -> R.string.error_starting_server
                    }),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.receiver_cast_help, name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Live 4K TV display, HDR, codec, and LAN capability strip
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val hzLabel = VideoStreamFormatter.fpsBadge(displayCaps.refreshRate).replace("fps", "Hz")
                    val panelText = buildString {
                        append(displayCaps.resolutionTier.ifEmpty { "${displayCaps.width}×${displayCaps.height}" })
                        if (hzLabel.isNotEmpty()) append(" · $hzLabel")
                    }
                    CapabilityPill(
                        icon = Icons.Rounded.Tv,
                        text = panelText,
                        accent = primary,
                    )
                    if (displayCaps.hdrFormats.isNotEmpty()) {
                        CapabilityPill(
                            icon = Icons.Rounded.HighQuality,
                            text = displayCaps.hdrFormats.take(2).joinToString(" · "),
                            accent = Color(0xFFFFB74D),
                        )
                    }
                    if (codecSummary.isNotEmpty()) {
                        CapabilityPill(
                            icon = null,
                            text = codecSummary,
                            accent = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    val (netIcon, netLabel) = when (lanStatus.transport) {
                        LanTransport.ETHERNET -> Icons.Rounded.Lan to stringResource(R.string.lan_ethernet)
                        LanTransport.WIFI -> Icons.Rounded.Wifi to stringResource(R.string.lan_wifi)
                        LanTransport.OTHER -> Icons.Rounded.Lan to stringResource(R.string.lan_ethernet)
                        LanTransport.OFFLINE -> Icons.Rounded.WifiOff to stringResource(R.string.lan_offline)
                    }
                    val netText = lanStatus.localIpv4?.let { "$netLabel · $it" } ?: netLabel
                    CapabilityPill(
                        icon = netIcon,
                        text = netText,
                        accent = if (lanStatus.transport == LanTransport.OFFLINE) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.tertiary,
                        monospace = lanStatus.localIpv4 != null,
                    )
                }

                Text(
                    stringResource(R.string.receiver_network_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
        val shiftModifier = Modifier.oledPixelShift(oledPixelShift && state == ServerState.RUNNING)
        if (wide) {
            Row(
                Modifier.align(Alignment.Center).then(shiftModifier).verticalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp),
            ) {
                glyph()
                Box(Modifier.weight(1f)) { details() }
            }
        } else {
            Column(
                Modifier.align(Alignment.Center).then(shiftModifier).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                glyph()
                details()
            }
        }
    }
}

@Composable
private fun CapabilityPill(
    icon: ImageVector?,
    text: String,
    accent: Color,
    monospace: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.let {
                    if (monospace) it.copy(fontFamily = FontFamily.Monospace) else it
                },
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ReceiverGlyph(running: Boolean, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        // Only composed while running and idle. Works on API 30 without blur/render effects.
        if (running) {
            val transition = rememberInfiniteTransition(label = "receiverPulse")
            val pulse by transition.animateFloat(
                initialValue = 0.86f, targetValue = 1.02f,
                animationSpec = infiniteRepeatable(tween(3000), RepeatMode.Reverse),
                label = "receiverRing",
            )
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = pulse; scaleY = pulse; alpha = 0.35f }
                    .border(1.5.dp, primary, CircleShape)
            )
            Box(
                Modifier.fillMaxSize(0.88f)
                    .graphicsLayer { scaleX = 1.88f - pulse; scaleY = 1.88f - pulse; alpha = 0.18f }
                    .border(1.dp, primary, CircleShape)
            )
        }
        Box(
            Modifier.fillMaxSize(0.72f).background(primary.copy(alpha = 0.10f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Cast, null, Modifier.fillMaxSize(0.54f), tint = primary)
        }
    }
}
