package com.example.ui.components

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.domain.repository.CricketMediaValidationState
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

/** Standard frame step (~30 fps) used by Cricket Pro slow-motion review controls. */
const val CRICKET_FRAME_STEP_MS = 33L

/** Supported slow-motion playback speeds in Cricket Pro analysis studios. */
val CRICKET_PLAYBACK_SPEEDS = listOf(0.25f, 0.5f, 1.0f)

/**
 * Clamps a frame step delta against the known video duration without allowing negative timestamps.
 */
fun clampCricketFrameStep(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
    val safeDuration = durationMs.coerceAtLeast(0L)
    return (currentMs + deltaMs).coerceIn(0L, safeDuration)
}

/**
 * Formats a millisecond timestamp as `mm:ss.S` for compact coach-friendly review readouts.
 */
fun formatCricketTimestampMs(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (clamped % 1000L) / 100L
    return String.format("%02d:%02d.%d", minutes, seconds, tenths)
}

/**
 * Reusable Media3 1.5.1 TextureView-backed video player panel for Cricket Pro studios.
 *
 * Uses [R.layout.texture_player_view] so Compose overlays (such as manual tracking boxes or ball
 * trajectory paths) composite cleanly over decoded video frames. Handles empty, missing/revoked,
 * and player-error states honestly without fabricating video playback.
 */
