package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.CompanyBrandingStore

@Composable
fun CompanyBrandingCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var profile by remember { mutableStateOf(CompanyBrandingStore.load(context)) }
    var logoBitmap by remember { mutableStateOf<Bitmap?>(CompanyBrandingStore.loadLogoBitmap(context, profile)) }
    var companyName by remember(profile.companyName) { mutableStateOf(profile.companyName) }
    var tagline by remember(profile.tagline) { mutableStateOf(profile.tagline) }
    var phone by remember(profile.phone) { mutableStateOf(profile.phone) }
    var email by remember(profile.email) { mutableStateOf(profile.email) }
    var address by remember(profile.address) { mutableStateOf(profile.address) }
    var licenseNo by remember(profile.licenseNo) { mutableStateOf(profile.licenseNo) }
    var watermarkEnabled by remember(profile.watermarkEnabled) { mutableStateOf(profile.watermarkEnabled) }
    var watermarkOpacityPct by remember(profile.watermarkOpacityPct) { mutableIntStateOf(profile.watermarkOpacityPct) }
    var watermarkText by remember(profile.watermarkText) { mutableStateOf(profile.watermarkText) }
    var pdfFooterNote by remember(profile.pdfFooterNote) { mutableStateOf(profile.pdfFooterNote) }
    var statusText by remember { mutableStateOf("") }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val res = CompanyBrandingStore.saveLogoFromUri(context, uri)
            res.onSuccess { updated ->
                profile = updated
                logoBitmap = CompanyBrandingStore.loadLogoBitmap(context, updated)
                statusText = "Company logo saved for PDF headers & watermarks."
            }.onFailure { err ->
                statusText = "Logo import failed: ${err.message ?: "error"}"
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("settings_branding_card")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Business, contentDescription = "Company branding", tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("PDF Company Profile, Watermark & Footer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Applied to BOQ, Tender, RCC Layout, Site Audit, Thermal & Sign-Off PDFs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(60.dp)
                ) {
                    val bmp = logoBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Company logo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Image, contentDescription = "No logo", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("branding_pick_logo_btn")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (logoBitmap == null) "Pick Logo Image" else "Change Logo", maxLines = 1)
                    }
                    if (logoBitmap != null) {
                        TextButton(
                            onClick = {
                                profile = CompanyBrandingStore.clearLogo(context)
                                logoBitmap = null
                                statusText = "Logo removed."
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("branding_remove_logo_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove Logo")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = companyName,
                onValueChange = { companyName = it },
                label = { Text("Company Name") },
                placeholder = { Text("e.g., Bengal Solar EPC Ltd.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("branding_name_input")
            )
            OutlinedTextField(
                value = tagline,
                onValueChange = { tagline = it },
                label = { Text("Tagline / Specialty") },
                placeholder = { Text("e.g., SREDA Net-Metering & C&I Rooftop EPC") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("branding_tagline_input")
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("branding_phone_input")
                )
                OutlinedTextField(
                    value = licenseNo,
                    onValueChange = { licenseNo = it },
                    label = { Text("License / Reg #") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("branding_license_input")
                )
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email / Website") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("branding_email_input")
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Office Address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("branding_address_input")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("PDF Page Logo Watermark", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Faint centered logo & diagonal stamp on every exported PDF page",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = watermarkEnabled,
                    onCheckedChange = { watermarkEnabled = it },
                    modifier = Modifier.testTag("branding_watermark_toggle")
                )
            }

            if (watermarkEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Opacity:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf(6, 10, 15, 22).forEach { pct ->
                        FilterChip(
                            selected = watermarkOpacityPct == pct,
                            onClick = { watermarkOpacityPct = pct },
                            label = { Text("$pct%", maxLines = 1) },
                            modifier = Modifier.testTag("branding_watermark_opacity_$pct")
                        )
                    }
                }
                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark Stamp Text (Optional)") },
                    placeholder = { Text("Defaults to Company Name if blank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("branding_watermark_text_input")
                )
            }

            OutlinedTextField(
                value = pdfFooterNote,
                onValueChange = { pdfFooterNote = it },
                label = { Text("Custom PDF Footer Note") },
                placeholder = { Text("e.g., Valid 15 days • Certified SREDA Net-Metering EPC") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("branding_footer_note_input")
            )

            Button(
                onClick = {
                    val toSave = CompanyBrandingProfile(
                        companyName = companyName,
                        tagline = tagline,
                        phone = phone,
                        email = email,
                        address = address,
                        licenseNo = licenseNo,
                        logoFileName = profile.logoFileName,
                        watermarkEnabled = watermarkEnabled,
                        watermarkOpacityPct = watermarkOpacityPct,
                        watermarkText = watermarkText,
                        pdfFooterNote = pdfFooterNote
                    )
                    CompanyBrandingStore.save(context, toSave).onSuccess { saved ->
                        profile = saved
                        statusText = "Company profile, watermark & footer saved for all PDF exports."
                    }.onFailure { err ->
                        statusText = "Save failed: ${err.message ?: "error"}"
                    }
                },
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("branding_save_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save PDF Company Profile")
            }

            if (statusText.isNotBlank()) {
                Text(
                    statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("branding_status_text")
                )
            }
        }
    }
}
