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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

data class ProjectMarkupComment(
    val id: String,
    val author: String,
    val role: String,
    val comment: String,
    val timestamp: String,
    val resolved: Boolean
)

@Composable
fun CloudSyncMarkupPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var comments by remember {
        mutableStateOf(
            listOf(
                ProjectMarkupComment("c1", "Engr. Atikul Islam", "Lead Electrical PE", "Please verify 1600A ACB short-circuit breaking rating (50kA vs 65kA).", "Today 09:12", false),
                ProjectMarkupComment("c2", "M. Rahman", "Site EPC Manager", "Earth pit resistance checked at 0.8 ohms. Approved for utility witness test.", "Today 08:30", true)
            )
        )
    }

    var newCommentText by remember { mutableStateOf("") }
    var syncStatus by remember { mutableStateOf("Synced to Cloud (Firestore v2.4)") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("cloud_sync_markup_pane"),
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
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = labColors.voltagePositive)
                    Column {
                        Text("Cloud Project Sync & Real-Time Markups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(syncStatus, style = MaterialTheme.typography.labelSmall, color = labColors.logicHigh)
                    }
                }
                Button(
                    onClick = { syncStatus = "Cloud Sync Synchronized Successfully" },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("cloud_sync_now_btn")
                ) {
                    Text("Sync Now")
                }
            }
        }

        // Add Comment Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Team Markup Comment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = newCommentText,
                    onValueChange = { newCommentText = it },
                    placeholder = { Text("Type review comment or design change request...") },
                    modifier = Modifier.fillMaxWidth().testTag("cloud_markup_input")
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = {
                            if (newCommentText.isNotBlank()) {
                                comments = comments + ProjectMarkupComment(
                                    id = "c_${System.currentTimeMillis()}",
                                    author = "Engr. Current User",
                                    role = "Project Designer",
                                    comment = newCommentText.trim(),
                                    timestamp = "Just now",
                                    resolved = false
                                )
                                newCommentText = ""
                            }
                        },
                        modifier = Modifier.testTag("cloud_post_comment_btn")
                    ) {
                        Text("Post Markup")
                    }
                }
            }
        }

        // Comments List
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            comments.forEach { c ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, if (c.resolved) labColors.logicHigh.copy(alpha = 0.5f) else cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${c.author} (${c.role})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(c.timestamp, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Text(c.comment, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
