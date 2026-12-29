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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.BlurLinear
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Filter
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.FilterThumbnailBar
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

@Composable
fun HomeScreenTopHeader(
    glowScale: Float,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(ElectricBlue, DeepPurple))
                    )
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_vision_cut_1787138156155),
                    contentDescription = "VisionCutAI App Icon",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "VisionCut ",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "AI",
                color = ElectricBlue,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Naeem Developer",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Verified",
                        tint = ElectricBlue,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "Pro AI Creator",
                    color = RadiantPink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .size(42.dp)
                    .scale(glowScale)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(ElectricBlue, RadiantPink, DeepPurple)
                        )
                    )
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_naeem_avatar_1785498908988),
                    contentDescription = "Naeem Developer Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
fun HomeScreenSearchBar(
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(20.dp),
        backgroundColor = CharcoalSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = TextMuted,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "  Search AI tools, templates, projects...",
                color = TextMuted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun HomeScreenQuickStudioRow(
    onNavigateToTextToVideo: () -> Unit,
    onNavigateToMotionTracking: () -> Unit,
    onNavigateToObjectRemover: () -> Unit,
    onNavigateToAutoReframe: () -> Unit,
    onNavigateToColorLab: () -> Unit,
    onNavigateToAudioLab: () -> Unit,
    onNavigateToSpeedRamp: () -> Unit,
    onNavigateToMasking: () -> Unit,
    onNavigateToTransitions: () -> Unit,
    onNavigateToEffects: () -> Unit,
    onNavigateToSmartCut: () -> Unit,
    onNavigateToCreatorHub: () -> Unit,
    onOpenDemoVideo: () -> Unit,
    onOpenUrduEditor: () -> Unit = {},
    onOpenPhotoEditor: (Uri?) -> Unit = {},
    onNavigateToRemoveBg: () -> Unit = {},
    onNewProjectClick: () -> Unit = {},
    onNavigateToBasicEditor: () -> Unit = {},
    onNavigateToCricketPro: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = RadiantPink,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Quick Launch Pro Studio",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Tap to Test 🚀",
                color = ElectricBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 0. Basic Editing Toolkit (Trim, Split, Crop, Rotate, Speed, Audio, Filter, Adjust, Text, Stickers)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.35f), Color(0xFFFF1493).copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToBasicEditor() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("home_basic_editor_btn")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Basic Editor ✂️", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Trim • Split • Crop • Filter • Audio", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 0A. Cricket Pro Studio (Matches, Batting, Bowling, Tactical, Tracking, Broadcast)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E676).copy(alpha = 0.28f), Color(0xFF00E5FF).copy(alpha = 0.24f)))
                    )
                    .border(1.dp, Color(0xFF00E676), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToCricketPro() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("home_cricket_pro_btn")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E676)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SportsCricket, contentDescription = "Cricket Pro Studio", tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Cricket Pro Studio", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Matches • Analysis • Tactics • Broadcast", color = Color(0xFF00E676), fontSize = 10.sp)
                    }
                }
            }

            // 0B. AI Text-to-Video Studio Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF9D4EDD).copy(alpha = 0.35f), Color(0xFF00E5FF).copy(alpha = 0.25f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToTextToVideo() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.MovieFilter, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Text to Video 🎬", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("AI Script • Storyboard • Auto Edit", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 1. AI Motion Tracking Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToMotionTracking() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Adjust, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Motion Tracking 🎯", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Face • Object • Pins", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 2. AI Object Remover Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFFF1744).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFFFF1744).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToObjectRemover() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF1744)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Object Remover 🪄", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("AI Brush • Erase Passers", color = Color(0xFFFF1744), fontSize = 10.sp)
                    }
                }
            }

            // 3. AI Auto Reframe Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToAutoReframe() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Auto Reframe 📱", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("9:16 • 16:9 • Face Follow", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 4. Color Lab Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFFFB300).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFFFFB300).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToColorLab() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFB300)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Color Lab Pro 🎨", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("3D LUTs • Tone Curves", color = Color(0xFFFFB300), fontSize = 10.sp)
                    }
                }
            }

            // 5. Audio Lab Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToAudioLab() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Audio Lab Pro 🎙️", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Voice Clean • Ducking • EQ", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 6. Speed Ramp Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFFFB300).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFFFFB300).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToSpeedRamp() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFB300)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Speed Ramp Pro ⚡", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Bezier Curves • Freeze", color = Color(0xFFFFB300), fontSize = 10.sp)
                    }
                }
            }

            // 7. Advanced Masking Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF9D4EDD).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF9D4EDD).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToMasking() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF9D4EDD)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Masking Pro 🎭", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Radial • Linear • Blends", color = Color(0xFF9D4EDD), fontSize = 10.sp)
                    }
                }
            }

            // 8. Transition Studio Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToTransitions() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Transition Studio 🎬", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Film Burns • Whip Pans", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 9. Effects Studio Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF9D4EDD).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF9D4EDD).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToEffects() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF9D4EDD)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Effects Studio ✨", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("VHS • 35mm Grain • Glitch", color = Color(0xFF9D4EDD), fontSize = 10.sp)
                    }
                }
            }

            // 10. AI Smart Cut Pro
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E5FF).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToSmartCut() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("AI Smart Cut Pro ⚡", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Silence & Pause Removal", color = Color(0xFF00E5FF), fontSize = 10.sp)
                    }
                }
            }

            // 11. Creator AI Hub
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFFFB300).copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, Color(0xFFFFB300).copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToCreatorHub() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFB300)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Creator AI Hub 🔥", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Viral Hooks • Scripts", color = Color(0xFFFFB300), fontSize = 10.sp)
                    }
                }
            }

            // 12. CapCut 50+ FX
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(RadiantPink.copy(alpha = 0.25f), DeepPurple.copy(alpha = 0.35f)))
                    )
                    .border(1.dp, RadiantPink.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onOpenDemoVideo() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(RadiantPink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("50+ CapCut FX", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Glitch • Shake • RGB", color = RadiantPink, fontSize = 10.sp)
                    }
                }
            }

            // 13. Urdu Shayari
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(ElectricBlue.copy(alpha = 0.35f), CharcoalSurfaceVariant))
                    )
                    .border(1.dp, ElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onOpenUrduEditor() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ElectricBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FormatQuote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Urdu Shayari 📜", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Love • Sad • Poetry", color = ElectricBlue, fontSize = 10.sp)
                    }
                }
            }

            // 14. Photo Studio
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(DeepPurple.copy(alpha = 0.35f), CharcoalSurfaceVariant))
                    )
                    .border(1.dp, DeepPurple.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onOpenPhotoEditor(null) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(DeepPurple),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Photo Studio 📸", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("PicsArt Pro • 15 Filters", color = TextMuted, fontSize = 10.sp)
                    }
                }
            }

            // 15. Auto Captions
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(NeonIndigo.copy(alpha = 0.35f), CharcoalSurfaceVariant))
                    )
                    .border(1.dp, NeonIndigo.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onOpenDemoVideo() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(NeonIndigo),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ClosedCaption,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Auto Captions 🎙️", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Karaoke Subtitles", color = TextMuted, fontSize = 10.sp)
                    }
                }
            }

            // 16. BG Remover
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF00E676).copy(alpha = 0.25f), CharcoalSurfaceVariant))
                    )
                    .border(1.dp, Color(0xFF00E676).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onNavigateToRemoveBg() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E676)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BlurLinear,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("BG Remover ✂️", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Instant AI Cutout", color = Color(0xFF00E676), fontSize = 10.sp)
                    }
                }
            }

            // 17. Multi-Track Timeline
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFFFFAB00).copy(alpha = 0.25f), CharcoalSurfaceVariant))
                    )
                    .border(1.dp, Color(0xFFFFAB00).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .clickable { onNewProjectClick() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFAB00)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Timeline Studio 🎞️", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Multi-Track & PiP", color = Color(0xFFFFAB00), fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
