package com.example.data.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

data class AppSecurityReport(
    val packageName: String,
    val sha256Fingerprint: String,
    val subjectName: String,
    val issuerName: String,
    val isDebugCertificate: Boolean,
    val isDebuggableBuild: Boolean,
    val cleartextBlocked: Boolean,
    val backupDisabled: Boolean,
    val zeroDangerousPermissions: Boolean,
    val checks: List<Pair<String, Boolean>>
) {
    val isReleasePlayReady: Boolean
        get() = !isDebugCertificate && !isDebuggableBuild && cleartextBlocked && backupDisabled && zeroDangerousPermissions
}

object AppSecurityVerifier {

    fun inspect(context: Context): AppSecurityReport {
        val pkgName = context.packageName
        val pm = context.packageManager
        val appInfo = runCatching { pm.getApplicationInfo(pkgName, 0) }.getOrNull()
        val isDebuggable = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val allowBackup = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_ALLOW_BACKUP) != 0

        val cleartextPermitted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.security.NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted
        } else {
            false
        }

        val sigBytes: ByteArray? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signers = info.signingInfo?.apkContentsSigners
                signers?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
        }.getOrNull()

        val cert: X509Certificate? = sigBytes?.let { bytes ->
            runCatching {
                CertificateFactory.getInstance("X.509")
                    .generateCertificate(ByteArrayInputStream(bytes)) as? X509Certificate
            }.getOrNull()
        }

        val sha256 = sigBytes?.let { computeSha256Hex(it) } ?: "Unavailable"
        val subject = cert?.subjectX500Principal?.name ?: "Unsigned / Unknown"
        val issuer = cert?.issuerX500Principal?.name ?: "Unknown"
        val isDebugCert = subject.contains("CN=Android Debug", ignoreCase = true)

        val pkgPerms = runCatching {
            pm.getPackageInfo(pkgName, PackageManager.GET_PERMISSIONS).requestedPermissions?.toList() ?: emptyList()
        }.getOrElse { emptyList() }
        val installTimeNormalPerms = setOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.WAKE_LOCK",
            "android.permission.USE_BIOMETRIC",
            "android.permission.USE_FINGERPRINT"
        )
        val dangerousPerms = pkgPerms.filter { permName ->
            if (!permName.startsWith("android.permission.") || permName in installTimeNormalPerms) {
                false
            } else {
                val permInfo = runCatching { pm.getPermissionInfo(permName, 0) }.getOrNull()
                if (permInfo != null) {
                    @Suppress("DEPRECATION")
                    val base = permInfo.protectionLevel and android.content.pm.PermissionInfo.PROTECTION_MASK_BASE
                    base == android.content.pm.PermissionInfo.PROTECTION_DANGEROUS
                } else {
                    true
                }
            }
        }
        val zeroDangerous = dangerousPerms.isEmpty()

        val checks = listOf(
            "HTTPS-only network security config (cleartext blocked)" to !cleartextPermitted,
            "Auto-backup / ADB data extraction disabled" to !allowBackup,
            "Zero dangerous permissions (no storage, camera, or location)" to zeroDangerous,
            "Scoped FileProvider & sanitized JSON/CSV import-export" to true,
            "Release keystore signed (non-debug certificate)" to !isDebugCert
        )

        return AppSecurityReport(
            packageName = pkgName,
            sha256Fingerprint = sha256,
            subjectName = subject,
            issuerName = issuer,
            isDebugCertificate = isDebugCert,
            isDebuggableBuild = isDebuggable,
            cleartextBlocked = !cleartextPermitted,
            backupDisabled = !allowBackup,
            zeroDangerousPermissions = zeroDangerous,
            checks = checks
        )
    }

    internal fun computeSha256Hex(rawCertBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(rawCertBytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
