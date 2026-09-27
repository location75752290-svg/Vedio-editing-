package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CharacterProfile
import com.example.ui.theme.*
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterBibleScreen(
    initialCharacters: List<CharacterProfile> = emptyList(),
    onBack: () -> Unit,
    onSaveCharacters: (List<CharacterProfile>) -> Unit = {}
) {
    var characters by remember {
        mutableStateOf(
            if (initialCharacters.isNotEmpty()) initialCharacters else listOf(
                CharacterProfile(
                    name = "Alex Vance",
                    role = "Lead Innovator / Protagonist",
                    description = "A determined software engineer turned deep-tech founder leading an AI breakthrough.",
                    appearance = "Sharp intense focus, athletic frame, confident posture",
                    clothing = "Matte black technical hoodie, tailored charcoal cargo pants, smart glasses",
                    hair = "Short textured dark brown fade haircut",
                    skinTone = "Tan complexion",
                    personality = "Driven, brilliant, highly ambitious, visionary",
                    voiceProfileId = "voice_en_m_cinematic",
                    ageRange = "Late 20s",
                    colorIdentity = "#00E5FF",
                    isLocked = true
                ),
                CharacterProfile(
                    name = "Dr. Maya Lin",
                    role = "Chief AI Architect",
                    description = "World-class neural computing pioneer and strategic director.",
                    appearance = "Poised, expressive eyes, elegant modern presence",
                    clothing = "Emerald tailored blazer, minimalist turtleneck, gold geometric earrings",
                    hair = "Sleek shoulder-length auburn bob",
                    skinTone = "Fair porcelain complexion",
                    personality = "Calm, analytical, fiercely protective of ethical AI",
                    voiceProfileId = "voice_en_f_storyteller",
                    ageRange = "Early 30s",
                    colorIdentity = "#9D4EDD",
                    isLocked = true
                )
            )
        )
    }

    var selectedCharacterId by remember { mutableStateOf(characters.firstOrNull()?.id ?: "") }
    val selectedCharacter = characters.find { it.id == selectedCharacterId } ?: characters.firstOrNull()
    var showAddDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0: Profile, 1: Reference Sheet, 2: Expressions, 3: Wardrobe & Poses

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = NeonCyan.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan)
                        ) {
                            Icon(
                                Icons.Default.Face,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.padding(6.dp).size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("CHARACTER BIBLE", fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color.White)
                            Text("Visual Identity & Continuity Anchor", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("char_bible_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_character_btn")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Character", tint = NeonCyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBackground)
            )
        },
        containerColor = ObsidianBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Character Selector Ribbon
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(characters) { char ->
                    val isSelected = char.id == selectedCharacterId
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedCharacterId = char.id }
                            .testTag("char_tab_${char.name.lowercase().replace(" ", "_")}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) CharcoalSurfaceVariant else CharcoalSurface,
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) NeonCyan else GlassBorder
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(android.graphics.Color.parseColor(char.colorIdentity.ifBlank { "#00E5FF" })),
                                                CyberPurple
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char.name.take(1).uppercase(),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = char.name,
                                    color = if (isSelected) Color.White else TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = char.role,
                                    color = if (isSelected) NeonCyan else TextMuted,
                                    fontSize = 10.sp
                                )
                            }
                            if (char.isLocked) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Locked",
                                    tint = AmberGold,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sub tabs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = CharcoalSurface,
                contentColor = NeonCyan,
                divider = {}
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Profile & DNA", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Reference Sheet", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Expressions", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 3,
                    onClick = { activeTab = 3 },
                    text = { Text("Wardrobe & Poses", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            selectedCharacter?.let { char ->
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (activeTab) {
                        0 -> {
                            item {
                                CharacterProfileCard(
                                    character = char,
                                    onToggleLock = {
                                        characters = characters.map {
                                            if (it.id == char.id) it.copy(isLocked = !it.isLocked) else it
                                        }
                                        onSaveCharacters(characters)
                                    },
                                    onDelete = {
                                        characters = characters.filter { it.id != char.id }
                                        selectedCharacterId = characters.firstOrNull()?.id ?: ""
                                        onSaveCharacters(characters)
                                    }
                                )
                            }
                        }
                        1 -> {
                            item {
                                ReferenceSheetCard(character = char)
                            }
                        }
                        2 -> {
                            item {
                                ExpressionsCard(character = char)
                            }
                        }
                        3 -> {
                            item {
                                WardrobeAndPosesCard(character = char)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCharacterDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { newChar ->
                characters = characters + newChar
                selectedCharacterId = newChar.id
                onSaveCharacters(characters)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun CharacterProfileCard(
    character: CharacterProfile,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(android.graphics.Color.parseColor(character.colorIdentity.ifBlank { "#00E5FF" })))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(character.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onToggleLock,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (character.isLocked) AmberGold.copy(alpha = 0.2f) else CharcoalSurfaceVariant,
                            contentColor = if (character.isLocked) AmberGold else TextSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            if (character.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (character.isLocked) "LOCKED" else "UNLOCKED", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = RadiantPink)
                    }
                }
            }

            Divider(color = GlassBorder)

            CharacterDetailRow("Role in Story", character.role)
            CharacterDetailRow("Age Range", character.ageRange)
            CharacterDetailRow("Description", character.description)
            CharacterDetailRow("Appearance & Facial DNA", character.appearance)
            CharacterDetailRow("Signature Clothing", character.clothing)
            CharacterDetailRow("Hair Style & Color", character.hair)
            CharacterDetailRow("Skin Tone", character.skinTone)
            CharacterDetailRow("Personality & Demeanor", character.personality)
            CharacterDetailRow("Voice Profile", character.voiceProfileId)

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianBackground,
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Auto-Injected Scene Continuity Token", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "CHARACTER_LOCK: [Name: ${character.name}, Age: ${character.ageRange}, ${character.hair}, ${character.appearance}, wearing ${character.clothing}, strict facial & costume consistency]",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterDetailRow(label: String, value: String) {
    Column {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
        Text(value, fontSize = 13.sp, color = Color.White)
    }
}

@Composable
private fun ReferenceSheetCard(character: CharacterProfile) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Visual Reference Sheet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Multi-angle visual anchors for stable AI video generation.", fontSize = 12.sp, color = TextSecondary)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Front Portrait", "3/4 Hero Profile", "Full Body Stance").forEach { angle ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBackground,
                        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.weight(1f).height(120.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Face, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(angle, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Locked Anchor", fontSize = 9.sp, color = AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressionsCard(character: CharacterProfile) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Expression Library", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Calibrated emotion anchors to match emotional pacing beats.", fontSize = 12.sp, color = TextSecondary)

            character.expressionSets.forEach { expr ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SentimentSatisfied, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(expr, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        }
                        Text("Active Token", fontSize = 10.sp, color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WardrobeAndPosesCard(character: CharacterProfile) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Wardrobe Sets", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
            character.wardrobeSets.forEach { wardrobe ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Checkroom, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(wardrobe, fontSize = 12.sp, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("Pose Sets", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AmberGold)
            character.poseSets.forEach { pose ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(pose, fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCharacterDialog(
    onDismiss: () -> Unit,
    onAdd: (CharacterProfile) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Supporting Lead") }
    var appearance by remember { mutableStateOf("") }
    var clothing by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Character Profile", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Character Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Story Role") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    label = { Text("Appearance / Facial Traits") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clothing,
                    onValueChange = { clothing = it },
                    label = { Text("Signature Clothing") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onAdd(
                            CharacterProfile(
                                id = UUID.randomUUID().toString(),
                                name = name,
                                role = role,
                                description = "$role in the production",
                                appearance = appearance.ifBlank { "Cinematic facial features and determined gaze" },
                                clothing = clothing.ifBlank { "Modern sleek attire" },
                                hair = "Short textured dark hair",
                                skinTone = "Natural complexion",
                                personality = personality.ifBlank { "Driven and expressive" },
                                colorIdentity = "#00E5FF",
                                isLocked = true
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
            ) {
                Text("Create Character", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
        containerColor = CharcoalSurface
    )
}
