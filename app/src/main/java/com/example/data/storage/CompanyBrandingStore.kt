package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class CompanyBrandingProfile(
    val companyName: String = "",
    val tagline: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val licenseNo: String = "",
    val logoFileName: String = "",
    val watermarkEnabled: Boolean = true,
    val watermarkOpacityPct: Int = 10,
    val watermarkText: String = "",
    val pdfFooterNote: String = ""
) {
    val hasBrandText: Boolean
        get() = companyName.isNotBlank() || phone.isNotBlank() || email.isNotBlank() || address.isNotBlank() || licenseNo.isNotBlank()

    fun displayTitle(fallback: String = "SOLAR PV ENGINEERING"): String =
        companyName.trim().ifBlank { fallback }

    fun contactLine(): String =
        listOf(phone, email, licenseNo.takeIf { it.isNotBlank() }?.let { "Lic: $it" } ?: "")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("  •  ")

    fun resolvedWatermarkStamp(): String =
        watermarkText.trim().ifBlank { companyName.trim() }
}

object CompanyBrandingStore {

    private const val BRANDING_DIR = "branding"
    private const val PROFILE_FILE = "profile.json"
    private const val LOGO_FILE = "company_logo.png"
    private const val MAX_LOGO_PX = 512

    private fun brandingDir(context: Context): File =
        File(context.filesDir, BRANDING_DIR).apply { mkdirs() }

    private fun profileFile(context: Context): File =
        File(brandingDir(context), PROFILE_FILE)

    private fun safeLogoFile(context: Context, fileName: String = LOGO_FILE): File? {
        val clean = fileName.trim()
        if (clean.isEmpty()) return null
        val dir = brandingDir(context).canonicalFile
        val safeName = clean.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(dir, safeName).canonicalFile
        return if (file.path.startsWith(dir.path + File.separator)) file else null
    }

    fun load(context: Context): CompanyBrandingProfile {
        val f = profileFile(context)
        if (!f.exists()) return CompanyBrandingProfile()
        return runCatching {
            val obj = JSONObject(f.readText(Charsets.UTF_8))
            CompanyBrandingProfile(
                companyName = obj.optString("companyName", ""),
                tagline = obj.optString("tagline", ""),
                phone = obj.optString("phone", ""),
                email = obj.optString("email", ""),
                address = obj.optString("address", ""),
                licenseNo = obj.optString("licenseNo", ""),
                logoFileName = obj.optString("logoFileName", ""),
                watermarkEnabled = obj.optBoolean("watermarkEnabled", true),
                watermarkOpacityPct = obj.optInt("watermarkOpacityPct", 10).coerceIn(4, 30),
                watermarkText = obj.optString("watermarkText", ""),
                pdfFooterNote = obj.optString("pdfFooterNote", "")
            )
        }.getOrDefault(CompanyBrandingProfile())
    }

