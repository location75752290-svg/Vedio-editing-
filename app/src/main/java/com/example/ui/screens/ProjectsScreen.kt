package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.ProjectSourceType
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.UnifiedProjectRecord
import com.example.domain.repository.VisionCutRepository
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.example.ui.components.GlassCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class ProjectActionFeedback(
    val isError: Boolean,
    val message: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    onOpenUnifiedProject: ((UnifiedProjectRecord) -> Unit)? = null,
    onLoadVcpProject: (VisionCutProjectData) -> Unit = {},
    onOpenProjectFile: () -> Unit = {},
    repository: VisionCutRepository? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(repository, context) { repository ?: VisionCutRepository(context) }

    var isGridView by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("All") }
    var activeMenuProjectId by remember { mutableStateOf<String?>(null) }

    var projects by remember { mutableStateOf<List<UnifiedProjectRecord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var mediaMissingMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var inFlightProjectId by remember { mutableStateOf<String?>(null) }
    var actionFeedback by remember { mutableStateOf<ProjectActionFeedback?>(null) }

    var renameTarget by remember { mutableStateOf<UnifiedProjectRecord?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<UnifiedProjectRecord?>(null) }

    LaunchedEffect(repo, refreshTrigger) {
        loadError = null
        repo.observeAllProjects(includeAutoSavedDrafts = false)
            .catch { throwable ->
                loadError = throwable.message ?: "Unable to load saved projects."
                isLoading = false
            }
            .collect { records ->
                projects = records
                isLoading = false
                loadError = null
            }
    }

    LaunchedEffect(projects) {
        val snapshot = projects
        if (snapshot.isEmpty()) {
            mediaMissingMap = emptyMap()
            return@LaunchedEffect
        }
        val missingStates = withContext(Dispatchers.IO) {
            snapshot.associate { record ->
                val isMissing = when (record.primarySource) {
                    ProjectSourceType.VCP_FILE -> {
                        if (record.videoUri.isBlank()) {
                            true
                        } else {
                            !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                        }
                    }
                    ProjectSourceType.TEXT_TO_VIDEO -> {
                        if (record.videoUri.isNotBlank()) {
                            !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                        } else {
                            false
                        }
                    }
                    ProjectSourceType.ROOM_PROJECT -> {
                        if (record.videoUri.isNotBlank()) {
                            !MediaUriManager.validateMediaUri(context, record.videoUri).isAccessible
                        } else if (record.thumbnailPath.isNotBlank()) {
                            !isThumbnailAccessible(context, record.thumbnailPath)
                        } else {
                            false
                        }
                    }
                }
                record.id to isMissing
            }
        }
        mediaMissingMap = missingStates
    }

    fun openProject(record: UnifiedProjectRecord) {
        if (inFlightProjectId != null) return
        if (onOpenUnifiedProject != null) {
            onOpenUnifiedProject(record)
        } else if (record.vcpProject != null) {
            onLoadVcpProject(record.vcpProject)
        }
    }

    fun triggerRefresh() {
        repo.notifyProjectsChanged()
        refreshTrigger++
    }

    fun performRename() {
        val target = renameTarget ?: return
        if (inFlightProjectId != null) return
        val trimmed = renameInput.trim()
        if (trimmed.isBlank()) {
            renameError = "Project name cannot be blank."
            return
        }
        scope.launch {
            inFlightProjectId = target.id
            when (val result = repo.renameProject(target.id, trimmed)) {
                is RepositoryResult.Success -> {
                    renameTarget = null
                    renameError = null
                    actionFeedback = ProjectActionFeedback(false, "Renamed to \"${result.data.title}\"")
                    triggerRefresh()
                }
                is RepositoryResult.Error -> {
                    renameError = result.message
                    actionFeedback = ProjectActionFeedback(true, result.message)
                }
            }
            inFlightProjectId = null
        }
    }

    fun performDuplicate(record: UnifiedProjectRecord) {
        if (inFlightProjectId != null) return
        scope.launch {
            inFlightProjectId = record.id
            when (val result = repo.duplicateProject(record.id)) {
                is RepositoryResult.Success -> {
                    actionFeedback = ProjectActionFeedback(false, "Created copy \"${result.data.title}\"")
                    triggerRefresh()
                }
                is RepositoryResult.Error -> {
                    actionFeedback = ProjectActionFeedback(true, result.message)
                }
            }
            inFlightProjectId = null
        }
    }

    fun performShare(record: UnifiedProjectRecord) {
        if (inFlightProjectId != null) return
        scope.launch {
            inFlightProjectId = record.id
            when (val result = repo.shareProject(record.id)) {
                is RepositoryResult.Success -> {
                    actionFeedback = ProjectActionFeedback(false, "Opened share sheet for \"${record.title}\"")
                }
                is RepositoryResult.Error -> {
                    actionFeedback = ProjectActionFeedback(true, result.message)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
            inFlightProjectId = null
        }
    }

    fun performDeleteConfirmed() {
        val target = deleteTarget ?: return
        if (inFlightProjectId != null) return
        scope.launch {
            inFlightProjectId = target.id
            when (val result = repo.deleteProject(target.id)) {
                is RepositoryResult.Success -> {
                    deleteTarget = null
                    actionFeedback = ProjectActionFeedback(false, "Deleted \"${target.title}\"")
                    triggerRefresh()
                }
                is RepositoryResult.Error -> {
                    deleteTarget = null
                    actionFeedback = ProjectActionFeedback(true, result.message)
                }
            }
            inFlightProjectId = null
        }
    }

    val filters = listOf("All", "Video Studio", "AI Studio", "Timeline")
    val filteredProjects = remember(projects, selectedFilter) {
        when (selectedFilter) {
            "Video Studio" -> projects.filter { ProjectSourceType.VCP_FILE in it.sources }
            "AI Studio" -> projects.filter { ProjectSourceType.TEXT_TO_VIDEO in it.sources }
            "Timeline" -> projects.filter { it.primarySource == ProjectSourceType.ROOM_PROJECT }
            else -> projects
        }
    }

    val vcpCount = remember(projects) { projects.count { ProjectSourceType.VCP_FILE in it.sources } }
    val aiCount = remember(projects) { projects.count { ProjectSourceType.TEXT_TO_VIDEO in it.sources } }
    val missingMediaCount = remember(mediaMissingMap) { mediaMissingMap.values.count { it } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .padding(bottom = 4.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "My Projects",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (projects.isEmpty()) {
                        "No saved projects yet"
                    } else {
                        "${projects.size} Saved Project${if (projects.size == 1) "" else "s"}"
                    },
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.testTag("projects_count_label")
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_vcp_file_btn")
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(ElectricBlue, DeepPurple)))
                        .clickable { onOpenProjectFile() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Open .vcp",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("projects_view_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Default.List else Icons.Default.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Authentic Local Studio Library Summary Card (replaces fabricated cloud storage quota)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoLibrary,
                        contentDescription = null,
                        tint = ElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "On-Device Studio Library",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = buildString {
                                append("$vcpCount .vcp")
                                append(" • $aiCount AI Studio")
                                if (missingMediaCount > 0) {
                                    append(" • $missingMediaCount needs relink")
                                }
                            },
                            color = if (missingMediaCount > 0) Color(0xFFFFB74D) else TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = { triggerRefresh() },
                    modifier = Modifier.testTag("projects_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh projects",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Action Feedback Banner (explicit success/error reporting)
        actionFeedback?.let { feedback ->
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("projects_feedback_banner")
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (feedback.isError) RadiantPink.copy(alpha = 0.16f)
                        else ElectricBlue.copy(alpha = 0.16f)
                    )
                    .border(
                        1.dp,
                        if (feedback.isError) RadiantPink.copy(alpha = 0.6f)
                        else ElectricBlue.copy(alpha = 0.5f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = feedback.message,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { actionFeedback = null }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss message",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Filter Pills Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            items(filters) { filter ->
                val isSelected = filter == selectedFilter
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("projects_filter_$filter")
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (isSelected) {
                                Brush.horizontalGradient(listOf(NeonIndigo, DeepPurple))
                            } else {
                                Brush.horizontalGradient(listOf(CharcoalSurface, CharcoalSurface))
                            }
                        )
                        .clickable { selectedFilter = filter }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter,
                        color = if (isSelected) TextPrimary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("projects_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ElectricBlue)
                    }
                }

                loadError != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .testTag("projects_error_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = RadiantPink,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "Could not load projects",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = loadError.orEmpty(),
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                Button(
                                    onClick = { triggerRefresh() },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                                ) {
                                    Text("Retry", color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                projects.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                            .testTag("projects_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(ElectricBlue.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = ElectricBlue,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "No Saved Projects Yet",
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Save an edit in Video Studio, create an AI story in Text-to-Video, or open an existing .vcp project file.",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onOpenProjectFile,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                                modifier = Modifier.testTag("empty_open_vcp_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open .vcp File", color = TextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            filteredProjects.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .testTag("projects_filter_empty_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No projects in \"$selectedFilter\"",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(onClick = { selectedFilter = "All" }) {
                            Text("Show All Projects", color = ElectricBlue)
                        }
                    }
                }
            }

            isGridView -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 165.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("projects_grid")
                ) {
                    items(filteredProjects, key = { it.id }) { project ->
                        val isMissingMedia = mediaMissingMap[project.id] == true
                        val isBusy = inFlightProjectId == project.id
                        UnifiedProjectGridCard(
                            project = project,
                            isMediaMissing = isMissingMedia,
                            isMenuExpanded = activeMenuProjectId == project.id,
                            isBusy = isBusy,
                            isAnyOperationInFlight = inFlightProjectId != null,
                            onOpenClick = { openProject(project) },
                            onMenuToggle = { activeMenuProjectId = if (activeMenuProjectId == project.id) null else project.id },
                            onMenuDismiss = { activeMenuProjectId = null },
                            onRename = {
                                activeMenuProjectId = null
                                renameTarget = project
                                renameInput = project.title
                                renameError = null
                            },
                            onDuplicate = {
                                activeMenuProjectId = null
                                performDuplicate(project)
                            },
                            onShare = {
                                activeMenuProjectId = null
                                performShare(project)
                            },
                            onDelete = {
                                activeMenuProjectId = null
                                deleteTarget = project
                            }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("projects_list")
                ) {
                    items(filteredProjects, key = { it.id }) { project ->
                        val isMissingMedia = mediaMissingMap[project.id] == true
                        val isBusy = inFlightProjectId == project.id
                        UnifiedProjectListCard(
                            project = project,
                            isMediaMissing = isMissingMedia,
                            isMenuExpanded = activeMenuProjectId == project.id,
                            isBusy = isBusy,
                            isAnyOperationInFlight = inFlightProjectId != null,
                            onOpenClick = { openProject(project) },
                            onMenuToggle = { activeMenuProjectId = if (activeMenuProjectId == project.id) null else project.id },
                            onMenuDismiss = { activeMenuProjectId = null },
                            onRename = {
                                activeMenuProjectId = null
                                renameTarget = project
                                renameInput = project.title
                                renameError = null
                            },
                            onDuplicate = {
                                activeMenuProjectId = null
                                performDuplicate(project)
                            },
                            onShare = {
                                activeMenuProjectId = null
                                performShare(project)
                            },
                            onDelete = {
                                activeMenuProjectId = null
                                deleteTarget = project
                            }
                        )
                    }
                }
            }
        }
        }
    }

    // Rename Dialog
    val currentRenameTarget = renameTarget
    if (currentRenameTarget != null) {
        val isBusy = inFlightProjectId == currentRenameTarget.id
        AlertDialog(
            onDismissRequest = { if (!isBusy) renameTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 400.dp),
            containerColor = CharcoalSurface,
            title = {
                Text(
                    text = "Rename Project",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = {
                            renameInput = it
                            renameError = null
                        },
                        singleLine = true,
                        label = { Text("Project Name", color = TextSecondary) },
                        isError = renameError != null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = GlassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_project_input")
                    )
                    if (renameError != null) {
                        Text(
                            text = renameError.orEmpty(),
                            color = RadiantPink,
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { performRename() },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier.testTag("rename_project_confirm")
                ) {
                    Text(if (isBusy) "Saving..." else "Save", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameTarget = null },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("rename_project_cancel")
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    // Delete Confirmation Dialog
    val currentDeleteTarget = deleteTarget
    if (currentDeleteTarget != null) {
        val isBusy = inFlightProjectId == currentDeleteTarget.id
        AlertDialog(
            onDismissRequest = { if (!isBusy) deleteTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 400.dp),
            containerColor = CharcoalSurface,
            title = {
                Text(
                    text = "Delete Project?",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${currentDeleteTarget.title}\"? This removes its saved project records and cannot be undone.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { performDeleteConfirmed() },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink),
                    modifier = Modifier.testTag("delete_project_confirm")
                ) {
                    Text(if (isBusy) "Deleting..." else "Delete", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("delete_project_cancel")
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun UnifiedProjectListCard(
    project: UnifiedProjectRecord,
    isMediaMissing: Boolean,
    isMenuExpanded: Boolean,
    isBusy: Boolean,
    isAnyOperationInFlight: Boolean,
    onOpenClick: () -> Unit,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
            .clickable(enabled = !isAnyOperationInFlight) { onOpenClick() },
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 104.dp, height = 74.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                ProjectThumbnailVisual(project = project, isMediaMissing = isMediaMissing)
                DurationOrScenePill(
                    project = project,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            ) {
                Text(
                    text = project.title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceBadge(project.primarySource)
                    if (isMediaMissing) {
                        MissingMediaBadge()
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("Edited ${ProjectFileManager.formatLastEditedTime(project.lastModifiedMs)}")
                        if (project.primarySource == ProjectSourceType.TEXT_TO_VIDEO && project.sceneCount > 0) {
                            append(" • ${project.sceneCount} scenes")
                        }
                    },
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ProjectOptionsMenu(
                projectId = project.id,
                primarySource = project.primarySource,
                isMenuExpanded = isMenuExpanded,
                isBusy = isBusy,
                isAnyOperationInFlight = isAnyOperationInFlight,
                onMenuToggle = onMenuToggle,
                onMenuDismiss = onMenuDismiss,
                onRename = onRename,
                onDuplicate = onDuplicate,
                onShare = onShare,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun UnifiedProjectGridCard(
    project: UnifiedProjectRecord,
    isMediaMissing: Boolean,
    isMenuExpanded: Boolean,
    isBusy: Boolean,
    isAnyOperationInFlight: Boolean,
    onOpenClick: () -> Unit,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${project.id}")
            .clickable(enabled = !isAnyOperationInFlight) { onOpenClick() },
        shape = RoundedCornerShape(20.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            ) {
                ProjectThumbnailVisual(project = project, isMediaMissing = isMediaMissing)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    SourceBadge(project.primarySource)
                }
                DurationOrScenePill(
                    project = project,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    if (isMediaMissing) {
                        MissingMediaBadge()
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = ProjectFileManager.formatLastEditedTime(project.lastModifiedMs),
                        color = TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ProjectOptionsMenu(
                    projectId = project.id,
                    primarySource = project.primarySource,
                    isMenuExpanded = isMenuExpanded,
                    isBusy = isBusy,
                    isAnyOperationInFlight = isAnyOperationInFlight,
                    onMenuToggle = onMenuToggle,
                    onMenuDismiss = onMenuDismiss,
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onShare = onShare,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun ProjectOptionsMenu(
    projectId: String,
    primarySource: ProjectSourceType,
    isMenuExpanded: Boolean,
    isBusy: Boolean,
    isAnyOperationInFlight: Boolean,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Box {
        IconButton(
            onClick = onMenuToggle,
            enabled = !isAnyOperationInFlight,
            modifier = Modifier.testTag("project_options_$projectId")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = ElectricBlue
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Project options",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (isMenuExpanded) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = onMenuDismiss,
                modifier = Modifier.background(CharcoalSurface)
            ) {
                DropdownMenuItem(
                    text = { Text("Rename Project", color = TextPrimary) },
                    leadingIcon = {
                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null, tint = ElectricBlue)
                    },
                    onClick = onRename,
                    modifier = Modifier.testTag("project_menu_rename_$projectId")
                )
                DropdownMenuItem(
                    text = { Text("Duplicate Project", color = TextPrimary) },
                    leadingIcon = {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = NeonIndigo)
                    },
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("project_menu_duplicate_$projectId")
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (primarySource == ProjectSourceType.VCP_FILE) "Share Project" else "Share (.vcp only)",
                            color = if (primarySource == ProjectSourceType.VCP_FILE) TextPrimary else TextMuted
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Share, contentDescription = null, tint = RadiantPink)
                    },
                    onClick = onShare,
                    modifier = Modifier.testTag("project_menu_share_$projectId")
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = RadiantPink) },
                    leadingIcon = {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = RadiantPink)
                    },
                    onClick = onDelete,
                    modifier = Modifier.testTag("project_menu_delete_$projectId")
                )
            }
        }
    }
}

@Composable
private fun ProjectThumbnailVisual(
    project: UnifiedProjectRecord,
    isMediaMissing: Boolean
) {
    val context = LocalContext.current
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = when (project.primarySource) {
                        ProjectSourceType.VCP_FILE -> listOf(CharcoalSurfaceVariant, DeepPurple.copy(alpha = 0.45f))
                        ProjectSourceType.TEXT_TO_VIDEO -> listOf(CharcoalSurfaceVariant, NeonIndigo.copy(alpha = 0.45f))
                        ProjectSourceType.ROOM_PROJECT -> listOf(CharcoalSurfaceVariant, ElectricBlue.copy(alpha = 0.35f))
                    }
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
                modifier = Modifier.size(28.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    if (isMediaMissing) Color.Black.copy(alpha = 0.78f)
                    else CharcoalSurface.copy(alpha = 0.75f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isMediaMissing) Icons.Default.Warning else Icons.Default.PlayArrow,
                contentDescription = if (isMediaMissing) "Media missing" else "Open project",
                tint = if (isMediaMissing) Color(0xFFFFB74D) else TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SourceBadge(source: ProjectSourceType) {
    val (label, bgColor, textColor) = when (source) {
        ProjectSourceType.VCP_FILE -> Triple(".VCP", ElectricBlue.copy(alpha = 0.24f), ElectricBlue)
        ProjectSourceType.TEXT_TO_VIDEO -> Triple("AI STUDIO", RadiantPink.copy(alpha = 0.22f), RadiantPink)
        ProjectSourceType.ROOM_PROJECT -> Triple("TIMELINE", NeonIndigo.copy(alpha = 0.24f), NeonIndigo)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MissingMediaBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFFF9800).copy(alpha = 0.22f))
            .border(1.dp, Color(0xFFFFB74D).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "Missing Media",
            color = Color(0xFFFFB74D),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DurationOrScenePill(
    project: UnifiedProjectRecord,
    modifier: Modifier = Modifier
) {
    val label = when {
        project.durationMs > 0L -> {
            val totalSec = (project.durationMs / 1000L).coerceAtLeast(1L)
            String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
        }
        project.primarySource == ProjectSourceType.TEXT_TO_VIDEO && project.sceneCount > 0 -> {
            "${project.sceneCount} scenes"
        }
        else -> null
    } ?: return

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.8f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private suspend fun isThumbnailAccessible(context: android.content.Context, pathOrUri: String): Boolean {
    val trimmed = pathOrUri.trim()
    if (trimmed.isBlank()) return false
    return if (trimmed.contains("://")) {
        val parsed = Uri.parse(trimmed)
        if (parsed.scheme.equals("file", ignoreCase = true)) {
            parsed.path?.let { File(it).exists() } == true
        } else {
            MediaUriManager.validateMediaUri(context, trimmed).isAccessible
        }
    } else {
        val file = File(trimmed)
        file.exists() && file.isFile && file.length() > 0L
    }
}
