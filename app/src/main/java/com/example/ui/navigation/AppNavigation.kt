package com.example.ui.navigation

import android.content.Context
import android.net.Uri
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.domain.repository.CricketProRepository
import com.example.domain.repository.CricketProRepositoryInterface
import com.example.domain.repository.ProjectSourceType
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.ui.components.BottomNavBar
import com.example.ui.components.NavTab
import com.example.ui.screens.AIDirectorStudioScreen
import com.example.ui.screens.AIProviderSettingsScreen
import com.example.ui.screens.AdvancedCricketAnalysisStudioScreen
import com.example.ui.screens.AiToolsScreen
import com.example.ui.screens.AudioLabScreen
import com.example.ui.screens.AutoReframeScreen
import com.example.ui.screens.BasicEditScreen
import com.example.ui.screens.BattingAnalysisStudioScreen
import com.example.ui.screens.BowlingAnalysisStudioScreen
import com.example.ui.screens.BroadcastProductionStudioScreen
import com.example.ui.screens.CameraStudioScreen
import com.example.ui.screens.CharacterBibleScreen
import com.example.ui.screens.ColorLabScreen
import com.example.ui.screens.CreatorAIHubScreen
import com.example.ui.screens.CricketProWorkspaceScreen
import com.example.ui.screens.CricketTacticalStudioScreen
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
import com.example.ui.screens.SmartTrackingStudioScreen
import com.example.ui.screens.SpeedRampScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TextToVideoScreen
import com.example.ui.screens.TimelineEditorScreen
import com.example.ui.screens.TransitionStudioScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.viewmodel.CricketProViewModel
import com.example.ui.viewmodel.CricketProViewModelFactory
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    BASIC_EDITOR,
    CAMERA,
    CRICKET_WORKSPACE,
    CRICKET_BATTING,
    CRICKET_BOWLING,
    CRICKET_TACTICAL,
    CRICKET_TRACKING,
    CRICKET_ADVANCED,
    CRICKET_BROADCAST
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    initialVideoUri: Uri? = null,
    initialScreen: AppScreen = AppScreen.SPLASH,
    initialNavTab: NavTab = NavTab.HOME,
    repository: VisionCutRepository? = null,
    cricketRepository: CricketProRepositoryInterface? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repo = remember(repository, context) { repository ?: VisionCutRepository(context) }
    val resolvedCricketRepo = remember(cricketRepository, context) {
        cricketRepository ?: CricketProRepository(context)
    }
    val cricketViewModel: CricketProViewModel = if (cricketRepository != null) {
        remember(cricketRepository) { CricketProViewModel(cricketRepository) }
    } else {
        viewModel(factory = CricketProViewModelFactory(resolvedCricketRepo))
    }
    var currentScreen by remember { mutableStateOf(initialScreen) }
    var currentNavTab by remember { mutableStateOf(initialNavTab) }
    var showPreviewMenu by remember { mutableStateOf(false) }

    var selectedVideoUri by remember { mutableStateOf<Uri?>(initialVideoUri) }
    var selectedVideoFileName by remember {
        mutableStateOf(
            initialVideoUri?.let { getFileNameFromUri(context, it) } ?: "Imported Video"
        )
    }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var activeVcpProjectData by remember { mutableStateOf<com.example.domain.model.VisionCutProjectData?>(null) }
    var selectedTtvProjectId by remember { mutableStateOf<String?>(null) }
    var selectedRoomProjectId by remember { mutableStateOf<String?>(null) }
    var selectedRoomProjectTitle by remember { mutableStateOf<String?>(null) }
    var selectedBasicProjectId by remember { mutableStateOf<String?>(null) }
    var selectedCricketMatchId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCricketPlayerId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectOpenErrorMessage by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching {
                com.example.engine.GenerationJobScheduler(context).reconcileInterruptedJobs()
            }
        }
    }

    LaunchedEffect(currentScreen) {
        if (currentScreen == AppScreen.MAIN) {
            repo.notifyProjectsChanged()
        }
    }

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
                    selectedTtvProjectId = null
                    selectedRoomProjectId = null
                    selectedRoomProjectTitle = null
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

    fun openProjectById(projectId: String) {
        scope.launch {
            when (val lookup = repo.getProjectById(projectId)) {
                is RepositoryResult.Error -> {
                    projectOpenErrorMessage = lookup.message
                }
                is RepositoryResult.Success -> {
                    val record = lookup.data
                    if (record == null) {
                        repo.notifyProjectsChanged()
                        projectOpenErrorMessage = "This project could not be found. It may have been moved or deleted."
                        return@launch
                    }
                    when (record.primarySource) {
                        ProjectSourceType.VCP_FILE -> {
                            val vcp = record.vcpProject
                            val vcpFileExists = record.filePath.isBlank() || withContext(Dispatchers.IO) {
                                File(record.filePath).exists()
                            }
                            if (vcp == null || !vcpFileExists) {
                                repo.notifyProjectsChanged()
                                projectOpenErrorMessage = "Project file (.vcp) for \"${record.title}\" is missing or inaccessible."
                                return@launch
                            }
                            selectedTtvProjectId = null
                            selectedRoomProjectId = null
                            selectedRoomProjectTitle = null
                            activeVcpProjectData = vcp
                            selectedVideoUri = vcp.videoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                            selectedVideoFileName = vcp.name.ifBlank { record.title }
                            currentScreen = AppScreen.VIDEO_EDITOR
                        }

                        ProjectSourceType.TEXT_TO_VIDEO -> {
                            when (val ttvLookup = repo.getTextToVideoProjectById(record.id)) {
                                is RepositoryResult.Error -> {
                                    projectOpenErrorMessage = ttvLookup.message
                                }
                                is RepositoryResult.Success -> {
                                    if (ttvLookup.data == null) {
                                        repo.notifyProjectsChanged()
                                        projectOpenErrorMessage = "Text-to-Video project \"${record.title}\" could not be loaded."
                                    } else {
                                        selectedTtvProjectId = record.id
                                        selectedRoomProjectId = null
                                        selectedRoomProjectTitle = null
                                        activeVcpProjectData = null
                                        currentScreen = AppScreen.TEXT_TO_VIDEO
                                    }
                                }
                            }
                        }

                        ProjectSourceType.ROOM_PROJECT -> {
                            selectedTtvProjectId = null
                            activeVcpProjectData = null
                            if (VisionCutRepository.isBasicEditorRoomProject(record.roomProject)) {
                                selectedBasicProjectId = record.id
                                selectedRoomProjectId = null
                                selectedRoomProjectTitle = null
                                currentScreen = AppScreen.BASIC_EDITOR
                            } else {
                                selectedBasicProjectId = null
                                selectedRoomProjectId = record.id
                                selectedRoomProjectTitle = record.title
                                currentScreen = AppScreen.EDITOR
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(initialVideoUri) {
        if (initialVideoUri != null) {
            val persisted = com.example.engine.MediaUriManager.persistOrCopyMediaUri(context, initialVideoUri, "video")
            activeVcpProjectData = null
            selectedTtvProjectId = null
            selectedRoomProjectId = null
            selectedRoomProjectTitle = null
            if (!persisted.isPersisted) {
                selectedVideoUri = null
                selectedVideoFileName = getFileNameFromUri(context, initialVideoUri) ?: "Imported Video"
                currentScreen = AppScreen.VIDEO_EDITOR
                snackbarHostState.showSnackbar(
                    persisted.warningMessage
                        ?: "Could not persist access to this video safely. Please choose a local copy or a smaller file."
                )
            } else {
                selectedVideoUri = persisted.effectiveUri
                selectedVideoFileName = getFileNameFromUri(context, persisted.effectiveUri) ?: "Imported Video"
                currentScreen = AppScreen.VIDEO_EDITOR
                persisted.warningMessage?.let { warning ->
                    snackbarHostState.showSnackbar(warning)
                }
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val persisted = com.example.engine.MediaUriManager.persistOrCopyMediaUri(context, uri, "video")
                if (!persisted.isPersisted) {
                    snackbarHostState.showSnackbar(
                        persisted.warningMessage
                            ?: "Could not persist access to this video safely. Refusing to save a temporary reference."
                    )
                    return@launch
                }
                selectedVideoUri = persisted.effectiveUri
                selectedVideoFileName = getFileNameFromUri(context, persisted.effectiveUri) ?: "Selected_Video.mp4"
                activeVcpProjectData = null
                selectedTtvProjectId = null
                selectedRoomProjectId = null
                selectedRoomProjectTitle = null
                currentScreen = AppScreen.VIDEO_EDITOR
                persisted.warningMessage?.let { warning ->
                    snackbarHostState.showSnackbar(warning)
                }
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Please select a video")
            }
        }
    }

    fun openVideoPicker() {
        videoPickerLauncher.launch(arrayOf("video/*"))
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
                                                selectedTtvProjectId = null
                                                selectedRoomProjectId = null
                                                selectedRoomProjectTitle = null
                                                currentScreen = AppScreen.EDITOR
                                            },
                                            onOpenProjectFile = { openVcpProjectPicker() },
                                            onOpenUnifiedProject = { record ->
                                                openProjectById(record.id)
                                            },
                                            onLoadVcpProject = { proj ->
                                                openProjectById(proj.id)
                                            },
                                            repository = repo,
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
                                            onOpenCamera = {
                                                currentScreen = AppScreen.CAMERA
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
                                                selectedTtvProjectId = null
                                                currentScreen = AppScreen.TEXT_TO_VIDEO
                                            },
                                            onNavigateToAIDirector = {
                                                currentScreen = AppScreen.AI_DIRECTOR_STUDIO
                                            },
                                            onNavigateToCharacterBible = {
                                                currentScreen = AppScreen.CHARACTER_BIBLE
                                            },
                                            onNavigateToBasicEditor = {
                                                selectedBasicProjectId = null
                                                if (selectedVideoUri == null) {
                                                    selectedVideoUri = com.example.engine.SampleVideoProvider.getOrCreateDemoVideoUri(context)
                                                    selectedVideoFileName = "VisionCut_Demo_Sample.mp4"
                                                }
                                                currentScreen = AppScreen.BASIC_EDITOR
                                            },
                                            onNavigateToCricketPro = {
                                                currentScreen = AppScreen.CRICKET_WORKSPACE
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
                                                selectedTtvProjectId = null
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
                                            onOpenUnifiedProject = { record ->
                                                openProjectById(record.id)
                                            },
                                            onLoadVcpProject = { proj ->
                                                openProjectById(proj.id)
                                            },
                                            onOpenProjectFile = { openVcpProjectPicker() },
                                            repository = repo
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
                        onNavigateBack = {
                            selectedRoomProjectId = null
                            selectedRoomProjectTitle = null
                            currentScreen = AppScreen.MAIN
                        },
                        initialProjectId = selectedRoomProjectId,
                        initialProjectTitle = selectedRoomProjectTitle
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
                        },
                        onProjectMediaRelinked = { newUri, newName, updatedProject ->
                            selectedVideoUri = newUri
                            selectedVideoFileName = newName
                            if (updatedProject != null) {
                                activeVcpProjectData = updatedProject
                            }
                            repo.notifyProjectsChanged()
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
                        onBack = {
                            selectedTtvProjectId = null
                            currentScreen = AppScreen.MAIN
                        },
                        onOpenTimeline = { projectData ->
                            selectedTtvProjectId = null
                            activeVcpProjectData = projectData
                            selectedVideoUri = if (projectData.videoUri.isNotBlank()) Uri.parse(projectData.videoUri) else null
                            selectedVideoFileName = projectData.name
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Loaded AI Generated Project in Multi-Track Timeline")
                            }
                        },
                        onExportVideo = { projectData ->
                            selectedTtvProjectId = null
                            activeVcpProjectData = projectData
                            selectedVideoUri = if (projectData.videoUri.isNotBlank()) Uri.parse(projectData.videoUri) else null
                            selectedVideoFileName = projectData.name
                            currentScreen = AppScreen.VIDEO_EDITOR
                            scope.launch {
                                snackbarHostState.showSnackbar("Ready to Export AI Video (${projectData.name})")
                            }
                        },
                        onOpenProviderSettings = { currentScreen = AppScreen.AI_PROVIDER_SETTINGS },
                        onOpenGenerationQueue = { currentScreen = AppScreen.GENERATION_QUEUE },
                        initialProjectId = selectedTtvProjectId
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
                        videoUri = selectedVideoUri,
                        onNavigateBack = { currentScreen = AppScreen.PRODUCTION_BOARD },
                        onOpenComparison = { currentScreen = AppScreen.FINAL_CUT_COMPARISON },
                        onOpenProductionReport = { currentScreen = AppScreen.FINAL_PRODUCTION_REPORT },
                        onProceedToExport = {
                            if (selectedVideoUri == null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("No source video is loaded. Select a valid video before exporting.")
                                }
                            } else {
                                currentScreen = AppScreen.VIDEO_EDITOR
                                scope.launch {
                                    snackbarHostState.showSnackbar("Opened selected video in Editor")
                                }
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
                            if (selectedVideoUri == null) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("No source video is loaded. Select a valid video before exporting.")
                                }
                            } else {
                                currentScreen = AppScreen.VIDEO_EDITOR
                                scope.launch {
                                    snackbarHostState.showSnackbar("Opened selected video in Editor")
                                }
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
                        initialProjectId = selectedBasicProjectId,
                        repository = repo,
                        onNavigateBack = {
                            selectedBasicProjectId = null
                            currentScreen = AppScreen.MAIN
                        }
                    )
                }

                AppScreen.CAMERA -> {
                    CameraStudioScreen(
                        onNavigateBack = { currentScreen = AppScreen.MAIN },
                        onOpenPhotoInEditor = { capturedPhotoUri ->
                            selectedPhotoUri = capturedPhotoUri
                            currentScreen = AppScreen.PHOTO_EDITOR
                        },
                        onOpenVideoInEditor = { capturedVideoUri, fileName ->
                            activeVcpProjectData = null
                            selectedTtvProjectId = null
                            selectedRoomProjectId = null
                            selectedRoomProjectTitle = null
                            selectedVideoUri = capturedVideoUri
                            selectedVideoFileName = fileName
                            currentScreen = AppScreen.VIDEO_EDITOR
                        }
                    )
                }

                AppScreen.CRICKET_WORKSPACE -> {
                    CricketProWorkspaceScreen(
                        onNavigateBack = { currentScreen = AppScreen.MAIN },
                        onOpenMatchStudio = { matchId ->
                            selectedCricketMatchId = matchId
                            selectedCricketPlayerId = null
                            cricketViewModel.selectActiveMatch(matchId)
                        },
                        viewModel = cricketViewModel,
                        onOpenBattingStudio = { matchId, playerId ->
                            selectedCricketMatchId = matchId
                            selectedCricketPlayerId = playerId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_BATTING
                        },
                        onOpenBowlingStudio = { matchId, playerId ->
                            selectedCricketMatchId = matchId
                            selectedCricketPlayerId = playerId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_BOWLING
                        },
                        onOpenTacticalStudio = { matchId ->
                            selectedCricketMatchId = matchId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_TACTICAL
                        },
                        onOpenTrackingStudio = { matchId ->
                            selectedCricketMatchId = matchId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_TRACKING
                        },
                        onOpenAdvancedStudio = { matchId ->
                            selectedCricketMatchId = matchId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_ADVANCED
                        },
                        onOpenBroadcastStudio = { matchId ->
                            selectedCricketMatchId = matchId
                            cricketViewModel.selectActiveMatch(matchId)
                            currentScreen = AppScreen.CRICKET_BROADCAST
                        }
                    )
                }

                AppScreen.CRICKET_BATTING -> {
                    BattingAnalysisStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel,
                        initialPlayerId = selectedCricketPlayerId
                    )
                }

                AppScreen.CRICKET_BOWLING -> {
                    BowlingAnalysisStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel,
                        initialPlayerId = selectedCricketPlayerId
                    )
                }

                AppScreen.CRICKET_TACTICAL -> {
                    CricketTacticalStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel
                    )
                }

                AppScreen.CRICKET_TRACKING -> {
                    SmartTrackingStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel,
                        onOpenAdvancedAnalysis = { currentScreen = AppScreen.CRICKET_ADVANCED }
                    )
                }

                AppScreen.CRICKET_ADVANCED -> {
                    AdvancedCricketAnalysisStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel
                    )
                }

                AppScreen.CRICKET_BROADCAST -> {
                    BroadcastProductionStudioScreen(
                        matchId = selectedCricketMatchId.orEmpty(),
                        onNavigateBack = { currentScreen = AppScreen.CRICKET_WORKSPACE },
                        viewModel = cricketViewModel
                    )
                }
            }
        }

        val currentOpenError = projectOpenErrorMessage
        if (currentOpenError != null) {
            AlertDialog(
                onDismissRequest = { projectOpenErrorMessage = null },
                containerColor = CharcoalSurface,
                title = {
                    Text(
                        text = "Project Unavailable",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = currentOpenError,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.testTag("project_open_error_message")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            projectOpenErrorMessage = null
                            repo.notifyProjectsChanged()
                            openVcpProjectPicker()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        modifier = Modifier.testTag("project_error_open_vcp_btn")
                    ) {
                        Text("Open .vcp File", color = TextPrimary)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            projectOpenErrorMessage = null
                            repo.notifyProjectsChanged()
                        },
                        modifier = Modifier.testTag("project_error_dismiss_btn")
                    ) {
                        Text("Dismiss", color = TextSecondary)
                    }
                }
            )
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
