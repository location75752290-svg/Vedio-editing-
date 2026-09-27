package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AIViralPromptEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)

enum class CreatorToolTab(val title: String, val icon: ImageVector) {
    VIRAL_PACK("Full Suite Pack", Icons.Default.AutoAwesome),
    HOOKS("Viral Hooks", Icons.Default.TrendingUp),
    SCRIPTS("Script & Scenes", Icons.Default.Movie),
    TITLES("Titles & Covers", Icons.Default.Title),
    CAPTIONS("Captions & Hashtags", Icons.Default.LocalOffer),
    IDEAS("Content Ideation", Icons.Default.Psychology)
}

data class GeneratedCreativeResult(
    val hooks: List<String>,
    val script: String,
    val titles: List<String>,
    val thumbnailTexts: List<String>,
    val caption: String,
    val hashtags: List<String>
)

@Composable
fun CreatorAIHubScreen(
    onBack: () -> Unit,
    onSendToTimeline: (title: String, script: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viralEngine = remember { AIViralPromptEngine(context) }

    var selectedTab by remember { mutableStateOf(CreatorToolTab.VIRAL_PACK) }
    var topicPrompt by remember { mutableStateOf("How AI is transforming mobile cinema") }
    var selectedTone by remember { mutableStateOf("Engaging & Energetic") }

    var isGenerating by remember { mutableStateOf(false) }
    var generatedResult by remember { mutableStateOf<GeneratedCreativeResult?>(null) }
    var editableScriptText by remember { mutableStateOf("") }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied to clipboard!", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Creator AI Hub Pro",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Viral hooks, full scripts, captions & thumbnail concepts",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
        }

        // Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 12.dp)
        ) {
            items(CreatorToolTab.values()) { tab ->
                val isSelected = selectedTab == tab
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) NeonCyan else ObsidianCard)
                        .border(
                            1.dp,
                            if (isSelected) NeonCyan else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.title,
                        tint = if (isSelected) Color.Black else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.title,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Input Generation Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Creative Topic & Prompt",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = topicPrompt,
                        onValueChange = { topicPrompt = it },
                        placeholder = { Text("e.g. 5 Productivity secrets for videographers", color = Color.White.copy(alpha = 0.4f)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Engaging", "Storyteller", "Humorous", "Cinematic").forEach { tone ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selectedTone == tone) AmberGold.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f))
                                    .border(
                                        1.dp,
                                        if (selectedTone == tone) AmberGold else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedTone = tone }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tone,
                                    color = if (selectedTone == tone) AmberGold else Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            isGenerating = true
                            scope.launch {
                                try {
                                    delay(400)
                                    val pack = viralEngine.generateCreativePack(topicOrNiche = topicPrompt)
                                    val scriptText = pack.scripts.firstOrNull()?.let {
                                        """
                                        [Hook 0-3s]
                                        ${it.hook}

                                        [Problem 3-10s]
                                        ${it.problemStatement}

                                        [Value Breakdown 10-22s]
                                        ${it.valueBreakdown.joinToString("\n")}

                                        [Call to Action 22-30s]
                                        ${it.callToAction}
                                        """.trimIndent()
                                    } ?: "Stop scrolling! Here is the ultimate guide to $topicPrompt."

                                    val result = GeneratedCreativeResult(
                                        hooks = pack.hooks.map { it.hookText },
                                        script = scriptText,
                                        titles = pack.titles,
                                        thumbnailTexts = pack.thumbnailTexts,
                                        caption = pack.captions.firstOrNull() ?: "Level up your content creation with VisionCut AI.",
                                        hashtags = pack.hashtags
                                    )
                                    generatedResult = result
                                    editableScriptText = result.script
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Generation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isGenerating = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        enabled = !isGenerating && topicPrompt.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("AI is Synthesizing Viral Pack...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate AI Creator Pack", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Generated Results Cards
            val res = generatedResult
            if (res != null) {
                // Viral Hooks
                if (selectedTab == CreatorToolTab.VIRAL_PACK || selectedTab == CreatorToolTab.HOOKS) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianCard)
                                .border(1.dp, AmberGold.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🔥 Viral Opening Hooks", color = AmberGold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Retention +68%", color = AmberGold, fontSize = 11.sp)
                            }

                            res.hooks.forEachIndexed { i, hookText ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.04f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("\"$hookText\"", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                        Text("Curiosity Angle • Est. Retention: 95%", color = Color.White.copy(alpha = 0.5f), fontSize = 10.sp)
                                    }
                                    IconButton(onClick = { copyToClipboard("Hook ${i + 1}", hookText) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Hook", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Script & Scenes
                if (selectedTab == CreatorToolTab.VIRAL_PACK || selectedTab == CreatorToolTab.SCRIPTS) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianCard)
                                .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("🎬 Video Script & Scene Breakdown", color = NeonCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Row {
                                    IconButton(onClick = { copyToClipboard("Video Script", editableScriptText) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Script", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = editableScriptText,
                                onValueChange = { editableScriptText = it },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonCyan,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.1f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                            )

                            Button(
                                onClick = {
                                    onSendToTimeline(res.titles.firstOrNull() ?: "AI Project", editableScriptText)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Send to Timeline Editor", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                // Titles & Thumbnails
                if (selectedTab == CreatorToolTab.VIRAL_PACK || selectedTab == CreatorToolTab.TITLES) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianCard)
                                .border(1.dp, CyberPurple.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("🏷️ High-CTR Titles & Thumbnail Text", color = CyberPurple, fontSize = 15.sp, fontWeight = FontWeight.Bold)

                            res.titles.forEach { title ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.04f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(title, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { copyToClipboard("Title", title) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            Text("Cover Overlay Text Ideas:", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(res.thumbnailTexts) { thumbText ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CyberPurple.copy(alpha = 0.2f))
                                            .border(1.dp, CyberPurple, RoundedCornerShape(8.dp))
                                            .clickable { copyToClipboard("Thumbnail Text", thumbText) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(thumbText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Captions & Hashtags
                if (selectedTab == CreatorToolTab.VIRAL_PACK || selectedTab == CreatorToolTab.CAPTIONS) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianCard)
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("#️⃣ Viral Caption & Ranked Hashtags", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)

                            Text(res.caption, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)

                            Text(
                                text = res.hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" },
                                color = NeonCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Button(
                                onClick = {
                                    val fullPost = "${res.caption}\n\n${res.hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }}"
                                    copyToClipboard("Full Post", fullPost)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ObsidianBg, contentColor = Color.White),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Caption & Hashtags")
                            }
                        }
                    }
                }
            }
        }
    }
}
