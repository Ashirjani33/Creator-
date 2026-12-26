package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.CyanSignal
import com.example.ui.theme.CyanSignalContainer
import com.example.ui.theme.ElectricCrimson
import com.example.ui.theme.ElectricCrimsonContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.theme.InstagramCoral
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.YouTubeRed

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SlateSurface,
    borderColor: Color = SlateBorder,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier,
        containerColor = SlateElevated,
        borderColor = accent.copy(alpha = 0.25f),
        contentPadding = 12.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
fun PulsingLiveDot(
    color: Color = EmeraldSuccess,
    size: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(size)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun SeverityPill(severity: String) {
    when (severity.uppercase()) {
        "HIGH_IMPACT" -> StatusPill("HIGH IMPACT", ElectricCrimson, ElectricCrimsonContainer)
        "TIP" -> StatusPill("TIP", CyanSignal, CyanSignalContainer)
        else -> StatusPill("RECOMMENDED", AmberGold, AmberGoldContainer)
    }
}

@Composable
fun PlatformBadge(platform: String) {
    val (label, color, icon) = when (platform.uppercase()) {
        "YOUTUBE" -> Triple("YouTube", YouTubeRed, Icons.Rounded.PlayArrow)
        "TIKTOK" -> Triple("TikTok", TikTokCyan, Icons.Rounded.MusicNote)
        "INSTAGRAM" -> Triple("Instagram", InstagramCoral, Icons.Rounded.CameraAlt)
        else -> Triple("All", EmeraldSuccess, Icons.Rounded.AutoAwesome)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "shimmer_x"
    )
    val brush = Brush.linearGradient(
        colors = listOf(SlateElevated, Color(0xFF283047), SlateElevated),
        start = Offset(translate, 0f),
        end = Offset(translate + 300f, 300f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
    )
}

@Composable
fun ScoreBar(
    label: String,
    score: Int,
    accent: Color = EmeraldSuccess
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                "$score/100",
                style = MaterialTheme.typography.labelLarge,
                color = accent
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF222738))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((score / 100f).coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
    }
}

@Composable
fun DirectConnectAppsCard(
    accounts: List<com.example.model.SocialAccount>,
    youTubeBusy: Boolean,
    youTubeError: String?,
    onConnectYouTube: () -> Unit,
    onConnectTikTok: () -> Unit,
    onConnectInstagram: () -> Unit,
    modifier: Modifier = Modifier
) {
    val yt = accounts.firstOrNull { it.platform == "YOUTUBE" }
    val tt = accounts.firstOrNull { it.platform == "TIKTOK" }
    val ig = accounts.firstOrNull { it.platform == "INSTAGRAM" }

    StudioCard(modifier = modifier) {
        SectionHeader(
            title = "Connect Your Apps",
            subtitle = "YouTube OAuth direct sync (no API key) • TikTok & Instagram hubs"
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ConnectPlatformTile(
                platform = "YOUTUBE",
                title = "YouTube Channel",
                subtitle = when {
                    yt != null && yt.syncMode == "LIVE_API" && yt.handle.isNotBlank() ->
                        "${yt.handle} • ${com.example.util.VideoHelper.formatCount(yt.subscribers)} subs • ${yt.videoCount} videos"
                    yt != null && yt.handle.isNotBlank() ->
                        "${yt.handle} • Tap to sync live channel details"
                    else -> "Select Google/YouTube account inside app (No API key)"
                },
                connected = yt != null && yt.syncMode == "LIVE_API",
                busy = youTubeBusy,
                accent = YouTubeRed,
                icon = Icons.Rounded.PlayArrow,
                buttonLabel = if (yt != null && yt.syncMode == "LIVE_API") "Switch / Refresh" else "Connect YouTube",
                testTag = "connect_youtube_app_button",
                onClick = onConnectYouTube
            )
            if (!youTubeError.isNullOrBlank()) {
                Text(
                    text = youTubeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            ConnectPlatformTile(
                platform = "TIKTOK",
                title = "TikTok Account",
                subtitle = if (tt != null && tt.handle.isNotBlank())
                    "${tt.handle} • Tap to open TikTok or edit"
                else "Open TikTok app & link your @handle",
                connected = tt != null && tt.handle.isNotBlank(),
                busy = false,
                accent = TikTokCyan,
                icon = Icons.Rounded.MusicNote,
                buttonLabel = if (tt != null && tt.handle.isNotBlank()) "Open / Edit" else "Connect TikTok",
                testTag = "connect_tiktok_app_button",
                onClick = onConnectTikTok
            )
            ConnectPlatformTile(
                platform = "INSTAGRAM",
                title = "Instagram Account",
                subtitle = if (ig != null && ig.handle.isNotBlank())
                    "${ig.handle} • Tap to open Instagram or edit"
                else "Open Instagram app & link your @handle",
                connected = ig != null && ig.handle.isNotBlank(),
                busy = false,
                accent = InstagramCoral,
                icon = Icons.Rounded.CameraAlt,
                buttonLabel = if (ig != null && ig.handle.isNotBlank()) "Open / Edit" else "Connect Instagram",
                testTag = "connect_instagram_app_button",
                onClick = onConnectInstagram
            )
        }
    }
}

@Composable
private fun ConnectPlatformTile(
    platform: String,
    title: String,
    subtitle: String,
    connected: Boolean,
    busy: Boolean,
    accent: Color,
    icon: ImageVector,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, if (connected) EmeraldSuccess.copy(alpha = 0.55f) else accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(androidx.compose.ui.Modifier.padding(0.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (busy) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    Icon(icon, contentDescription = platform, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    if (connected) {
                        StatusPill("LINKED", EmeraldSuccess, EmeraldSuccessContainer)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            androidx.compose.material3.FilledTonalButton(
                onClick = onClick,
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                    containerColor = accent.copy(alpha = 0.18f),
                    contentColor = accent
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
        }
    }
}

