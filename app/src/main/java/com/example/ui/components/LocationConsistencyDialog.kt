package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.TtvLocation
import com.example.engine.LocationConsistencyEngine
import com.example.ui.theme.*

/**
 * LocationConsistencyDialog:
 * Allows creators to inspect and lock architectural environment presets (Bedroom, Office, Street, Arena, City)
 * to maintain consistent spatial geometry, lighting, and palette across scenes.
 */
@Composable
fun LocationConsistencyDialog(
    onDismiss: () -> Unit,
    onSelectLocationForProject: (TtvLocation) -> Unit
) {
    val locationEngine = remember { LocationConsistencyEngine() }
    var locations by remember { mutableStateOf(locationEngine.getDefaultLocations()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Location Consistency", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Lock architectural geometry, props & lighting grammar", color = ElectricBlue, fontSize = 11.sp)
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(locations) { loc ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (loc.isLocked) ElectricBlue else Color.White.copy(alpha = 0.08f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Place, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(loc.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }

                                    IconButton(
                                        onClick = {
                                            locations = locations.map { if (it.id == loc.id) it.copy(isLocked = !it.isLocked) else it }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (loc.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                            contentDescription = null,
                                            tint = if (loc.isLocked) ElectricBlue else Color.White.copy(alpha = 0.4f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(loc.visualDescription, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Lighting: ${loc.lighting}", color = AmberGold, fontSize = 10.sp)
                                Text("Palette: ${loc.colorPalette}", color = NeonCyan, fontSize = 10.sp)
                                Text("Props: ${loc.props.joinToString()}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        onSelectLocationForProject(loc)
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Apply Location to Project", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
