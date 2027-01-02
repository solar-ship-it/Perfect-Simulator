package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ReviewSignOffStatus(val label: String) {
    PENDING_REVIEW("Pending Review"),
    APPROVED_WITH_COMMENTS("Approved w/ Comments"),
    APPROVED_FOR_CONSTRUCTION("Approved (AFC)"),
    REVISE_RESUBMIT("Revise & Resubmit")
}

enum class MarkupDiscipline(val label: String) {
    ELECTRICAL("Electrical / SLD"),
    SOLAR_PV("Solar Layout / Shade"),
    PROTECTION("Protection / Earth"),
    CIVIL_RCC("Civil / RCC"),
    COMMERCIAL("BOQ / Commercial")
}

enum class MarkupSeverity(val label: String) {
    BLOCKER("Blocker"),
    MAJOR("Major"),
    MINOR("Minor"),
    INFO("Info")
}

data class ProjectMarkupItem(
    val id: String = "mk_${UUID.randomUUID().toString().take(8)}",
    val drawingRef: String,
    val discipline: MarkupDiscipline = MarkupDiscipline.ELECTRICAL,
    val severity: MarkupSeverity = MarkupSeverity.MAJOR,
    val author: String = "Engr. Atikul Islam",
    val role: String = "Lead Electrical PE",
    val comment: String,
    val resolutionNote: String = "",
    val resolved: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ProjectReviewSession(
    val projectName: String = "Apex Spinning & Textile 250 kWp Rooftop PV",
    val jobCode: String = "JOB-2026-014",
    val revision: String = "Rev B",
    val reviewerName: String = "Engr. Atikul Islam, PE",
    val reviewerRole: String = "Principal Solar & Protection Engineer",
    val recipientEmail: String = "",
    val signOffStatus: ReviewSignOffStatus = ReviewSignOffStatus.PENDING_REVIEW,
    val signOffNotes: String = "Verify ACB breaking rating and RCC ballast dead load prior to AFC issue.",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class ReviewLogState(
    val session: ProjectReviewSession,
    val items: List<ProjectMarkupItem>
)

object ReviewMarkupPdfExporter {

    private const val STORE_FILE = "project_review_markups.json"

    private fun storeFile(context: Context): File = File(context.filesDir, STORE_FILE)

    private fun defaultState(): ReviewLogState {
        val now = System.currentTimeMillis()
        return ReviewLogState(
            session = ProjectReviewSession(updatedAtMs = now),
            items = listOf(
                ProjectMarkupItem(
                    id = "mk_1",
                    drawingRef = "SLD-E-01",
                    discipline = MarkupDiscipline.PROTECTION,
                    severity = MarkupSeverity.BLOCKER,
                    author = "Engr. Atikul Islam",
                    role = "Lead Electrical PE",
                    comment = "Verify 1600A ACB short-circuit breaking rating (50 kA vs 65 kA) at 400V PCC busbar.",
                    resolutionNote = "",
                    resolved = false,
                    updatedAtMs = now
                ),
                ProjectMarkupItem(
                    id = "mk_2",
                    drawingRef = "RCC-PV-02",
                    discipline = MarkupDiscipline.SOLAR_PV,
                    severity = MarkupSeverity.MAJOR,
                    author = "S. Mahmud",
                    role = "PV Design Engineer",
                    comment = "Check Dec 21 09:00 shadow clearance behind 3.2m NW water tank; auto-skip 4 heavily shaded modules.",
                    resolutionNote = "Shifted row 3 pitch to 2.65 m; winter shade loss reduced to 3.8%.",
                    resolved = true,
                    updatedAtMs = now - 3_600_000L
                ),
                ProjectMarkupItem(
                    id = "mk_3",
                    drawingRef = "ERT-04",
                    discipline = MarkupDiscipline.ELECTRICAL,
                    severity = MarkupSeverity.MINOR,
                    author = "M. Rahman",
                    role = "Site EPC Manager",
                    comment = "Earth pit continuity measured at 0.8 Ω. Ready for utility net-metering witness inspection.",
                    resolutionNote = "Recorded in Site Audit report; approved.",
                    resolved = true,
                    updatedAtMs = now - 7_200_000L
                )
            )
        )
    }

    fun load(context: Context): ReviewLogState {
        val f = storeFile(context)
        if (!f.exists()) {
            val seeded = defaultState()
            save(context, seeded.session, seeded.items)
            return seeded
        }
        return runCatching {
            val root = JSONObject(f.readText(Charsets.UTF_8))
            val sObj = root.optJSONObject("session")
            val session = if (sObj != null) {
                val st = ReviewSignOffStatus.entries.firstOrNull { it.name == sObj.optString("signOffStatus") }
                    ?: ReviewSignOffStatus.PENDING_REVIEW
                ProjectReviewSession(
                    projectName = sObj.optString("projectName", "Rooftop Solar Project"),
                    jobCode = sObj.optString("jobCode", "JOB-2026-014"),
                    revision = sObj.optString("revision", "Rev A"),
                    reviewerName = sObj.optString("reviewerName", "Lead Engineer"),
                    reviewerRole = sObj.optString("reviewerRole", "PE Reviewer"),
                    recipientEmail = sObj.optString("recipientEmail", ""),
                    signOffStatus = st,
                    signOffNotes = sObj.optString("signOffNotes", ""),
                    updatedAtMs = sObj.optLong("updatedAtMs", System.currentTimeMillis())
                )
            } else {
                ProjectReviewSession()
            }
            val arr = root.optJSONArray("items") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val disc = MarkupDiscipline.entries.firstOrNull { it.name == o.optString("discipline") }
                        ?: MarkupDiscipline.ELECTRICAL
                    val sev = MarkupSeverity.entries.firstOrNull { it.name == o.optString("severity") }
                        ?: MarkupSeverity.MAJOR
                    add(
                        ProjectMarkupItem(
                            id = o.optString("id", "mk_${i + 1}"),
                            drawingRef = o.optString("drawingRef", "SLD-01"),
                            discipline = disc,
                            severity = sev,
                            author = o.optString("author", "Engineer"),
                            role = o.optString("role", "Reviewer"),
                            comment = o.optString("comment", ""),
                            resolutionNote = o.optString("resolutionNote", ""),
                            resolved = o.optBoolean("resolved", false),
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
            ReviewLogState(session, items)
        }.getOrElse { defaultState() }
    }

    fun save(context: Context, session: ProjectReviewSession, items: List<ProjectMarkupItem>): ReviewLogState {
        val updatedSession = session.copy(updatedAtMs = System.currentTimeMillis())
        val root = JSONObject().apply {
            put(
                "session",
                JSONObject().apply {
                    put("projectName", updatedSession.projectName)
                    put("jobCode", updatedSession.jobCode)
                    put("revision", updatedSession.revision)
                    put("reviewerName", updatedSession.reviewerName)
                    put("reviewerRole", updatedSession.reviewerRole)
                    put("recipientEmail", updatedSession.recipientEmail)
                    put("signOffStatus", updatedSession.signOffStatus.name)
                    put("signOffNotes", updatedSession.signOffNotes)
                    put("updatedAtMs", updatedSession.updatedAtMs)
                }
            )
            val arr = JSONArray()
            items.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("drawingRef", m.drawingRef)
                        put("discipline", m.discipline.name)
                        put("severity", m.severity.name)
                        put("author", m.author)
                        put("role", m.role)
                        put("comment", m.comment)
                        put("resolutionNote", m.resolutionNote)
                        put("resolved", m.resolved)
                        put("updatedAtMs", m.updatedAtMs)
                    }
                )
            }
            put("items", arr)
        }
        val target = storeFile(context)
        val tmp = File(context.filesDir, "$STORE_FILE.tmp")
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(root.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
        return ReviewLogState(updatedSession, items)
    }

    fun buildTextSummary(session: ProjectReviewSession, items: List<ProjectMarkupItem>): String {
        val openCount = items.count { !it.resolved }
        val resolvedCount = items.count { it.resolved }
        val blockerCount = items.count { !it.resolved && it.severity == MarkupSeverity.BLOCKER }
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(Date(session.updatedAtMs))
        return buildString {
            appendLine("ENGINEERING REVIEW & SIGN-OFF LOG")
            appendLine("Project: ${session.projectName} [${session.jobCode}] · ${session.revision}")
            appendLine("Sign-Off Status: ${session.signOffStatus.label}")
            appendLine("Reviewer: ${session.reviewerName} (${session.reviewerRole})")
            appendLine("Summary: ${items.size} markups | $openCount Open ($blockerCount Blockers) | $resolvedCount Resolved")
            appendLine("Updated: $dateStr")
            if (session.signOffNotes.isNotBlank()) {
                appendLine("Sign-Off Note: ${session.signOffNotes}")
            }
            appendLine()
            items.forEachIndexed { idx, m ->
                val state = if (m.resolved) "RESOLVED" else "OPEN"
                appendLine("${idx + 1}. [$state · ${m.severity.label.uppercase()}] ${m.drawingRef} (${m.discipline.label})")
                appendLine("   By ${m.author}: ${m.comment}")
                if (m.resolutionNote.isNotBlank()) {
                    appendLine("   Resolution: ${m.resolutionNote}")
                }
            }
        }.trim()
    }

    private fun safeFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }.canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "project_review_signoff.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun exportPdfToFile(
        context: Context,
        session: ProjectReviewSession,
        items: List<ProjectMarkupItem>,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val tag = session.jobCode.take(20).replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "review" }
        val file = safeFile(context, "review_signoff_${tag}.pdf")
        val doc = PdfDocument()

        val pageW = 595
        val pageH = 842
        val leftM = 34f
        val rightM = pageW - 34f
        val contentW = rightM - leftM

        val pBrand = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 11f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pTitle = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 14f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pBold = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pText = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 8.4f; isAntiAlias = true }
        val pSmall = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 7.4f; isAntiAlias = true }
        val pHeaderBg = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }
        val pBorder = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 0.8f; style = Paint.Style.STROKE }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = 28f
        // Header Box
        canvas.drawRect(leftM, y, rightM, y + 66f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 66f, pBorder)
        val textX = if (logoBitmap != null) {
            runCatching {
                val scaled = Bitmap.createScaledBitmap(logoBitmap, 44, 44, true)
                canvas.drawBitmap(scaled, leftM + 10f, y + 11f, null)
            }
            leftM + 64f
        } else {
            leftM + 12f
        }
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        canvas.drawText(branding?.displayTitle("ENGINEERING DESIGN REVIEW") ?: "ENGINEERING DESIGN REVIEW", textX, y + 17f, pBrand)
        canvas.drawText("PROJECT REVIEW & SIGN-OFF REGISTER", textX, y + 34f, pTitle)
        canvas.drawText(
            "${session.projectName.take(40)}  •  ${session.jobCode} (${session.revision})  •  $dateStr",
            textX, y + 48f, pSmall
        )
        val contact = branding?.contactLine().orEmpty()
        if (contact.isNotBlank()) canvas.drawText(contact.take(78), textX, y + 59f, pSmall)
        y += 76f

        // Sign-Off Summary Strip
        val openCount = items.count { !it.resolved }
        val blockerCount = items.count { !it.resolved && it.severity == MarkupSeverity.BLOCKER }
        val resolvedCount = items.count { it.resolved }
        val kpis = listOf(
            "Sign-Off Decision" to session.signOffStatus.label,
            "Total Markups" to "${items.size} items",
            "Open / Blockers" to "$openCount open ($blockerCount blocker)",
            "Resolved" to "$resolvedCount closed"
        )
        val kpiW = contentW / kpis.size
        kpis.forEachIndexed { idx, (k, v) ->
            val x0 = leftM + idx * kpiW
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, pHeaderBg)
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, pBorder)
            canvas.drawText(k, x0 + 6f, y + 13f, pSmall)
            canvas.drawText(v.take(22), x0 + 6f, y + 28f, pBold)
        }
        y += 46f

        if (session.signOffNotes.isNotBlank()) {
            canvas.drawRect(leftM, y, rightM, y + 26f, pBorder)
            canvas.drawText("Sign-Off Remarks: ${session.signOffNotes.take(86)}", leftM + 8f, y + 16f, pText)
            y += 34f
        }

        // Table Header
        fun drawTableHeader(atY: Float): Float {
            canvas.drawRect(leftM, atY, rightM, atY + 20f, pHeaderBg)
            canvas.drawRect(leftM, atY, rightM, atY + 20f, pBorder)
            canvas.drawText("Ref", leftM + 6f, atY + 13.5f, pBold)
            canvas.drawText("Discipline / Sev", leftM + 66f, atY + 13.5f, pBold)
            canvas.drawText("Markup Comment & Resolution", leftM + 178f, atY + 13.5f, pBold)
            canvas.drawText("Status", rightM - 54f, atY + 13.5f, pBold)
            return atY + 20f
        }

        y = drawTableHeader(y)

        items.forEach { m ->
            if (y > pageH - 135f) {
                CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
                val fyCont = pageH - 20f
                canvas.drawLine(leftM, fyCont - 10f, rightM, fyCont - 10f, pBorder)
                val footCont = CompanyBrandingStore.resolveFooterText(branding, "Project Review Register • $dateStr", "Project Review Register")
                canvas.drawText(footCont.take(92), leftM, fyCont, pSmall)
                canvas.drawText("Page $pageNum", rightM - 34f, fyCont, pSmall)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                y = drawTableHeader(32f)
            }
            val commentLines = wrapText(m.comment, 52).take(2)
            val resLines = if (m.resolutionNote.isNotBlank()) wrapText("Fix: ${m.resolutionNote}", 52).take(2) else emptyList()
            val rowH = 18f + (commentLines.size + resLines.size) * 11f
            canvas.drawRect(leftM, y, rightM, y + rowH, pBorder)
            canvas.drawText(m.drawingRef.take(10), leftM + 6f, y + 14f, pBold)
            canvas.drawText(m.discipline.label.take(18), leftM + 66f, y + 14f, pSmall)
            canvas.drawText(m.severity.label.uppercase(), leftM + 66f, y + 25f, Paint(pBold).apply {
                textSize = 7.2f
                color = when (m.severity) {
                    MarkupSeverity.BLOCKER -> Color.rgb(185, 28, 28)
                    MarkupSeverity.MAJOR -> Color.rgb(180, 83, 9)
                    MarkupSeverity.MINOR -> Color.rgb(37, 99, 235)
                    MarkupSeverity.INFO -> Color.rgb(71, 85, 105)
                }
            })

            var lineY = y + 14f
            commentLines.forEach { line ->
                canvas.drawText(line, leftM + 178f, lineY, pText)
                lineY += 11f
            }
            resLines.forEach { line ->
                canvas.drawText(line, leftM + 178f, lineY, Paint(pSmall).apply { color = Color.rgb(21, 128, 61) })
                lineY += 11f
            }

            val stText = if (m.resolved) "RESOLVED" else "OPEN"
            canvas.drawText(stText, rightM - 54f, y + 14f, Paint(pBold).apply {
                textSize = 7.8f
                color = if (m.resolved) Color.rgb(22, 163, 74) else Color.rgb(185, 28, 28)
            })
            y += rowH
        }

        // Formal Signature Boxes at bottom of last page
        val sigY = (y + 18f).coerceAtLeast(pageH - 110f)
        if (sigY + 72f <= pageH - 28f) {
            val boxW = (contentW - 16f) / 2f
            canvas.drawRect(leftM, sigY, leftM + boxW, sigY + 68f, pBorder)
            canvas.drawText("LEAD ENGINEER / PE SIGN-OFF", leftM + 8f, sigY + 14f, pBold)
            canvas.drawText(session.reviewerName.take(34), leftM + 8f, sigY + 30f, pText)
            canvas.drawText(session.reviewerRole.take(36), leftM + 8f, sigY + 42f, pSmall)
            canvas.drawLine(leftM + 8f, sigY + 56f, leftM + boxW - 12f, sigY + 56f, pBorder)
            canvas.drawText("Signature & Date: $dateStr", leftM + 8f, sigY + 64f, pSmall)

            val rx = leftM + boxW + 16f
            canvas.drawRect(rx, sigY, rightM, sigY + 68f, pBorder)
            canvas.drawText("CLIENT / EPC ACCEPTANCE", rx + 8f, sigY + 14f, pBold)
            canvas.drawText("Status: ${session.signOffStatus.label}", rx + 8f, sigY + 30f, pText)
            canvas.drawText("Revision: ${session.revision}  •  Job: ${session.jobCode}", rx + 8f, sigY + 42f, pSmall)
            canvas.drawLine(rx + 8f, sigY + 56f, rightM - 12f, sigY + 56f, pBorder)
            canvas.drawText("Authorized Stamp & Date", rx + 8f, sigY + 64f, pSmall)
        }

        CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        val fy = pageH - 20f
        canvas.drawLine(leftM, fy - 10f, rightM, fy - 10f, pBorder)
        val footerText = CompanyBrandingStore.resolveFooterText(branding, "Project Review Register • $dateStr", "Project Review Register")
        canvas.drawText(footerText.take(92), leftM, fy, pSmall)
        canvas.drawText("Page $pageNum", rightM - 34f, fy, pSmall)

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun sharePdf(context: Context, file: File, subject: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Review Sign-Off PDF"))
    }

    fun shareEmail(
        context: Context,
        session: ProjectReviewSession,
        items: List<ProjectMarkupItem>,
        attachPdf: File? = null
    ): Result<Unit> = runCatching {
        val subject = "Review Sign-Off [${session.jobCode} ${session.revision}] - ${session.projectName}"
        val summary = buildTextSummary(session, items)
        val recipient = session.recipientEmail.trim()
        val intent = if (attachPdf != null && attachPdf.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", attachPdf)
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, summary)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, summary)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Email Review & Sign-Off Summary"))
    }

    private fun wrapText(text: String, maxChars: Int): List<String> {
        val words = text.trim().split(Regex("\\s+"))
        if (words.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (w in words) {
            if (cur.isEmpty()) {
                cur.append(w.take(maxChars))
            } else if (cur.length + 1 + w.length <= maxChars) {
                cur.append(' ').append(w)
            } else {
                out += cur.toString()
                cur.clear()
                cur.append(w.take(maxChars))
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }
}