    fun save(context: Context, profile: CompanyBrandingProfile): Result<CompanyBrandingProfile> = runCatching {
        val cleaned = profile.copy(
            companyName = profile.companyName.trim().take(80),
            tagline = profile.tagline.trim().take(100),
            phone = profile.phone.trim().take(40),
            email = profile.email.trim().take(80),
            address = profile.address.trim().take(140),
            licenseNo = profile.licenseNo.trim().take(60),
            logoFileName = profile.logoFileName.trim().take(60),
            watermarkEnabled = profile.watermarkEnabled,
            watermarkOpacityPct = profile.watermarkOpacityPct.coerceIn(4, 30),
            watermarkText = profile.watermarkText.trim().take(60),
            pdfFooterNote = profile.pdfFooterNote.trim().take(140)
        )
        val obj = JSONObject().apply {
            put("companyName", cleaned.companyName)
            put("tagline", cleaned.tagline)
            put("phone", cleaned.phone)
            put("email", cleaned.email)
            put("address", cleaned.address)
            put("licenseNo", cleaned.licenseNo)
            put("logoFileName", cleaned.logoFileName)
            put("watermarkEnabled", cleaned.watermarkEnabled)
            put("watermarkOpacityPct", cleaned.watermarkOpacityPct)
            put("watermarkText", cleaned.watermarkText)
            put("pdfFooterNote", cleaned.pdfFooterNote)
        }
        val dir = brandingDir(context)
        val tmp = File(dir, "$PROFILE_FILE.tmp")
        tmp.writeText(obj.toString(2), Charsets.UTF_8)
        val target = File(dir, PROFILE_FILE)
        if (!tmp.renameTo(target)) {
            target.writeText(obj.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
        cleaned
    }

    fun saveLogoFromUri(context: Context, uri: Uri): Result<CompanyBrandingProfile> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read selected image.")
        require(bytes.isNotEmpty()) { "Selected image file is empty." }
        saveLogoBytes(context, bytes).getOrThrow()
    }

    fun saveLogoBytes(context: Context, bytes: ByteArray): Result<CompanyBrandingProfile> = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image format." }

        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_LOGO_PX * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: throw IllegalStateException("Unable to decode image.")

        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > MAX_LOGO_PX) {
            val factor = MAX_LOGO_PX.toFloat() / longest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * factor).toInt().coerceAtLeast(1),
                (decoded.height * factor).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }

        val target = safeLogoFile(context, LOGO_FILE)
            ?: throw IllegalStateException("Invalid logo destination path.")
        FileOutputStream(target).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()

        val updated = load(context).copy(logoFileName = LOGO_FILE)
        save(context, updated).getOrThrow()
    }

    fun loadLogoBitmap(context: Context, profile: CompanyBrandingProfile = load(context)): Bitmap? {
        if (profile.logoFileName.isBlank()) return null
        val file = safeLogoFile(context, profile.logoFileName) ?: return null
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun clearLogo(context: Context): CompanyBrandingProfile {
        val current = load(context)
        safeLogoFile(context, current.logoFileName.ifBlank { LOGO_FILE })?.delete()
        val updated = current.copy(logoFileName = "")
        save(context, updated)
        return updated
    }

    fun drawPdfWatermark(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        branding: CompanyBrandingProfile?,
        logoBitmap: Bitmap?
    ) {
        if (branding == null || !branding.watermarkEnabled) return
        val stampText = branding.resolvedWatermarkStamp()
        val hasBitmap = logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0
        if (!hasBitmap && stampText.isBlank()) return

        val opacityPct = branding.watermarkOpacityPct.coerceIn(4, 30)
        val bmpAlpha = (opacityPct * 255 / 100).coerceIn(10, 76)
        val textAlpha = (bmpAlpha * 0.78f).toInt().coerceIn(8, 62)

        val cx = pageWidth * 0.5f
        val cy = pageHeight * 0.54f

        if (hasBitmap && logoBitmap != null) {
            val maxDim = minOf(pageWidth, pageHeight) * 0.36f
            val scale = minOf(maxDim / logoBitmap.width, maxDim / logoBitmap.height)
            val dw = logoBitmap.width * scale
            val dh = logoBitmap.height * scale
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = bmpAlpha
            }
            val dest = RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f)
            runCatching { canvas.drawBitmap(logoBitmap, null, dest, paint) }
        }

        if (stampText.isNotBlank()) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                alpha = textAlpha
                textSize = if (pageWidth > 700f) 34f else 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.save()
            val textY = if (hasBitmap) cy + minOf(pageWidth, pageHeight) * 0.23f else cy
            canvas.rotate(-26f, cx, textY)
            canvas.drawText(stampText.take(36), cx, textY, textPaint)
            canvas.restore()
        }
    }

    fun resolveFooterText(
        branding: CompanyBrandingProfile?,
        defaultDocTitle: String,
        fallbackAppLabel: String = "Perfect Simulator"
    ): String {
        val customNote = branding?.pdfFooterNote?.trim().orEmpty()
        val base = branding?.companyName?.trim()?.takeIf { it.isNotBlank() }?.let {
            "$it • $defaultDocTitle"
        } ?: "$fallbackAppLabel • $defaultDocTitle"
        return if (customNote.isNotBlank()) "$customNote  |  $base" else base
    }

    /**
     * Draws a crisp two-column Engineer Sign-Off & Client Acceptance block on PDFs.
     * Returns total vertical height consumed (82f).
     */
    fun drawSignatureAcceptanceBlock(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        engineerName: String = "",
        clientName: String = "",
        dateStr: String = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date()),
        branding: CompanyBrandingProfile? = null,
        accentColor: Int = Color.rgb(15, 118, 110)
    ): Float {
        val blockH = 82f
        val gap = 12f
        val colW = ((width - gap) / 2f).coerceAtLeast(140f)
        val rightX = x + colW + gap

        val cNavy = Color.rgb(15, 23, 42)
        val cSlate = Color.rgb(71, 85, 105)
        val pBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val pHeaderBar = Paint().apply { color = accentColor }
        val pBorder = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 0.9f; style = Paint.Style.STROKE }
        val pLine = Paint().apply { color = Color.rgb(148, 163, 184); strokeWidth = 0.9f }
        val pHdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cNavy
            textSize = 8.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cSlate
            textSize = 7.2f
        }

        // Left Column: Engineer Certification
        canvas.drawRoundRect(RectF(x, y, x + colW, y + blockH), 5f, 5f, pBg)
        canvas.drawRoundRect(RectF(x, y, x + colW, y + blockH), 5f, 5f, pBorder)
        canvas.drawRect(x, y, x + colW, y + 17f, pHeaderBar)
        canvas.drawText("PREPARED & CERTIFIED BY (ENGINEER)", x + 7f, y + 11.5f, pHdrTxt)

        val resolvedEng = engineerName.trim().ifBlank { "Authorized Solar Design Engineer" }
        val licPart = branding?.licenseNo?.trim()?.takeIf { it.isNotBlank() }?.let { " • Lic: $it" }.orEmpty()
        canvas.drawText((resolvedEng + licPart).take(44), x + 7f, y + 30f, pBold)
        canvas.drawText("EPC: ${(branding?.companyName?.trim()?.takeIf { it.isNotBlank() } ?: "Perfect Simulator Engineering").take(38)}", x + 7f, y + 41f, pMuted)
        canvas.drawLine(x + 8f, y + 63f, x + colW - 8f, y + 63f, pLine)
        canvas.drawText("Signature & Stamp", x + 8f, y + 74f, pMuted)
        val dateLbl = "Date: $dateStr"
        canvas.drawText(dateLbl, x + colW - 8f - pMuted.measureText(dateLbl), y + 74f, pMuted)

        // Right Column: Client Acceptance
        canvas.drawRoundRect(RectF(rightX, y, rightX + colW, y + blockH), 5f, 5f, pBg)
        canvas.drawRoundRect(RectF(rightX, y, rightX + colW, y + blockH), 5f, 5f, pBorder)
        canvas.drawRect(rightX, y, rightX + colW, y + 17f, pHeaderBar)
        canvas.drawText("CLIENT ACCEPTANCE & APPROVAL", rightX + 7f, y + 11.5f, pHdrTxt)

        val resolvedClient = clientName.trim().ifBlank { "Authorized Client Representative" }
        canvas.drawText("Client / Owner: ${resolvedClient.take(30)}", rightX + 7f, y + 30f, pBold)

        // Approval status checkboxes
        val cbY = y + 36f
        canvas.drawRect(rightX + 8f, cbY, rightX + 15f, cbY + 7f, pBorder)
        canvas.drawText("Approved", rightX + 19f, cbY + 6.5f, pMuted)
        val cb2X = rightX + 74f
        canvas.drawRect(cb2X, cbY, cb2X + 7f, cbY + 7f, pBorder)
        canvas.drawText("Approved w/ Notes", cb2X + 11f, cbY + 6.5f, pMuted)
        val cb3X = rightX + 162f
        if (cb3X + 46f < rightX + colW) {
            canvas.drawRect(cb3X, cbY, cb3X + 7f, cbY + 7f, pBorder)
            canvas.drawText("Revise", cb3X + 11f, cbY + 6.5f, pMuted)
        }

        canvas.drawLine(rightX + 8f, y + 63f, rightX + colW - 8f, y + 63f, pLine)
        canvas.drawText("Authorized Signature & Name", rightX + 8f, y + 74f, pMuted)
        val cDateLbl = "Date: ____/____/20__"
        canvas.drawText(cDateLbl, rightX + colW - 8f - pMuted.measureText(cDateLbl), y + 74f, pMuted)

        return blockH
    }
}
