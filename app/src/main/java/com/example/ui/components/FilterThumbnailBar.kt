package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.SerpFilterStudioEngine
import com.example.engine.SerpFilterSpec
import com.example.engine.VisionCutFilterEngine
import com.example.engine.VisionCutFilterSpec
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * LRU Cache for downscaled SERP filter preview thumbnails.
 */
object FilterThumbnailCache {
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 8).coerceAtLeast(4096)
    val lruCache = object : LruCache<String, Bitmap>(cacheSize) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }
}

/**
 * FilterThumbnailBar Composable — 15 SERP HD Pro Filter Studio
 *
 * Displays all 15 SERP HD Pro filters with pixel-processed portrait / video frame thumbnails
 * (using distinct ColorMatrix + tone/sharpen/fade/grain grading per preset),
 * optional "Original" chip, Favorites filter toggle, and per-item favorite star button.
 */
@Composable
fun FilterThumbnailBar(
    sourceBitmap: Bitmap?,
    selectedFilterId: String,
    onFilterSelected: (VisionCutFilterSpec) -> Unit,
    modifier: Modifier = Modifier,
    thumbnailSize: Dp = 80.dp,
    activeBorderColor: Color = ElectricBlue,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    favoriteFilterIds: Set<String> = emptySet(),
    onToggleFavorite: ((String) -> Unit)? = null,
    showFavoritesOnly: Boolean = false,
    onShowFavoritesOnlyChange: ((Boolean) -> Unit)? = null,
    includeOriginalChip: Boolean = false
) {
    val context = LocalContext.current
    val allSerpFilters = SerpFilterStudioEngine.SERP_PRO_FILTERS
    val displayedSerpFilters = remember(allSerpFilters, showFavoritesOnly, favoriteFilterIds) {
        if (showFavoritesOnly) {
            allSerpFilters.filter { favoriteFilterIds.contains(it.id) }
        } else {
            allSerpFilters
        }
    }

    val resolvedSelectedId = remember(selectedFilterId) {
        if (selectedFilterId.equals("Normal", ignoreCase = true) ||
            selectedFilterId.equals("normal", ignoreCase = true) ||
            selectedFilterId.equals("Original", ignoreCase = true)
        ) {
            "normal"
        } else {
            SerpFilterStudioEngine.findSerpFilter(selectedFilterId).id
        }
    }

    // Fall back to bundled portrait bitmap if sourceBitmap is null so previews are always real photos
    val effectiveSourceBitmap = remember(sourceBitmap, context) {
        sourceBitmap ?: runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeResource(context.resources, R.drawable.user_black_kurta_portrait_1787388838760, opts)
        }.getOrNull()
    }

    val downscaledBaseBitmap = remember(effectiveSourceBitmap) {
        effectiveSourceBitmap?.let { bmp ->
            val cacheKey = "serp_base_${bmp.hashCode()}_${bmp.width}x${bmp.height}"
            FilterThumbnailCache.lruCache.get(cacheKey) ?: run {
                try {
                    val maxDim = 136
                    val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    val (targetW, targetH) = if (aspect >= 1f) {
                        (maxDim * aspect).toInt().coerceIn(32, 180) to maxDim
                    } else {
                        maxDim to (maxDim / aspect).toInt().coerceIn(32, 180)
                    }
                    val scaled = Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
                    FilterThumbnailCache.lruCache.put(cacheKey, scaled)
                    scaled
                } catch (_: Exception) {
                    bmp
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (onShowFavoritesOnlyChange != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElectricBlue.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "SERP HD PRO • ${allSerpFilters.size} FILTERS",
                        color = ElectricBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterScopePill(
                        label = "All (${allSerpFilters.size})",
                        selected = !showFavoritesOnly,
                        accent = activeBorderColor,
                        onClick = { onShowFavoritesOnlyChange(false) },
                        modifier = Modifier.testTag("serp_filters_all_tab")
                    )
                    FilterScopePill(
                        label = "★ Favorites (${favoriteFilterIds.size})",
                        selected = showFavoritesOnly,
                        accent = Color(0xFFFFD700),
                        onClick = { onShowFavoritesOnlyChange(true) },
                        modifier = Modifier.testTag("serp_filters_favorites_tab")
                    )
                }
            }
        }

        if (showFavoritesOnly && displayedSerpFilters.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tap the ★ icon on any SERP HD Pro filter to save favorites",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("serp_filter_thumbnail_row"),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (includeOriginalChip && !showFavoritesOnly) {
                    item(key = "normal") {
                        SerpFilterThumbnailItem(
                            spec = SerpFilterStudioEngine.NORMAL_IDENTITY_SPEC,
                            baseBitmap = downscaledBaseBitmap,
                            isSelected = resolvedSelectedId == "normal",
                            isFavorite = false,
                            thumbnailSize = thumbnailSize,
                            activeBorderColor = activeBorderColor,
                            onClick = {
                                onFilterSelected(SerpFilterStudioEngine.NORMAL_IDENTITY_SPEC.toVisionCutSpec())
                            },
                            onToggleFavorite = null
                        )
                    }
                }

                items(displayedSerpFilters, key = { it.id }) { spec ->
                    SerpFilterThumbnailItem(
                        spec = spec,
                        baseBitmap = downscaledBaseBitmap,
                        isSelected = resolvedSelectedId == spec.id,
                        isFavorite = favoriteFilterIds.contains(spec.id),
                        thumbnailSize = thumbnailSize,
                        activeBorderColor = activeBorderColor,
                        onClick = { onFilterSelected(spec.toVisionCutSpec()) },
                        onToggleFavorite = onToggleFavorite?.let { callback -> { callback(spec.id) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterScopePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else CharcoalSurfaceVariant)
            .border(1.dp, if (selected) accent else GlassBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent else TextMuted,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun SerpFilterThumbnailItem(
    spec: SerpFilterSpec,
    baseBitmap: Bitmap?,
    isSelected: Boolean,
    isFavorite: Boolean,
    thumbnailSize: Dp,
    activeBorderColor: Color,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?
) {
    // Pixel-processed graded portrait thumbnail per filter, cached in FilterThumbnailCache
    val renderedThumbnail by produceState<Bitmap?>(initialValue = baseBitmap, key1 = baseBitmap, key2 = spec.id) {
        if (baseBitmap == null) {
            value = null
            return@produceState
        }
        if (spec.id == "normal") {
            value = baseBitmap
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            SerpFilterStudioEngine.renderDistinctFilterThumbnail(
                baseBitmap = baseBitmap,
                filterId = spec.id,
                cache = FilterThumbnailCache.lruCache
            )
        }
    }

    val displayName = remember(spec.name) {
        spec.name.removePrefix("SERP ")
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(thumbnailSize + 8.dp)
            .testTag("serp_filter_item_${spec.id}")
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(thumbnailSize)
                .clip(RoundedCornerShape(14.dp))
                .background(CharcoalSurfaceVariant)
                .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) activeBorderColor else GlassBorder,
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val thumb = renderedThumbnail
            if (thumb != null && !thumb.isRecycled) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = spec.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(spec.previewGradient))
                )
            }

            // Top-left favorite star toggle or SERP HD badge
            if (onToggleFavorite != null && spec.id != "normal") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onToggleFavorite)
                        .padding(4.dp)
                        .testTag("serp_favorite_btn_${spec.id}"),
                    contentAlignment = Alignment.TopStart
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (isFavorite) Color(0xFFFFD700) else Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            } else if (spec.id != "normal") {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "SERP HD",
                        color = RadiantPink,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(activeBorderColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = if (activeBorderColor == Color(0xFFFFD700) || activeBorderColor == Color.White) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = displayName,
            color = if (isSelected) activeBorderColor else TextPrimary,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 12.sp,
            overflow = TextOverflow.Ellipsis
        )
    }
}
