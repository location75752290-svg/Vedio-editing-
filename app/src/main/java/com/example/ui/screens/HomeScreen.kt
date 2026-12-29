package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurLinear
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Filter
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.ui.components.FilterThumbnailBar
import com.example.ui.components.GlassCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ProBadgeEnd
import com.example.ui.theme.ProBadgeStart
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.example.domain.repository.ProjectSourceType
import com.example.domain.repository.UnifiedProjectRecord
import com.example.domain.repository.VisionCutRepository
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class AspectRatioItem(val label: String, val ratioText: String)

data class AiToolPreviewData(
    val name: String,
    val badge: String,
    val iconBg: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewProjectClick: () -> Unit,
    onOpenProjectFile: () -> Unit = {},
    onOpenUnifiedProject: ((UnifiedProjectRecord) -> Unit)? = null,
    onLoadVcpProject: (com.example.domain.model.VisionCutProjectData) -> Unit = {},
    onNavigateToTemplates: () -> Unit,
    onNavigateToAiTools: () -> Unit,
    onNavigateToProjects: () -> Unit,
    onNavigateToRemoveBg: () -> Unit = {},
    onOpenVideoPicker: () -> Unit = {},
    onOpenPhotoPicker: () -> Unit = {},
    onOpenPhotoEditor: (Uri?) -> Unit = {},
    onOpenCamera: () -> Unit = {},
    onOpenDemoVideo: () -> Unit = {},
    onNavigateToSmartCut: () -> Unit = {},
    onNavigateToCreatorHub: () -> Unit = {},
    onNavigateToMotionTracking: () -> Unit = {},
    onNavigateToObjectRemover: () -> Unit = {},
    onNavigateToAutoReframe: () -> Unit = {},
    onNavigateToColorLab: () -> Unit = {},
    onNavigateToAudioLab: () -> Unit = {},
    onNavigateToSpeedRamp: () -> Unit = {},
    onNavigateToMasking: () -> Unit = {},
    onNavigateToTransitions: () -> Unit = {},
    onNavigateToEffects: () -> Unit = {},
    onNavigateToTextToVideo: () -> Unit = {},
    onNavigateToAIDirector: () -> Unit = {},
    onNavigateToCharacterBible: () -> Unit = {},
    onNavigateToBasicEditor: () -> Unit = {},
    onNavigateToCricketPro: () -> Unit = {},
    repository: VisionCutRepository? = null,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember(repository, context) { repository ?: VisionCutRepository(context) }
    var homeModeTab by remember { mutableStateOf("Video") } // "Video" | "Photo"
    var selectedAspectRatio by remember { mutableStateOf("9:16") }
    var showProjectSheet by remember { mutableStateOf(false) }
    var recentUnifiedProjects by remember { mutableStateOf<List<UnifiedProjectRecord>>(emptyList()) }
    var recentMissingMediaMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }

    LaunchedEffect(repo) {
        repo.observeAllProjects(includeAutoSavedDrafts = false)
            .catch { /* keep current empty/safe list on error */ }
            .collect { records ->
                recentUnifiedProjects = records.sortedByDescending { it.lastModifiedMs }
            }
    }

    LaunchedEffect(recentUnifiedProjects) {
        val topRecent = recentUnifiedProjects.take(10)
        if (topRecent.isEmpty()) {
            recentMissingMediaMap = emptyMap()
            return@LaunchedEffect
        }
        recentMissingMediaMap = withContext(Dispatchers.IO) {
            topRecent.associate { record ->
                val missing = when (record.primarySource) {
                    ProjectSourceType.VCP_FILE -> {
                        record.videoUri.isBlank() || !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                    }
                    ProjectSourceType.TEXT_TO_VIDEO -> {
                        record.videoUri.isNotBlank() && !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                    }
                    ProjectSourceType.ROOM_PROJECT -> {
                        record.videoUri.isNotBlank() && !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                    }
                }
                record.id to missing
            }
        }
    }

    fun openRecentRecord(record: UnifiedProjectRecord) {
        if (onOpenUnifiedProject != null) {
            onOpenUnifiedProject(record)
        } else if (record.vcpProject != null) {
            onLoadVcpProject(record.vcpProject)
        } else {
            onNavigateToProjects()
        }
    }

    val aspectRatios = listOf(
        AspectRatioItem("Shorts/TikTok", "9:16"),
        AspectRatioItem("YouTube", "16:9"),
        AspectRatioItem("Square", "1:1"),
        AspectRatioItem("Post", "4:5")
    )

    val aiToolsPreviews = listOf(
        AiToolPreviewData("AI Director 8.0", "STUDIO", Color(0xFF00E5FF)),
        AiToolPreviewData("AI Avatar Creator", "NEW", RadiantPink),
        AiToolPreviewData("Auto Captions", "POPULAR", ElectricBlue),
        AiToolPreviewData("Magic Eraser", "PRO", DeepPurple),
        AiToolPreviewData("4K Upscaler", "PRO", NeonIndigo)
    )

    val scrollState = rememberScrollState()

    // Infinite transition for glowing animations & floating light effects
    val infiniteTransition = rememberInfiniteTransition(label = "hero_glow")
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "plus_glow_scale"
    )
    val heroGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_bg_glow"
    )
    val particleAlpha by infiniteTransition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.60f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "particle_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .verticalScroll(scrollState)
            .padding(bottom = 100.dp)
    ) {
        // Top App Bar Header with Logo & Naeem Developer Profile
        HomeScreenTopHeader(glowScale = glowScale)

        // Search Bar Preview Card
        HomeScreenSearchBar()

        Spacer(modifier = Modifier.height(14.dp))

        // ==========================================
        // Top 2 Tabs: "Video" | "Photo"
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CharcoalSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Video Tab Button
            val isVideoActive = homeModeTab == "Video"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isVideoActive) Brush.horizontalGradient(listOf(ElectricBlue, DeepPurple))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable { homeModeTab = "Video" }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.MovieFilter,
                        contentDescription = "Video",
                        tint = if (isVideoActive) TextPrimary else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Video",
                        color = if (isVideoActive) TextPrimary else TextMuted,
                        fontSize = 14.sp,
                        fontWeight = if (isVideoActive) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }

            // Photo Tab Button
            val isPhotoActive = homeModeTab == "Photo"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isPhotoActive) Brush.horizontalGradient(listOf(RadiantPink, DeepPurple))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .clickable { homeModeTab = "Photo" }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Photo",
                        tint = if (isPhotoActive) TextPrimary else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Photo",
                        color = if (isPhotoActive) TextPrimary else TextMuted,
                        fontSize = 14.sp,
                        fontWeight = if (isPhotoActive) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ⚡ 1-Tap Quick Pro Studio Tools Bar
        HomeScreenQuickStudioRow(
            onNavigateToTextToVideo = onNavigateToTextToVideo,
            onNavigateToMotionTracking = onNavigateToMotionTracking,
            onNavigateToObjectRemover = onNavigateToObjectRemover,
            onNavigateToAutoReframe = onNavigateToAutoReframe,
            onNavigateToColorLab = onNavigateToColorLab,
            onNavigateToAudioLab = onNavigateToAudioLab,
            onNavigateToSpeedRamp = onNavigateToSpeedRamp,
            onNavigateToMasking = onNavigateToMasking,
            onNavigateToTransitions = onNavigateToTransitions,
            onNavigateToEffects = onNavigateToEffects,
            onNavigateToSmartCut = onNavigateToSmartCut,
            onNavigateToCreatorHub = onNavigateToCreatorHub,
            onOpenDemoVideo = onOpenDemoVideo,
            onOpenUrduEditor = onOpenDemoVideo,
            onOpenPhotoEditor = onOpenPhotoEditor,
            onNavigateToRemoveBg = onNavigateToRemoveBg,
            onNewProjectClick = onNewProjectClick,
            onNavigateToBasicEditor = onNavigateToBasicEditor,
            onNavigateToCricketPro = onNavigateToCricketPro
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (homeModeTab == "Photo") {
            // ==========================================
            // PHOTO FILTER STUDIO (Identical 15 Filters Engine)
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = RadiantPink.copy(alpha = 0.8f),
                    borderWidth = 1.5.dp
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // AI Hero Studio Background
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_studio_bg_1785515965627),
                            contentDescription = "Photo Filter Background",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(28.dp))
                        )

                        // Dark Scrim Overlay
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            ObsidianBackground.copy(alpha = 0.55f),
                                            CharcoalSurface.copy(alpha = 0.75f),
                                            ObsidianBackground.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.sweepGradient(
                                                    listOf(RadiantPink, ElectricBlue, DeepPurple, RadiantPink)
                                                )
                                            )
                                            .clickable { onOpenPhotoPicker() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column {
                                        Text(
                                            text = "Photo Filter Studio",
                                            color = TextPrimary,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "15 Cinema Filters • 1080p HD Export",
                                            color = RadiantPink,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(RadiantPink.copy(alpha = 0.25f))
                                        .border(1.dp, RadiantPink, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "15 FILTERS",
                                        color = RadiantPink,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Apply the exact same cinematic GPU color science from Video directly to your photos. Real-time intensity slider & instant before/after hold comparison.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // 15 Filters Live Photo Preview Strip
                            val samplePortraitBmp = remember {
                                try {
                                    BitmapFactory.decodeResource(context.resources, R.drawable.user_black_kurta_portrait_1787388838760)
                                } catch (e: Exception) {
                                    null
                                }
                            }
                            FilterThumbnailBar(
                                sourceBitmap = samplePortraitBmp,
                                selectedFilterId = "serp_cinematic_pro",
                                onFilterSelected = { onOpenPhotoEditor(null) },
                                thumbnailSize = 72.dp,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Primary Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenPhotoPicker() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RadiantPink,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .height(48.dp)
                                        .testTag("home_photo_select_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Select",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = { onOpenCamera() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CharcoalSurfaceVariant,
                                        contentColor = RadiantPink
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(1.dp, RadiantPink.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                        .testTag("home_photo_camera_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Camera",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = { onOpenPhotoEditor(null) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CharcoalSurfaceVariant,
                                        contentColor = ElectricBlue
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .height(48.dp)
                                        .border(1.dp, ElectricBlue.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                        .testTag("home_photo_demo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Demo",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ==========================================
            // PRO PHOTO STUDIO SUITE (8 Tools Grid)
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pro Photo Tools Suite 📸",
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "PicsArt Pro Tools",
                        color = RadiantPink,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Photo Tools Grid Rows
                val photoToolsList = listOf(
                    Triple("15 Filters", "Cinema & Retro", Icons.Default.Filter to RadiantPink),
                    Triple("PicsArt Pro", "Double Exp & Splash", Icons.Default.AutoAwesome to ElectricBlue),
                    Triple("BG Remover", "Instant Cutout", Icons.Default.Layers to Color(0xFF00E676)),
                    Triple("Urdu Shayari 📜", "Love & Quotes", Icons.Default.FormatQuote to RadiantPink),
                    Triple("Beautify", "Face & Skin Retouch", Icons.Default.Face to Color(0xFFFF4081)),
                    Triple("Shapes & Frames", "Aesthetic Borders", Icons.Default.Crop to Color(0xFFFFD700)),
                    Triple("Mask & Light", "Prism & Leaks", Icons.Default.ShowChart to DeepPurple),
                    Triple("35+ Stickers", "Emojis & Badges", Icons.Default.EmojiEmotions to Color(0xFF00E5FF))
                )

                for (i in photoToolsList.indices step 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (j in 0..1) {
                            val item = photoToolsList[i + j]
                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (item.first.contains("BG Remover")) onNavigateToRemoveBg()
                                        else onOpenPhotoEditor(null)
                                    },
                                shape = RoundedCornerShape(18.dp),
                                backgroundColor = CharcoalSurface
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(item.third.second.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.third.first,
                                            contentDescription = item.first,
                                            tint = item.third.second,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = item.first,
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = item.second,
                                            color = TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // ==========================================
            // 1. Start New Project (Hero Card with AI Cyberpunk Girl Background)
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
            // Ambient animated background glow
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ElectricBlue.copy(alpha = heroGlowAlpha * 0.55f),
                                DeepPurple.copy(alpha = heroGlowAlpha * 0.45f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // GlassCard with AI-Generated Cyberpunk Background & Scrim Overlay
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                backgroundColor = Color.Transparent,
                borderColor = ElectricBlue.copy(alpha = heroGlowAlpha),
                borderWidth = 1.5.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // AI-Generated Background Image: Futuristic Cinematic AI Studio with Cameras & Holograms
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_studio_bg_1785515965627),
                        contentDescription = "AI Video Editing Studio Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(28.dp))
                    )

                    // Soft Dark Overlay (35% average alpha) for clear text readability & vivid background artwork
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianBackground.copy(alpha = 0.35f),
                                        CharcoalSurface.copy(alpha = 0.45f),
                                        ObsidianBackground.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    )

                    // Subtle moving light effects & glowing particles
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        RadiantPink.copy(alpha = particleAlpha * 0.25f),
                                        ElectricBlue.copy(alpha = particleAlpha * 0.15f),
                                        Color.Transparent
                                    ),
                                    radius = 500f
                                )
                            )
                    )

                    // Hero Content Column
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Header Row with Title, Subtitle, Quick Create badge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Improved Animated Glowing Ring "+" Button
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .scale(glowScale)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    ElectricBlue,
                                                    RadiantPink,
                                                    DeepPurple,
                                                    ElectricBlue
                                                )
                                            )
                                        )
                                        .clickable { onOpenVideoPicker() }
                                        .padding(3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(
                                                        CharcoalSurface.copy(alpha = 0.95f),
                                                        ObsidianBackground
                                                    )
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "New Project",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .padding(start = 14.dp)
                                        .testTag("start_project_button")
                                        .clickable { onOpenVideoPicker() }
                                ) {
                                    Text(
                                        text = "Start New Project",
                                        color = TextPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Import videos or create AI-powered content instantly.",
                                        color = TextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }

                            // Premium Glowing "Quick Create" Badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                ElectricBlue.copy(alpha = 0.35f),
                                                RadiantPink.copy(alpha = 0.35f)
                                            )
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        Brush.horizontalGradient(listOf(ElectricBlue, RadiantPink)),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.FlashOn,
                                        contentDescription = null,
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = " QUICK CREATE",
                                        color = TextPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Local Studio Indicator & Latest Project Shortcut
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.CloudDone,
                                    contentDescription = "Local Studio",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (recentUnifiedProjects.isEmpty()) {
                                        " On-Device Studio"
                                    } else {
                                        " ${recentUnifiedProjects.size} Saved Projects"
                                    },
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            val latestProject = recentUnifiedProjects.firstOrNull()
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalSurfaceVariant.copy(alpha = 0.8f))
                                    .clickable {
                                        if (latestProject != null) openRecentRecord(latestProject)
                                        else onOpenVideoPicker()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = RadiantPink,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = if (latestProject != null) " Resume: ${latestProject.title}" else " Import Video",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Four Premium Action Buttons: Import Video, Open .vcp, Camera, AI Generate ✨
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Action 1: Import Video
                                Box(
                                    modifier = Modifier
                                        .testTag("home_import_video")
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(ElectricBlue, DeepPurple))
                                        )
                                        .clickable { onOpenVideoPicker() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = " Import Video",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Action 2: Open .vcp Project File
                                Box(
                                    modifier = Modifier
                                        .testTag("home_open_vcp_project")
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.9f))
                                        .border(1.dp, ElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                        .clickable { onOpenProjectFile() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            tint = ElectricBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = " Open .vcp",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Action 3: Camera
                                Box(
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.9f))
                                        .border(1.dp, RadiantPink.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                        .clickable { onOpenCamera() }
                                        .padding(vertical = 14.dp)
                                        .testTag("home_video_camera_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = RadiantPink,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = " Camera",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Action 4: AI Generate ✨
                                Box(
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(RadiantPink, DeepPurple))
                                        )
                                        .clickable { onNavigateToAiTools() }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = " AI Generate ✨",
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Action 5: Try Demo Video 🎬 (Premium Glow)
                            Box(
                                modifier = Modifier
                                    .testTag("home_try_demo_video")
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(ElectricBlue, RadiantPink))
                                    )
                                    .clickable { onOpenDemoVideo() }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "  Try with Demo Video 🎬",
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ==========================================
        // AI DIRECTOR STUDIO 6.0 (FLAGSHIP SUITE)
        // ==========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = CharcoalSurface,
                borderColor = Color(0xFF00E5FF).copy(alpha = 0.8f),
                borderWidth = 1.5.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.sweepGradient(
                                            listOf(Color(0xFF00E5FF), Color(0xFF9D4EDD), Color(0xFFFF2A85), Color(0xFF00E5FF))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "AI DIRECTOR STUDIO 6.0",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF9D4EDD).copy(alpha = 0.3f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text("NEW", color = Color(0xFF9D4EDD), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "Automated Cinematic Planning • Bible • Shots",
                                    color = Color(0xFF00E5FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Text(
                        text = "Full-scale director workspace: 3-Act story structure, Character Bible continuity, 22+ cinematic shot types, and -14 LUFS beat-synced mastering.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNavigateToAIDirector,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF00E5FF),
                                contentColor = Color.Black
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(44.dp)
                                .testTag("home_launch_ai_director")
                        ) {
                            Icon(Icons.Default.MovieFilter, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Launch Studio", fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }

                        Button(
                            onClick = onNavigateToCharacterBible,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CharcoalSurfaceVariant,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .border(1.dp, Color(0xFF9D4EDD).copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .testTag("home_launch_character_bible")
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF9D4EDD))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Char Bible", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ==========================================
        // PRO VIDEO STUDIO SUITE (8 Tools Grid)
        // ==========================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pro Video Tools Suite 🎬",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "50+ CapCut Tools",
                    color = ElectricBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Video Tools Grid Rows
            val videoToolsList = listOf(
                Triple("50+ CapCut FX", "Glitch • Shake • RGB", Icons.Default.AutoAwesome to RadiantPink),
                Triple("Urdu Shayari 📜", "Quotes & Poetry", Icons.Default.FormatQuote to ElectricBlue),
                Triple("Auto Captions", "Karaoke Subtitles", Icons.Default.Subtitles to NeonIndigo),
                Triple("BG Remover", "Zero Green Screen", Icons.Default.BlurLinear to Color(0xFF00E676)),
                Triple("Speed Curves", "Velocity Montage", Icons.Default.Speed to ElectricBlue),
                Triple("Voice FX & Audio", "Robot • Bass • SFX", Icons.Default.VolumeUp to Color(0xFFFFAB00)),
                Triple("AI 4K Enhancer", "SteadyCam Stabilizer", Icons.Default.HighQuality to Color(0xFF00E5FF)),
                Triple("Timeline Studio", "Multi-Track & PiP", Icons.Default.Layers to DeepPurple)
            )

            for (i in videoToolsList.indices step 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (j in 0..1) {
                        val item = videoToolsList[i + j]
                        GlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (item.first.contains("BG Remover")) onNavigateToRemoveBg()
                                    else onOpenDemoVideo()
                                },
                            shape = RoundedCornerShape(18.dp),
                            backgroundColor = CharcoalSurface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(item.third.second.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.third.first,
                                        contentDescription = item.first,
                                        tint = item.third.second,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = item.first,
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.second,
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 2. Featured Bento Studio (Redesigned)
        // ==========================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Featured Bento Studio",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Explore All",
                color = ElectricBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onNavigateToAiTools() }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bento Grid Rows (Interactive Cards)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Bento Row 1: AI Auto Cut (Left) & Trending Templates (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1: AI Auto Cut
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(160.dp)
                        .clickable { onNavigateToAiTools() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = DeepPurple.copy(alpha = 0.5f),
                    borderWidth = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(DeepPurple.copy(alpha = 0.3f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCut,
                                    contentDescription = "Auto Cut",
                                    tint = DeepPurple,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Animated NEW badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepPurple)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "NEW ✨",
                                    color = TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "SMART TOOL",
                                color = ElectricBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "AI Auto Cut",
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Remove silence & scenes",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Card 2: Trending Templates (Visual Card with Image Thumbnail)
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(160.dp)
                        .clickable { onNavigateToTemplates() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.thumb_sunset_1785491163192),
                            contentDescription = "Trending Templates",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                        )

                        // Dark Gradient Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.25f),
                                            Color.Black.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RadiantPink)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "HOT 🔥",
                                    color = TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Column {
                                Text(
                                    text = "VIRAL STUDIO",
                                    color = Color(0xFFFFD700),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = "Trending Templates",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Bento Row 2: Recent Drafts (Left) & AI Magic Tools (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 3: Recent Drafts
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .clickable { onNavigateToProjects() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(ElectricBlue)
                                        .border(1.5.dp, ObsidianBackground, CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(DeepPurple)
                                        .border(1.5.dp, ObsidianBackground, CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(CharcoalSurfaceVariant)
                                        .border(1.5.dp, ObsidianBackground, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${recentUnifiedProjects.size}",
                                        color = TextPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CharcoalSurfaceVariant)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${recentUnifiedProjects.size} SAVED",
                                    color = TextMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "WORKSPACE",
                                color = TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Recent Drafts",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Card 4: AI Magic Tools
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .clickable { onNavigateToAiTools() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface,
                    borderColor = RadiantPink.copy(alpha = 0.4f),
                    borderWidth = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(RadiantPink.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Magic Tools",
                                    tint = RadiantPink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(ProBadgeStart, ProBadgeEnd)
                                        )
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "PRO ⭐",
                                    color = TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "CREATIVE SUITE",
                                color = RadiantPink,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "AI Magic Tools",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Bento Row 3: Text to Video (Left) & Image to Video (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 5: Text to Video
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .clickable { onNavigateToAiTools() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(ElectricBlue.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TextFields,
                                    contentDescription = "Text to Video",
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ElectricBlue)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "TRENDING",
                                    color = TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "GENERATIVE",
                                color = ElectricBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Text to Video",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Card 6: Image to Video (Visual Card with Image Thumbnail)
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .height(140.dp)
                        .clickable { onNavigateToAiTools() },
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = CharcoalSurface
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.thumb_cyberpunk_1785491147932),
                            contentDescription = "Image to Video",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                        )

                        // Dark Gradient Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.3f),
                                            Color.Black.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepPurple)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "NEW ✨",
                                    color = TextPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Column {
                                Text(
                                    text = "ANIMATION",
                                    color = RadiantPink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    text = "Image to Video",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==========================================
        // 3. Upgrade Banner (Luxury Pro Membership)
        // ==========================================
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = Color.Transparent,
                borderColor = Color(0xFFFFD700).copy(alpha = 0.6f),
                borderWidth = 1.5.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF2E114D), // Deep royal purple
                                    Color(0xFF1E0E38),
                                    Color(0xFF3B122B)
                                )
                            )
                        )
                ) {
                    // Ambient gold glow
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFF59E0B).copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Top Header with Crown Icon & VisionCut AI Pro Title
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFF59E0B), Color(0xFFFBBF24))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = "Crown",
                                        tint = Color.Black,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = "VisionCut AI Pro",
                                        color = Color(0xFFFBBF24),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        text = "VIP UNLIMITED ACCESS",
                                        color = TextMuted,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Pro VIP badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF59E0B).copy(alpha = 0.2f))
                                    .border(1.dp, Color(0xFFFBBF24), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "PRO VIP",
                                    color = Color(0xFFFBBF24),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Unlock Premium Editing",
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Features List
                        val features = listOf(
                            "4K Export",
                            "AI Video Generator",
                            "Unlimited Templates",
                            "No Watermark",
                            "Faster Rendering"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            features.forEach { feature ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = feature,
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Glowing "Upgrade" Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFF59E0B), Color(0xFFFBBF24), RadiantPink)
                                    )
                                )
                                .clickable { showProjectSheet = true }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Upgrade to VisionCut Pro",
                                    color = Color.Black,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Recent Projects Header & List
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Projects",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "View All",
                color = ElectricBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .testTag("home_view_all_projects")
                    .clickable { onNavigateToProjects() }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (recentUnifiedProjects.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.testTag("home_recent_projects_row")
            ) {
                items(recentUnifiedProjects.take(10), key = { it.id }) { project ->
                    val isMediaMissing = recentMissingMediaMap[project.id] == true
                    val thumbModel = remember(project.thumbnailPath) {
                        val raw = project.thumbnailPath.trim()
                        when {
                            raw.isBlank() -> null
                            raw.contains("://") -> raw
                            else -> {
                                val file = File(raw)
                                if (file.exists() && file.isFile && file.length() > 0L) file else null
                            }
                        }
                    }

                    GlassCard(
                        modifier = Modifier
                            .width(220.dp)
                            .testTag("home_recent_project_${project.id}")
                            .clickable { openRecentRecord(project) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(125.dp)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(CharcoalSurfaceVariant, DeepPurple.copy(alpha = 0.4f))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumbModel != null) {
                                    AsyncImage(
                                        model = thumbModel,
                                        contentDescription = project.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (project.primarySource == ProjectSourceType.TEXT_TO_VIDEO) {
                                            Icons.Default.AutoAwesome
                                        } else {
                                            Icons.Default.MovieFilter
                                        },
                                        contentDescription = project.title,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(CharcoalSurface.copy(alpha = 0.8f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Open project",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                // Source Badge
                                val sourceBadge = when (project.primarySource) {
                                    ProjectSourceType.VCP_FILE -> ".VCP"
                                    ProjectSourceType.TEXT_TO_VIDEO -> "AI STUDIO"
                                    ProjectSourceType.ROOM_PROJECT -> "TIMELINE"
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when (project.primarySource) {
                                                ProjectSourceType.VCP_FILE -> ElectricBlue
                                                ProjectSourceType.TEXT_TO_VIDEO -> RadiantPink
                                                ProjectSourceType.ROOM_PROJECT -> NeonIndigo
                                            }
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = sourceBadge,
                                        color = TextPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                // Duration / Scene count Pill
                                val pillText = when {
                                    project.durationMs > 0L -> {
                                        val sec = (project.durationMs / 1000L).coerceAtLeast(1L)
                                        String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L)
                                    }
                                    project.primarySource == ProjectSourceType.TEXT_TO_VIDEO && project.sceneCount > 0 -> {
                                        "${project.sceneCount} scenes"
                                    }
                                    else -> null
                                }
                                if (pillText != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.75f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = pillText,
                                            color = TextPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = project.title,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            isMediaMissing -> "Missing Media"
                                            project.primarySource == ProjectSourceType.VCP_FILE -> "${project.vcpProject?.speed ?: 1f}x Speed"
                                            project.primarySource == ProjectSourceType.TEXT_TO_VIDEO -> "Text-to-Video"
                                            else -> "Timeline Draft"
                                        },
                                        color = if (isMediaMissing) Color(0xFFFFB74D) else NeonIndigo,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = ProjectFileManager.formatLastEditedTime(project.lastModifiedMs),
                                        color = TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("home_recent_empty_state"),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No Recent Projects",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Import a video or open a .vcp project file to start editing.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onOpenVideoPicker,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Import", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // AI Tools Section Header & Preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = RadiantPink,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = " AI Editing Suite",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Explore All",
                color = ElectricBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .testTag("home_explore_ai")
                    .clickable { onNavigateToAiTools() }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(aiToolsPreviews) { tool ->
                GlassCard(
                    modifier = Modifier
                        .width(150.dp)
                        .clickable { onNavigateToAiTools() },
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tool.iconBg.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = tool.iconBg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(tool.iconBg.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tool.badge,
                                    color = tool.iconBg,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = tool.name,
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Next-Gen AI",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Privacy Policy & MLKit Data Processing Card
        var showPrivacyDialog by remember { mutableStateOf(false) }

        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            backgroundColor = CharcoalSurface,
            onClick = { showPrivacyDialog = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Privacy Policy",
                        tint = ElectricBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Privacy & MLKit Data Policy",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "100% On-Device AI • No Cloud Data Transfer",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
                Text(
                    text = "View",
                    color = ElectricBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (showPrivacyDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                title = {
                    Text(
                        text = "Privacy Policy & MLKit Data",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "VisionCutAI uses Google MLKit Selfie Segmentation to provide real-time background removal and green screen effects.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "• All MLKit AI processing happens 100% locally on your device.\n• No video frames, images, or personal metadata are ever sent to external servers.\n• Project files (.vcp) are stored strictly in your local Documents folder.\n• You retain full ownership and control over all media created in VisionCutAI.",
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = { showPrivacyDialog = false },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Text("Got it", color = TextPrimary)
                    }
                },
                containerColor = CharcoalSurface
            )
        }
    }

    // Modal Bottom Sheet Preview for Project Quick Actions
    if (showProjectSheet) {
        ModalBottomSheet(
            onDismissRequest = { showProjectSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = CharcoalSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "New VisionCut Project",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aspect Ratio: $selectedAspectRatio • Ready for AI Timeline",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    onClick = {
                        showProjectSheet = false
                        onOpenVideoPicker()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = ElectricBlue
                        )
                        Text(
                            text = "  Select Video Clips from Gallery",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    onClick = {
                        showProjectSheet = false
                        onOpenDemoVideo()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = ElectricBlue
                        )
                        Text(
                            text = "  Try with Demo Video 🎬",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    onClick = {
                        showProjectSheet = false
                        onNavigateToAiTools()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = RadiantPink
                        )
                        Text(
                            text = "  Generate with AI Text-to-Video",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(30.dp))
            }
        }
    }
}
