package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Gallery Save Button State enum representing the 4 required states
 */
enum class GallerySaveButtonState {
    IDLE,
    SAVING,
    SUCCESS,
    FAILURE
}

/**
 * Reusable Prominent "Save to Gallery" Button
 */
@Composable
fun GallerySaveButton(
    state: GallerySaveButtonState,
    progress: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "save_to_gallery_button"
) {
    val isSaving = state == GallerySaveButtonState.SAVING
    val isSuccess = state == GallerySaveButtonState.SUCCESS
    val isFailure = state == GallerySaveButtonState.FAILURE

    val backgroundBrush = when (state) {
        GallerySaveButtonState.IDLE -> Brush.horizontalGradient(
            listOf(Color(0xFF00E5FF), Color(0xFF00B0FF))
        )
        GallerySaveButtonState.SAVING -> Brush.horizontalGradient(
            listOf(Color(0xFF0091EA), Color(0xFF0288D1))
        )
        GallerySaveButtonState.SUCCESS -> Brush.horizontalGradient(
            listOf(Color(0xFF00E676), Color(0xFF00C853))
        )
        GallerySaveButtonState.FAILURE -> Brush.horizontalGradient(
            listOf(Color(0xFFFF5252), Color(0xFFD50000))
        )
    }

    Button(
        onClick = {
            if (!isSaving) {
                onClick()
            }
        },
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent
        ),
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .background(backgroundBrush, RoundedCornerShape(12.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            when (state) {
                GallerySaveButtonState.IDLE -> {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Save to Gallery",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save to Gallery",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                GallerySaveButtonState.SAVING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (progress > 0f) "Saving to Gallery (${(progress * 100).toInt()}%)..." else "Saving to Gallery...",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                GallerySaveButtonState.SUCCESS -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Saved to Gallery",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saved to Gallery",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                GallerySaveButtonState.FAILURE -> {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Save Failed - Retry",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save Failed (Tap to Retry)",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

/**
 * Gallery Save Success Dialog with Open Video, Share, and Done options
 */
@Composable
fun GallerySaveSuccessDialog(
    contentUri: Uri,
    fileSizeBytes: Long = 0L,
    displayName: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00E676).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Video saved successfully",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your exported MP4 video has been physically written and verified with Android MediaStore.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Location:", color = TextMuted, fontSize = 11.sp)
                            Text(
                                "Movies/VisionCut AI/",
                                color = ElectricBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (displayName.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("File:", color = TextMuted, fontSize = 11.sp)
                                Text(
                                    displayName,
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (fileSizeBytes > 0) {
                            val sizeMb = fileSizeBytes / (1024f * 1024f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Size:", color = TextMuted, fontSize = 11.sp)
                                Text(
                                    String.format("%.2f MB", sizeMb),
                                    color = EmeraldGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Divider(color = GlassBorder, modifier = Modifier.padding(vertical = 2.dp))

                        Text(
                            text = "URI: $contentUri",
                            color = TextMuted,
                            fontSize = 10.sp,
                            maxLines = 2
                        )
                        Text(
                            text = "Status: IS_PENDING = 0 (Visible in Gallery & Photos)",
                            color = EmeraldGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    openSavedVideo(context, contentUri)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("dialog_open_saved_video")
            ) {
                Icon(
                    Icons.Default.Movie,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.Black
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Open Video", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        shareSavedVideo(context, contentUri)
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RadiantPink),
                    border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(brush = Brush.horizontalGradient(listOf(RadiantPink, DeepPurple))),
                    modifier = Modifier.testTag("dialog_share_saved_video")
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = RadiantPink
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", color = RadiantPink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dialog_done_saved_video")
                ) {
                    Text("Done", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    )
}

/**
 * Gallery Save Error Dialog with Retry and Dismiss
 */
@Composable
fun GallerySaveErrorDialog(
    errorMessage: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFF5252).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Save Failed",
                    color = RadiantPink,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "An error occurred while rendering or verifying the MediaStore record:",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurface, RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFFF5252).copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = errorMessage.ifBlank { "Unknown MediaStore export error" },
                        color = RadiantPink,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onRetry()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("dialog_retry_save_video")
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Color.Black
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Retry", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_dismiss_save_error")
            ) {
                Text("Dismiss", color = TextSecondary)
            }
        }
    )
}

/**
 * Opens the saved video using ACTION_VIEW with FLAG_GRANT_READ_URI_PERMISSION
 */
fun openSavedVideo(context: Context, uri: Uri) {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(viewIntent, "Open Video with..."))
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open video player: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Shares the saved video using ACTION_SEND with FLAG_GRANT_READ_URI_PERMISSION
 */
fun shareSavedVideo(context: Context, uri: Uri) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(shareIntent, "Share Video via..."))
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot share video: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}