@Composable
fun CricketVideoPlayerPanel(
    uri: Uri?,
    label: String,
    accentColor: Color,
    isPlaying: Boolean,
    playbackSpeed: Float,
    seekRequest: Pair<Long, Long>? = null,
    validationState: CricketMediaValidationState? = null,
    onIsPlayingChanged: (Boolean) -> Unit = {},
    onPositionChanged: (Long) -> Unit = {},
    onDurationKnown: (Long) -> Unit = {},
    onPickVideo: () -> Unit,
    onError: ((String) -> Unit)? = null,
    testTagPrefix: String = "cricket_player",
    modifier: Modifier = Modifier,
    overlayContent: (@Composable BoxScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    var playerErrorMessage by remember(uri) { mutableStateOf<String?>(null) }

    val isMissingOrUnreadable = validationState is CricketMediaValidationState.MissingOrUnreadable &&
        uri != null &&
        validationState.uriString == uri.toString()

    val canAttachPlayer = uri != null && !isMissingOrUnreadable && playerErrorMessage == null

    val exoPlayer = remember(context, uri, isMissingOrUnreadable) {
        if (uri == null || isMissingOrUnreadable) {
            null
        } else {
            runCatching {
                ExoPlayer.Builder(context).build().apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    setMediaItem(MediaItem.fromUri(uri))
                    prepare()
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Unable to initialize Media3 player."
                playerErrorMessage = msg
                onError?.invoke(msg)
            }.getOrNull()
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    val duration = exoPlayer.duration
                    if (duration != C.TIME_UNSET && duration > 0L) {
                        onDurationKnown(duration)
                    }
                    if (playbackState == Player.STATE_ENDED) {
                        onIsPlayingChanged(false)
                        onPositionChanged(exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: exoPlayer.currentPosition)
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    onIsPlayingChanged(playing)
                }

                override fun onPlayerError(error: PlaybackException) {
                    val message = error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Media3 playback error (${error.errorCodeName})."
                    playerErrorMessage = message
                    onIsPlayingChanged(false)
                    onError?.invoke(message)
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
                runCatching { exoPlayer.release() }
            }
        }
    }

    // Apply real playback speed changes to ExoPlayer.
    LaunchedEffect(exoPlayer, playbackSpeed) {
        if (exoPlayer != null) {
            runCatching { exoPlayer.setPlaybackSpeed(playbackSpeed.coerceIn(0.25f, 2.0f)) }
        }
    }

    // Apply explicit play/pause state changes to ExoPlayer.
    LaunchedEffect(exoPlayer, isPlaying) {
        if (exoPlayer != null) {
            runCatching {
                if (isPlaying && exoPlayer.playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                }
                exoPlayer.playWhenReady = isPlaying
            }
        }
    }

    // Apply explicit seek requests (nonce -> positionMs) so repeated seeks to the same position execute.
    LaunchedEffect(exoPlayer, seekRequest?.first) {
        val targetMs = seekRequest?.second ?: return@LaunchedEffect
        if (exoPlayer != null) {
            runCatching {
                val safeTarget = targetMs.coerceAtLeast(0L)
                exoPlayer.seekTo(safeTarget)
                onPositionChanged(safeTarget)
            }
        }
    }

    // Poll real ExoPlayer position only while the real player is actively playing.
    LaunchedEffect(exoPlayer, isPlaying) {
        if (exoPlayer == null || !isPlaying) return@LaunchedEffect
        while (true) {
            val pos = runCatching { exoPlayer.currentPosition.coerceAtLeast(0L) }.getOrNull()
            if (pos != null) {
                onPositionChanged(pos)
            }
            delay(50L)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF101319))
            .border(1.dp, if (canAttachPlayer) accentColor.copy(alpha = 0.45f) else GlassBorder, RoundedCornerShape(12.dp))
            .testTag("${testTagPrefix}_panel"),
        contentAlignment = Alignment.Center
    ) {
        if (canAttachPlayer && exoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.texture_player_view, null) as PlayerView).apply {
                        player = exoPlayer
                        useController = false
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("${testTagPrefix}_surface")
            )

            overlayContent?.invoke(this)

            // Compact top bar with clip label and change-video control (48.dp touch target).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0x88000000))
                    .padding(start = 10.dp, end = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = accentColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onPickVideo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("${testTagPrefix}_change_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Change $label",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            overlayContent?.invoke(this)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    isMissingOrUnreadable -> {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = "Missing or unreadable video",
                            tint = RadiantPink,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "$label unavailable",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = (validationState as CricketMediaValidationState.MissingOrUnreadable).reason,
                            color = TextSecondary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${testTagPrefix}_missing_reason")
                        )
                        Button(
                            onClick = onPickVideo,
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = accentColor),
                            border = BorderStroke(1.dp, accentColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_relink_btn")
                        ) {
                            Text("Relink Video", fontSize = 11.sp)
                        }
                    }

                    playerErrorMessage != null -> {
                        Icon(
                            imageVector = Icons.Default.BrokenImage,
                            contentDescription = "Playback error",
                            tint = RadiantPink,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Playback error",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = playerErrorMessage.orEmpty(),
                            color = TextSecondary,
                            fontSize = 10.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${testTagPrefix}_error_text")
                        )
                        Button(
                            onClick = onPickVideo,
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = accentColor),
                            border = BorderStroke(1.dp, accentColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_error_relink_btn")
                        ) {
                            Text("Select Video", fontSize = 11.sp)
                        }
                    }

                    else -> {
                        Text(
                            text = "No $label loaded",
                            color = TextMuted,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("${testTagPrefix}_empty_label")
                        )
                        Button(
                            onClick = onPickVideo,
                            colors = ButtonDefaults.buttonColors(containerColor = CharcoalSurface, contentColor = accentColor),
                            border = BorderStroke(1.dp, accentColor),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("${testTagPrefix}_load_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Load Video", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable transport bar for Media3 playback, frame stepping, scrubbing, and slow-motion speeds.
 */
@Composable
fun CricketPlaybackControlsBar(
    title: String,
    accentColor: Color,
    hasMedia: Boolean,
    isPlaying: Boolean,
    currentPositionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onStepFrame: (Long) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    testTagPrefix: String = "cricket_controls",
    modifier: Modifier = Modifier,
    extraControls: (@Composable () -> Unit)? = null
) {
    val safeDuration = durationMs.coerceAtLeast(0L)
    val sliderEnabled = hasMedia && safeDuration > 0L
    val sliderMax = if (safeDuration > 0L) safeDuration.toFloat() else 1f
    val sliderValue = currentPositionMs.coerceIn(0L, safeDuration).toFloat()

    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurfaceVariant),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatCricketTimestampMs(currentPositionMs)} / ${formatCricketTimestampMs(safeDuration)}",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("${testTagPrefix}_timestamp")
                )
            }

            Slider(
                value = sliderValue,
                onValueChange = { if (sliderEnabled) onSeekTo(it.toLong()) },
                valueRange = 0f..sliderMax,
                enabled = sliderEnabled,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_scrubber")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onStepFrame(-CRICKET_FRAME_STEP_MS) },
                    enabled = hasMedia,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("${testTagPrefix}_prev_frame_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous frame (-33ms)",
                        tint = if (hasMedia) TextPrimary else TextMuted
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    enabled = hasMedia,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("${testTagPrefix}_play_pause_btn")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause video" else "Play video",
                        tint = if (hasMedia) accentColor else TextMuted,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = { onStepFrame(CRICKET_FRAME_STEP_MS) },
                    enabled = hasMedia,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("${testTagPrefix}_next_frame_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next frame (+33ms)",
                        tint = if (hasMedia) TextPrimary else TextMuted
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Speed:", color = TextSecondary, fontSize = 11.sp)
                CRICKET_PLAYBACK_SPEEDS.forEach { speed ->
                    val tagSuffix = speed.toString().replace('.', '_')
                    val selected = kotlin.math.abs(playbackSpeed - speed) < 0.01f
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeedSelected(speed) },
                        label = { Text("${speed}x", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor.copy(alpha = 0.2f),
                            selectedLabelColor = accentColor
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTagPrefix}_speed_${tagSuffix}x")
                    )
                }
            }

            if (extraControls != null) {
                extraControls()
            }
        }
    }
}
