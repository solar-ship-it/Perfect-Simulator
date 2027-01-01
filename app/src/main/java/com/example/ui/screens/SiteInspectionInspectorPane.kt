package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SitePhotoTag(
    val id: String,
    val category: String,
    val title: String,
    val notes: String,
    val voiceTranscript: String,
    val timestamp: String,
    val severity: String // "PASS", "WARN", "FAIL"
)

@Composable
fun SiteInspectionInspectorPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var photos by remember {
        mutableStateOf(
            listOf(
                SitePhotoTag("p1", "Inverter Station", "Inverter AC/DC Terminations", "Cable glands tight, torque marked.", "Inspected live thermal image; max terminal temperature 42 deg C. All good.", "2027-01-01 10:15", "PASS"),
                SitePhotoTag("p2", "Earthing Pit", "Main Earth Pit Resistance", "Measured 1.2 ohms on digital earth tester.", "Earth resistance below 2 ohms threshold. Copper strip exothermic weld verified.", "2027-01-01 10:42", "PASS"),
                SitePhotoTag("p3", "Net Meter", "0.2S Bidirectional Meter", "Sealed by DESCO meter inspector.", "Meter display active, phase sequence forward L1-L2-L3 confirmed.", "2027-01-01 11:05", "PASS")
            )
        )
    }

    var newCategory by remember { mutableStateOf("PV Array Roof") }
    var newTitle by remember { mutableStateOf("Module Clamping & Rail Earthing") }
    var newNotes by remember { mutableStateOf("Mid-clamps torque checked at 10 Nm.") }
    var newVoice by remember { mutableStateOf("Audio memo: All module grounding jumpers connected properly with green-yellow Cu wire.") }
    var newSeverity by remember { mutableStateOf("PASS") }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("site_inspection_inspector_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = labColors.currentFlow)
                    Column {
                        Text("Offline Field Site Audit Photo Tagging & Voice Memo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Record Photo Evidence, Voice Memos & Defect Severities for Commissioning", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Add Photo Tag Button
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("add_photo_tag_btn")
            ) {
                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Capture Photo & Voice Memo")
            }
        }

        // Tagged List
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            photos.forEachIndexed { idx, p ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, if (p.severity == "FAIL") cs.error else if (p.severity == "WARN") labColors.warningColor else cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("photo_tag_row_$idx")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${p.category} • ${p.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (p.severity == "FAIL") cs.error.copy(alpha = 0.2f) else if (p.severity == "WARN") labColors.warningColor.copy(alpha = 0.2f) else labColors.logicHigh.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    p.severity,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (p.severity == "FAIL") cs.error else if (p.severity == "WARN") labColors.warningColor else labColors.logicHigh,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(p.notes, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Text(p.voiceTranscript, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(p.timestamp, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            TextButton(
                                onClick = { photos = photos.filterIndexed { i, _ -> i != idx } },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Delete Tag", color = cs.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Field Audit Tag & Voice Memo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newCategory, onValueChange = { newCategory = it }, label = { Text("Category (e.g. Inverter, Earthing)") }, singleLine = true)
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Inspection Item") }, singleLine = true)
                    OutlinedTextField(value = newNotes, onValueChange = { newNotes = it }, label = { Text("Visual Inspection Notes") })
                    OutlinedTextField(value = newVoice, onValueChange = { newVoice = it }, label = { Text("Voice Memo Transcript") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    photos = photos + SitePhotoTag(
                        id = "p_${System.currentTimeMillis()}",
                        category = newCategory.ifBlank { "General" },
                        title = newTitle.ifBlank { "Audit Item" },
                        notes = newNotes,
                        voiceTranscript = newVoice,
                        timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date()),
                        severity = newSeverity
                    )
                    showAddDialog = false
                }) {
                    Text("Save Tag")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
