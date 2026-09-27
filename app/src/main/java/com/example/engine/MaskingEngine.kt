package com.example.engine

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path

enum class MaskShapeType(val displayName: String) {
    RECTANGLE("Linear / Rectangle"),
    CIRCLE("Radial / Circle"),
    FREEHAND("Custom Freehand Path"),
    SPLIT_LINE("Cinematic Split Line")
}

enum class ProBlendMode(val displayName: String, val composeBlendMode: BlendMode) {
    NORMAL("Normal", BlendMode.SrcOver),
    MULTIPLY("Multiply (Darken)", BlendMode.Multiply),
    SCREEN("Screen (Lighten)", BlendMode.Screen),
    OVERLAY("Overlay (Contrast)", BlendMode.Overlay),
    SOFT_LIGHT("Soft Light (Gentle)", BlendMode.Softlight),
    ADD("Color Add / Linear Dodge", BlendMode.Plus)
}

data class MaskConfig(
    val enabled: Boolean = false,
    val shape: MaskShapeType = MaskShapeType.RECTANGLE,
    val center: Offset = Offset(0.5f, 0.5f), // normalized
    val size: Size = Size(0.6f, 0.6f),       // normalized
    val rotationDeg: Float = 0f,
    val feather: Float = 15f,                // 0 to 50 dp
    val isInverted: Boolean = false,
    val blendMode: ProBlendMode = ProBlendMode.NORMAL,
    val opacity: Float = 1.0f
)

/**
 * MaskingEngine:
 * Geometry generation for non-destructive Compose Canvas masking and video layer blending.
 */
class MaskingEngine(private val context: Context) {

    /**
     * Builds Compose Path representation of mask shape based on available canvas dimensions
     */
    fun createPath(width: Float, height: Float, config: MaskConfig): Path {
        val path = Path()
        val cx = config.center.x * width
        val cy = config.center.y * height
        val w = config.size.width * width
        val h = config.size.height * height

        when (config.shape) {
            MaskShapeType.RECTANGLE, MaskShapeType.SPLIT_LINE -> {
                path.addRect(Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f))
            }
            MaskShapeType.CIRCLE -> {
                val radius = (w.coerceAtLeast(h)) / 2f
                path.addOval(Rect(cx - radius, cy - radius, cx + radius, cy + radius))
            }
            MaskShapeType.FREEHAND -> {
                // Polygon diamond shape
                path.moveTo(cx, cy - h / 2f)
                path.lineTo(cx + w / 2f, cy)
                path.lineTo(cx, cy + h / 2f)
                path.lineTo(cx - w / 2f, cy)
                path.close()
            }
        }
        return path
    }
}
