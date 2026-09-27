package com.example.ui.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.core.content.ContextCompat
import com.example.ui.components.BottomNavBar
import com.example.ui.components.NavTab
import com.example.ui.screens.AIDirectorStudioScreen
import com.example.ui.screens.AIProviderSettingsScreen
import com.example.ui.screens.AiToolsScreen
import com.example.ui.screens.AudioLabScreen
import com.example.ui.screens.AutoReframeScreen
import com.example.ui.screens.BasicEditScreen
import com.example.ui.screens.CharacterBibleScreen
import com.example.ui.screens.ColorLabScreen
import com.example.ui.screens.CreatorAIHubScreen
import com.example.ui.screens.EffectsStudioScreen
import com.example.ui.screens.FinalCutComparisonScreen
import com.example.ui.screens.FinalCutStudioScreen
import com.example.ui.screens.FinalProductionReportScreen
import com.example.ui.screens.GenerationQueueScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MaskingScreen
import com.example.ui.screens.MotionTrackingScreen
import com.example.ui.screens.ObjectRemovalScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.ProductionBoardScreen
import com.example.ui.screens.ProductionReviewScreen
import com.example.ui.screens.ProductionShotQueueScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.RemoveBackgroundScreen
import com.example.ui.screens.SmartCutScreen
import com.example.ui.screens.SpeedRampScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TextToVideoScreen
import com.example.ui.screens.TimelineEditorScreen
import com.example.ui.screens.TransitionStudioScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

enum class AppScreen {
    SPLASH,
    ONBOARDING,
    WELCOME,
    MAIN,
    EDITOR,
    REMOVE_BG,
    VIDEO_EDITOR,
    PHOTO_EDITOR,
    SMART_CUT,
    CREATOR_AI_HUB,
    MOTION_TRACKING,
    OBJECT_REMOVER,
    AUTO_REFRAME,
    COLOR_LAB,
    AUDIO_LAB,
    SPEED_RAMP,
    MASKING,
    TRANSITION_STUDIO,
    EFFECTS_STUDIO,
    TEXT_TO_VIDEO,
    AI_DIRECTOR_STUDIO,
    CHARACTER_BIBLE,
    PRODUCTION_BOARD,
    PRODUCTION_QUEUE,
    PRODUCTION_REVIEW,
    FINAL_CUT_STUDIO,
    FINAL_CUT_COMPARISON,
    FINAL_PRODUCTION_REPORT,
    AI_PROVIDER_SETTINGS,
    GENERATION_QUEUE,
    BASIC_EDITOR
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    initialVideoUri: Uri? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentScreen by remember { mutableStateOf(AppScreen.SPLASH) }
    var currentNavTab by remember { mutableStateOf(NavTab.HOME) }
    var showPreviewMenu by remember { mutableStateOf(false) }

    var selectedVideoUri by remember { mutableStateOf<Uri?>(initialVideoUri) }
    var selectedVideoFileName by remember {
        mutableStateOf(
            initialVideoUri?.let { getFileNameFromUri(context, it) } ?: "Imported Video"
        )
    }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var activeVcpProjectData by remember { mutableStateOf<com.example.domain.model.VisionCutProjectData?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedPhotoUri = uri
        currentScreen = AppScreen.PHOTO_EDITOR
    }

