package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
    val logoFileName: String = ""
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
                logoFileName = obj.optString("logoFileName", "")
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
            logoFileName = profile.logoFileName.trim().take(60)
        )
        val obj = JSONObject().apply {
            put("companyName", cleaned.companyName)
            put("tagline", cleaned.tagline)
            put("phone", cleaned.phone)
            put("email", cleaned.email)
            put("address", cleaned.address)
            put("licenseNo", cleaned.licenseNo)
            put("logoFileName", cleaned.logoFileName)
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
}
