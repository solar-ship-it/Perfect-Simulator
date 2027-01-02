package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NetMeteringApplicationMeta(
    val applicantName: String = "Square Textiles Ltd. (Unit-2)",
    val consumerAccountNumber: String = "DESCO-CUST-889124",
    val utilityProvider: String = "DESCO (Dhaka Electric Supply Company Ltd.)",
    val substationName: String = "Tongi 132/33/11kV Grid Substation",
    val transformerCapacityKva: Double = 1000.0,
    val solarCapacityKwp: Double = 500.0,
    val inverterBrandModel: String = "Huawei SUN2000-100KTL-M2 (SREDA Listed)",
    val panelBrandModel: String = "LONGi LR7-72HGD-600M (N-TOPCon)",
    val consumerCategory: String = "LT-3 / HT-1 Industrial",
    val siteAddress: String = "Plot 42-45, BSCIC Industrial Area, Tongi, Gazipur",
    val licensedEpcContractor: String = "Bengal Power Engineering Ltd. (SREDA Class-A)",
    val engineerName: String = "Engr. M. Atikul Islam, PEng",
    val applicationDate: String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
)

object NetMeteringApprovalPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "net_metering_application.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun exportPdfToFile(
        context: Context,
        meta: NetMeteringApplicationMeta = NetMeteringApplicationMeta(),
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "net_metering_application_${meta.consumerAccountNumber}.pdf")
        val doc = PdfDocument()

        val pageW = 595 // A4 Portrait width
        val pageH = 842 // A4 Portrait height
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        canvas.drawColor(Color.WHITE)

        val pText = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 11f; isAntiAlias = true }
        val pBold = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 12f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pTitle = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pSubtitle = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 10f; isAntiAlias = true }
        val pHeaderBg = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }
        val pBorder = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 1f; style = Paint.Style.STROKE }

        var y = 36f
        val leftM = 36f
        val rightM = pageW - 36f

        // Header
        canvas.drawRect(leftM, y, rightM, y + 68f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 68f, pBorder)

        val textX = if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            runCatching {
                val scaled = Bitmap.createScaledBitmap(logoBitmap, 44, 44, true)
                canvas.drawBitmap(scaled, leftM + 12f, y + 12f, null)
            }
            leftM + 66f
        } else {
            leftM + 14f
        }

        val epcTitle = branding?.displayTitle("APPLICATION FOR ROOFTOP SOLAR NET-METERING")
            ?: "APPLICATION FOR ROOFTOP SOLAR NET-METERING"
        if (branding?.hasBrandText == true) {
            canvas.drawText(epcTitle.take(44), textX, y + 20f, pTitle.apply { textSize = 14f })
            canvas.drawText("APPLICATION FOR ROOFTOP SOLAR NET-METERING (SREDA / IEC 61727)", textX, y + 36f, pBold.apply { textSize = 9.5f })
            canvas.drawText("Submitted to: ${meta.utilityProvider.take(46)}", textX, y + 52f, pSubtitle)
            pTitle.textSize = 16f
            pBold.textSize = 12f
        } else {
            canvas.drawText("APPLICATION FOR ROOFTOP SOLAR NET-METERING", textX, y + 24f, pTitle)
            canvas.drawText("Compliant with SREDA Guidelines & Bangladesh Electricity Grid Code (BDS IEC 61727)", textX, y + 42f, pSubtitle)
            canvas.drawText("Submitted to: ${meta.utilityProvider.take(48)}", textX, y + 56f, pSubtitle)
        }

        y += 82f

        fun drawSection(title: String, rows: List<Pair<String, String>>) {
            canvas.drawRect(leftM, y, rightM, y + 22f, pHeaderBg)
            canvas.drawText(title, leftM + 8f, y + 15f, pBold.apply { textSize = 10.5f })
            y += 24f

            rows.forEach { (label, value) ->
                canvas.drawRect(leftM, y, rightM, y + 20f, pBorder)
                canvas.drawText(label, leftM + 8f, y + 14f, pText.apply { textSize = 10f })
                canvas.drawText(value.take(46), leftM + 195f, y + 14f, pBold.apply { textSize = 10.2f })
                y += 20f
            }
            pBold.textSize = 12f
            pText.textSize = 11f
            y += 10f
        }

        drawSection("1. APPLICANT & CONSUMER INFORMATION", listOf(
            "Consumer Name:" to meta.applicantName,
            "Consumer A/C No.:" to meta.consumerAccountNumber,
            "Consumer Category:" to meta.consumerCategory,
            "Site Address:" to meta.siteAddress,
            "Serving Substation:" to meta.substationName
        ))

        val pctOfTx = if (meta.transformerCapacityKva > 0.0) {
            String.format(Locale.US, "%.1f%% of TX", meta.solarCapacityKwp / meta.transformerCapacityKva * 100.0)
        } else "N/A"
        drawSection("2. TECHNICAL SIZING & ELECTRICAL PARAMETERS", listOf(
            "Transformer Capacity:" to "${String.format(Locale.US, "%.0f", meta.transformerCapacityKva)} kVA (Dyn11)",
            "Solar PV Capacity:" to "${String.format(Locale.US, "%.1f", meta.solarCapacityKwp)} kWp ($pctOfTx)",
            "Inverter Equipment:" to meta.inverterBrandModel,
            "PV Module Specs:" to meta.panelBrandModel,
            "Anti-Islanding Safety:" to "IEC 62116 Certified (< 2.0s trip time)"
        ))

        drawSection("3. LICENSED EPC & COMPLIANCE CERTIFICATION", listOf(
            "Licensed EPC Contractor:" to meta.licensedEpcContractor,
            "Design Engineer:" to meta.engineerName,
            "Application Date:" to meta.applicationDate,
            "Statutory Compliance:" to "SREDA Enlisted & BDS IEC 61439 Standard"
        ))

        y += 8f
        canvas.drawText(
            "Declaration: I/We hereby declare that the solar PV interconnection complies with all SREDA & Utility Net-Metering safety standards.",
            leftM, y, pSubtitle.apply { textSize = 8.6f }
        )
        y += 16f

        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = canvas,
            x = leftM,
            y = y,
            width = rightM - leftM,
            engineerName = meta.engineerName,
            clientName = meta.applicantName,
            dateStr = meta.applicationDate,
            branding = branding,
            accentColor = Color.rgb(30, 58, 138)
        )

        CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        val fy = pageH - 22f
        canvas.drawLine(leftM, fy - 10f, rightM, fy - 10f, pBorder)
        val footerText = CompanyBrandingStore.resolveFooterText(
            branding = branding,
            defaultDocTitle = "Net-Metering Application • ${meta.utilityProvider}",
            fallbackAppLabel = "Perfect Simulator"
        )
        canvas.drawText(footerText.take(90), leftM, fy, pSubtitle.apply { textSize = 7.8f })

        doc.finishPage(page)

        doc.writeTo(file.outputStream())
        doc.close()
        return file
    }

    fun sharePdf(context: Context, meta: NetMeteringApplicationMeta = NetMeteringApplicationMeta()) {
        runCatching {
            val file = exportPdfToFile(context, meta)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Net Metering Approval Application - ${meta.applicantName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Net-Metering Application PDF"))
        }
    }
}