    val vcpFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loadedProject = com.example.engine.ProjectFileManager.loadProjectFromUri(context, uri)
                if (loadedProject != null) {
                    activeVcpProjectData = loadedProject
                    selectedVideoUri = if (loadedProject.videoUri.isNotBlank()) Uri.parse(loadedProject.videoUri) else null
                    selectedVideoFileName = loadedProject.name
                    currentScreen = AppScreen.VIDEO_EDITOR
                    snackbarHostState.showSnackbar("Opened .vcp project: ${loadedProject.name}")
                } else {
                    snackbarHostState.showSnackbar("Could not parse .vcp project file")
                }
            }
        }
    }

    fun openVcpProjectPicker() {
        try {
            vcpFilePickerLauncher.launch(arrayOf("*/*"))
        } catch (e: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Unable to launch file picker") }
        }
    }

    LaunchedEffect(initialVideoUri) {
        if (initialVideoUri != null) {
            selectedVideoUri = initialVideoUri
            selectedVideoFileName = getFileNameFromUri(context, initialVideoUri) ?: "Imported Video"
            currentScreen = AppScreen.VIDEO_EDITOR
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedVideoUri = uri
            selectedVideoFileName = getFileNameFromUri(context, uri) ?: "Selected_Video.mp4"
            currentScreen = AppScreen.VIDEO_EDITOR
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Please select a video")
            }
        }
    }

    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            videoPickerLauncher.launch("video/*")
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Storage access permission needed to pick videos")
            }
            // Fallback launch for standard system picker
            videoPickerLauncher.launch("video/*")
        }
    }

    fun openVideoPicker() {
        val hasPermission = ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED
        if (hasPermission || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            videoPickerLauncher.launch("video/*")
        } else {
            permissionLauncher.launch(permissionToRequest)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        // Main Screen Content based on currentScreen
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_transition"
        ) { screen ->
            when (screen) {
                AppScreen.SPLASH -> {
                    SplashScreen(
                        onNavigateNext = {
                            currentScreen = AppScreen.MAIN
                            currentNavTab = NavTab.HOME
                        }
                    )
                }

                AppScreen.ONBOARDING -> {
                    OnboardingScreen(
                        onSkip = { currentScreen = AppScreen.WELCOME },
                        onGetStarted = { currentScreen = AppScreen.WELCOME }
                    )
                }

                AppScreen.WELCOME -> {
                    WelcomeScreen(
                        onSignIn = {
                            currentScreen = AppScreen.MAIN
                            currentNavTab = NavTab.HOME
                            scope.launch {
                                snackbarHostState.showSnackbar("Signed in successfully to VisionCut AI")
                            }
                        },
                        onCreateAccount = {
                            currentScreen = AppScreen.MAIN
                            currentNavTab = NavTab.HOME
                            scope.launch {
                                snackbarHostState.showSnackbar("Account created! Welcome to VisionCut AI")
                            }
                        },
                        onContinueAsGuest = {
                            currentScreen = AppScreen.MAIN
                            currentNavTab = NavTab.HOME
                            scope.launch {
                                snackbarHostState.showSnackbar("Continuing as Guest Mode")
                            }
                        }
                    )
                }

                AppScreen.MAIN -> {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = ObsidianBackground,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            BottomNavBar(
                                currentTab = currentNavTab,
                                onTabSelected = { currentNavTab = it }
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                com.example.ui.components.RenderQueueNotificationBar()
                                Box(modifier = Modifier.weight(1f)) {
                                    AnimatedContent(
                                        targetState = currentNavTab,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "tab_transition"
                                    ) { tab ->
                                when (tab) {
                                    NavTab.HOME -> {
                                        HomeScreen(
                                            onNewProjectClick = {
                                                activeVcpProjectData = null
                                                currentScreen = AppScreen.EDITOR
                                            },
                                            onOpenProjectFile = { openVcpProjectPicker() },
                                            onLoadVcpProject = { proj ->
                                                activeVcpProjectData = proj
                                                selectedVideoUri = if (proj.videoUri.isNotBlank()) Uri.parse(proj.videoUri) else null
                                                selectedVideoFileName = proj.name
                                                currentScreen = AppScreen.VIDEO_EDITOR
                                            },
                                            onNavigateToTemplates = { currentNavTab = NavTab.TEMPLATES },
                                            onNavigateToAiTools = { currentNavTab = NavTab.AI_TOOLS },
                                            onNavigateToProjects = { currentNavTab = NavTab.PROJECTS },
                                            onNavigateToRemoveBg = { currentScreen = AppScreen.REMOVE_BG },
                                            onOpenVideoPicker = {
                                                activeVcpProjectData = null
                                                openVideoPicker()
                                            },
                                            onOpenPhotoPicker = { photoPickerLauncher.launch("image/*") },
                                            onOpenPhotoEditor = { uri ->
                                                selectedPhotoUri = uri
                                                currentScreen = AppScreen.PHOTO_EDITOR
                                            },
                                            onOpenDemoVideo = {
                                                activeVcpProjectData = null
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                selectedVideoFileName = "VisionCut_Demo_Sample.mp4"
                                                currentScreen = AppScreen.VIDEO_EDITOR
                                            },
                                            onNavigateToSmartCut = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.SMART_CUT
                                            },
                                            onNavigateToCreatorHub = {
                                                currentScreen = AppScreen.CREATOR_AI_HUB
                                            },
                                            onNavigateToMotionTracking = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.MOTION_TRACKING
                                            },
                                            onNavigateToObjectRemover = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.OBJECT_REMOVER
                                            },
                                            onNavigateToAutoReframe = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.AUTO_REFRAME
                                            },
                                            onNavigateToColorLab = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.COLOR_LAB
                                            },
                                            onNavigateToAudioLab = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.AUDIO_LAB
                                            },
                                            onNavigateToSpeedRamp = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.SPEED_RAMP
                                            },
                                            onNavigateToMasking = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.MASKING
                                            },
                                            onNavigateToTransitions = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.TRANSITION_STUDIO
                                            },
                                            onNavigateToEffects = {
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                currentScreen = AppScreen.EFFECTS_STUDIO
                                            },
                                            onNavigateToTextToVideo = {
                                                currentScreen = AppScreen.TEXT_TO_VIDEO
                                            },
                                            onNavigateToAIDirector = {
                                                currentScreen = AppScreen.AI_DIRECTOR_STUDIO
                                            },
                                            onNavigateToCharacterBible = {
                                                currentScreen = AppScreen.CHARACTER_BIBLE
                                            },
                                            onNavigateToBasicEditor = {
                                                if (selectedVideoUri == null) {
                                                    selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                    selectedVideoFileName = "VisionCut_Demo_Sample.mp4"
                                                }
                                                currentScreen = AppScreen.BASIC_EDITOR
                                            }
                                        )
                                    }

                                    NavTab.TEMPLATES -> {
                                        TemplatesScreen(
                                            onUseTemplate = { template ->
                                                activeVcpProjectData = null
                                                selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                selectedVideoFileName = "${template.title}.mp4"
                                                currentScreen = AppScreen.VIDEO_EDITOR
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Loaded template: ${template.title} in Video Studio")
                                                }
                                            }
                                        )
                                    }

                                    NavTab.AI_TOOLS -> {
                                        AiToolsScreen(
                                            onOpenRemoveBg = { currentScreen = AppScreen.REMOVE_BG },
                                            onOpenVideoEditor = { uri, fileName ->
                                                activeVcpProjectData = null
                                                selectedVideoUri = uri
                                                selectedVideoFileName = fileName
                                                currentScreen = AppScreen.VIDEO_EDITOR
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Opened $fileName in Video Studio")
                                                }
                                            },
                                            onOpenTextToVideo = {
                                                currentScreen = AppScreen.TEXT_TO_VIDEO
                                            },
                                            onOpenAIDirector = {
                                                currentScreen = AppScreen.AI_DIRECTOR_STUDIO
                                            },
                                            onOpenCharacterBible = {
                                                currentScreen = AppScreen.CHARACTER_BIBLE
                                            }
                                        )
                                    }

                                    NavTab.PROJECTS -> {
                                        ProjectsScreen(
                                            onOpenProject = { project ->
                                                currentScreen = AppScreen.EDITOR
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Opened Timeline: ${project.title}")
                                                }
                                            },
                                            onLoadVcpProject = { proj ->
                                                activeVcpProjectData = proj
                                                selectedVideoUri = if (proj.videoUri.isNotBlank()) Uri.parse(proj.videoUri) else null
                                                selectedVideoFileName = proj.name
                                                currentScreen = AppScreen.VIDEO_EDITOR
                                            },
                                            onOpenProjectFile = { openVcpProjectPicker() }
                                        )
                                    }

                                    NavTab.PROFILE -> {
                                        ProfileScreen(
                                            onLogout = {
                                                currentScreen = AppScreen.WELCOME
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Signed out")
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

                AppScreen.EDITOR -> {
                    TimelineEditorScreen(
                        onNavigateBack = { currentScreen = AppScreen.MAIN }
                    )
                }

                AppScreen.REMOVE_BG -> {
                    RemoveBackgroundScreen(
                        onNavigateBack = { currentScreen = AppScreen.MAIN }
                    )
                }

                AppScreen.VIDEO_EDITOR -> {
                    VideoEditorScreen(
                        videoUri = selectedVideoUri,
                        fileName = selectedVideoFileName,
                        initialProjectData = activeVcpProjectData,
                        onNavigateBack = { currentScreen = AppScreen.MAIN },
                        onNextClick = {
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Loaded $selectedVideoFileName into Timeline Editor")
                            }
                        }
                    )
                }

                AppScreen.PHOTO_EDITOR -> {
                    PhotoEditorScreen(
                        initialPhotoUri = selectedPhotoUri,
                        onNavigateBack = { currentScreen = AppScreen.MAIN }
                    )
                }

                AppScreen.SMART_CUT -> {
                    SmartCutScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        videoDurationMs = 30000L,
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplySmartCuts = { cuts ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Applied ${cuts.size} Smart Cut segments to Timeline")
                            }
                        }
                    )
                }

                AppScreen.CREATOR_AI_HUB -> {
                    CreatorAIHubScreen(
                        onBack = { currentScreen = AppScreen.MAIN },
                        onSendToTimeline = { title, script ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Sent \"$title\" script to Timeline")
                            }
                        }
                    )
                }

                AppScreen.MOTION_TRACKING -> {
                    MotionTrackingScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        videoDurationMs = 30000L,
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyTrackingToTimeline = { trackedAttachment ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Applied tracking for ${trackedAttachment.targetType} to Timeline")
                            }
                        }
                    )
                }

                AppScreen.OBJECT_REMOVER -> {
                    ObjectRemovalScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyRemoval = { removalMask ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Object Removal (${removalMask.inpaintMode}) applied with ${removalMask.points.size} points")
                            }
                        }
                    )
                }

                AppScreen.AUTO_REFRAME -> {
                    AutoReframeScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        videoDurationMs = 30000L,
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyReframe = { reframeConfig ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Auto Reframe applied: ${reframeConfig.targetRatio} (${reframeConfig.trackingMode})")
                            }
                        }
                    )
                }

                AppScreen.COLOR_LAB -> {
                    ColorLabScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyColorGrade = { gradeConfig ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Color Grade (${gradeConfig.lutName}) applied to timeline")
                            }
                        }
                    )
                }

                AppScreen.AUDIO_LAB -> {
                    AudioLabScreen(
                        audioUriString = selectedVideoUri?.toString() ?: "",
                        durationMs = 30000L,
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyAudioConfig = { config ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Audio Lab settings applied (Ducking: ${config.isAudioDuckingEnabled}, Voice Clean: ${config.isVoiceEnhanced})")
                            }
                        }
                    )
                }

                AppScreen.SPEED_RAMP -> {
                    SpeedRampScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        videoDurationMs = 30000L,
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplySpeedRamp = { rampConfig ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Speed Ramp applied (${rampConfig.preset.name})")
                            }
                        }
                    )
                }

                AppScreen.MASKING -> {
                    MaskingScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyMask = { maskConfig ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Masking applied (${maskConfig.shape.name} - ${maskConfig.blendMode.name})")
                            }
                        }
                    )
                }

                AppScreen.TRANSITION_STUDIO -> {
                    TransitionStudioScreen(
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyTransition = { transition ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Transition \"${transition.transitionId}\" added to Timeline")
                            }
                        }
                    )
                }

                AppScreen.EFFECTS_STUDIO -> {
                    EffectsStudioScreen(
                        videoUri = selectedVideoUri?.toString() ?: "",
                        onBack = { currentScreen = AppScreen.MAIN },
                        onApplyEffect = { effectPreset, intensity ->
                            currentScreen = AppScreen.EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Effect \"${effectPreset.name}\" ($intensity) applied to Timeline")
                            }
                        }
                    )
                }

                AppScreen.TEXT_TO_VIDEO -> {
                    TextToVideoScreen(
                        onBack = { currentScreen = AppScreen.MAIN },
                        onOpenTimeline = { projectData ->
                            activeVcpProjectData = projectData
                            selectedVideoUri = if (projectData.videoUri.isNotBlank()) Uri.parse(projectData.videoUri) else null
                            selectedVideoFileName = projectData.name
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Loaded AI Generated Project in Multi-Track Timeline")
                            }
                        },
                        onExportVideo = { projectData ->
                            activeVcpProjectData = projectData
                            selectedVideoUri = if (projectData.videoUri.isNotBlank()) Uri.parse(projectData.videoUri) else null
                            selectedVideoFileName = projectData.name
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Ready to Export AI Video (${projectData.name})")
                            }
                        },
                        onOpenProviderSettings = { currentScreen = AppScreen.AI_PROVIDER_SETTINGS },
                        onOpenGenerationQueue = { currentScreen = AppScreen.GENERATION_QUEUE }
                    )
                }

                AppScreen.AI_DIRECTOR_STUDIO -> {
                    AIDirectorStudioScreen(
                        onBack = { currentScreen = AppScreen.MAIN },
                        onOpenTimeline = { projectData ->
                            activeVcpProjectData = projectData
                            selectedVideoUri = if (projectData.videoUri.isNotBlank()) Uri.parse(projectData.videoUri) else null
                            selectedVideoFileName = projectData.name
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Director Plan loaded in Multi-Track Timeline")
                            }
                        },
                        onOpenProviderSettings = { currentScreen = AppScreen.AI_PROVIDER_SETTINGS },
                        onOpenGenerationQueue = { currentScreen = AppScreen.GENERATION_QUEUE },
                        onOpenCharacterBible = { currentScreen = AppScreen.CHARACTER_BIBLE },
                        onOpenProductionBoard = { currentScreen = AppScreen.PRODUCTION_BOARD }
                    )
                }

                AppScreen.PRODUCTION_BOARD -> {
                    ProductionBoardScreen(
                        onNavigateBack = { currentScreen = AppScreen.AI_DIRECTOR_STUDIO },
                        onNavigateToQueue = { currentScreen = AppScreen.PRODUCTION_QUEUE },
                        onNavigateToReview = { sceneId, shotId ->
                            currentScreen = AppScreen.PRODUCTION_REVIEW
                        },
                        onNavigateToCharacterBible = { currentScreen = AppScreen.CHARACTER_BIBLE },
                        onNavigateToFinalCut = { currentScreen = AppScreen.FINAL_CUT_STUDIO }
                    )
                }

                AppScreen.PRODUCTION_QUEUE -> {
                    ProductionShotQueueScreen(
                        onNavigateBack = { currentScreen = AppScreen.PRODUCTION_BOARD },
                        onOpenReview = { sceneId, shotId ->
                            currentScreen = AppScreen.PRODUCTION_REVIEW
                        }
                    )
                }

                AppScreen.PRODUCTION_REVIEW -> {
                    ProductionReviewScreen(
                        sceneId = "scene_1",
                        shotId = "shot_1_1",
                        onNavigateBack = { currentScreen = AppScreen.PRODUCTION_BOARD },
                        onTakeApproved = { shotId, takeId ->
                            scope.launch {
                                snackbarHostState.showSnackbar("Shot Approved & Locked for Timeline Assembly")
                            }
                        }
                    )
                }

                AppScreen.FINAL_CUT_STUDIO -> {
                    FinalCutStudioScreen(
                        projectId = "proj_director_8_master",
                        onNavigateBack = { currentScreen = AppScreen.PRODUCTION_BOARD },
                        onOpenComparison = { currentScreen = AppScreen.FINAL_CUT_COMPARISON },
                        onOpenProductionReport = { currentScreen = AppScreen.FINAL_PRODUCTION_REPORT },
                        onProceedToExport = {
                            selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                            selectedVideoFileName = "Final_Master_8.0.mp4"
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Loaded Final Cut Master in Export Pipeline")
                            }
                        }
                    )
                }

                AppScreen.FINAL_CUT_COMPARISON -> {
                    FinalCutComparisonScreen(
                        projectId = "proj_director_8_master",
                        onNavigateBack = { currentScreen = AppScreen.FINAL_CUT_STUDIO },
                        onApplyVariant = { variant ->
                            scope.launch {
                                snackbarHostState.showSnackbar("Applied '${variant.name}' to project timeline")
                            }
                        }
                    )
                }

                AppScreen.FINAL_PRODUCTION_REPORT -> {
                    FinalProductionReportScreen(
                        projectId = "proj_director_8_master",
                        onNavigateBack = { currentScreen = AppScreen.FINAL_CUT_STUDIO },
                        onProceedToExport = {
                            selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                            selectedVideoFileName = "Final_Master_8.0.mp4"
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Directing to Export Pipeline with Master Media")
                            }
                        }
                    )
                }


                AppScreen.CHARACTER_BIBLE -> {
                    CharacterBibleScreen(
                        onBack = { currentScreen = AppScreen.AI_DIRECTOR_STUDIO }
                    )
                }

                AppScreen.AI_PROVIDER_SETTINGS -> {
                    AIProviderSettingsScreen(
                        onBack = { currentScreen = AppScreen.TEXT_TO_VIDEO },
                        onOpenQueue = { currentScreen = AppScreen.GENERATION_QUEUE }
                    )
                }

                AppScreen.GENERATION_QUEUE -> {
                    GenerationQueueScreen(
                        onBack = { currentScreen = AppScreen.TEXT_TO_VIDEO }
                    )
                }

                AppScreen.BASIC_EDITOR -> {
                    BasicEditScreen(
                        videoUri = selectedVideoUri,
                        videoFileName = selectedVideoFileName,
                        onNavigateBack = { currentScreen = AppScreen.MAIN }
                    )
                }
            }
        }
    }
}

fun getFileNameFromUri(context: Context, uri: Uri): String? {
    var name: String? = null
    if (uri.scheme == "content") {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index != -1) {
                    name = it.getString(index)
                }
            }
        }
    }
    if (name == null) {
        name = uri.path?.let { path ->
            val cut = path.lastIndexOf('/')
            if (cut != -1) path.substring(cut + 1) else path
        }
    }
    return name
}
