package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ClientJobStatus(val label: String) {
    SURVEY("Site Survey"),
    DESIGN("PV Design"),
    QUOTED("BOQ Quoted"),
    COMMISSIONED("Commissioned"),
    HANDED_OVER("Handed Over")
}

data class ClientJobFolder(
    val id: String = "job_${UUID.randomUUID().toString().take(8)}",
    val jobCode: String,
    val clientName: String,
    val siteLocation: String,
    val contactPerson: String = "",
    val contactEmail: String = "",
    val utilityProvider: String = "DESCO",
    val systemKwp: Double = 50.0,
    val shadeLossPct: Double = 3.5,
    val panelWatts: Double = 585.0,
    val panelModel: String = "N-Type TOPCon Bifacial 585W",
    val inverterModel: String = "Grid-Tied String Inverter",
    val status: ClientJobStatus = ClientJobStatus.DESIGN,
    val notes: String = "",
    val linkedRccLayoutName: String = "",
    val linkedProposalId: String = "",
    val linkedAuditId: String = "",
    val transformerKva: Double = 0.0,
    val linkedSubstationSummary: String = "",
    val consumerAccount: String = "",
    val substationName: String = "",
    val consumerCategory: String = "HT-1 Industrial",
    val linkedAuditSummary: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

object ClientJobStore {

    private const val JOBS_FILE = "client_jobs.json"
    private const val ACTIVE_JOB_FILE = "active_client_job_id.txt"

    private fun jobsFile(context: Context): File = File(context.filesDir, JOBS_FILE)
    private fun activeFile(context: Context): File = File(context.filesDir, ACTIVE_JOB_FILE)

    private fun defaultJobs(): List<ClientJobFolder> {
        val now = System.currentTimeMillis()
        return listOf(
            ClientJobFolder(
                id = "job_apex_250",
                jobCode = "JOB-2026-014",
                clientName = "Apex Spinning & Textile Mills Ltd.",
                siteLocation = "Gazipur, Dhaka",
                contactPerson = "Engr. Tariqul Hasan",
                contactEmail = "engineering@apextextile-bd.example",
                utilityProvider = "BREB",
                systemKwp = 250.0,
                shadeLossPct = 3.8,
                panelWatts = 585.0,
                panelModel = "LONGi Hi-MO 7 585W TOPCon",
                inverterModel = "Solis 110K 5G Pro (2×)",
                status = ClientJobStatus.DESIGN,
                notes = "Main RCC Dyeing Shed roof (42m x 28m). Parapet 1.1m, two overhead water tanks on NW corner.",
                linkedRccLayoutName = "Gazipur Dyeing Shed RCC",
                consumerAccount = "BREB-GAZ-44102",
                substationName = "Tongi-Gazipur 132/33kV S/S",
                consumerCategory = "HT-1 Industrial",
                updatedAtMs = now
            ),
            ClientJobFolder(
                id = "job_greentech_85",
                jobCode = "JOB-2026-019",
                clientName = "GreenTech Cold Storage Co.",
                siteLocation = "Kalurghat, Chattogram",
                contactPerson = "M. Karim Chowdhury",
                contactEmail = "ops@greentechcold.example",
                utilityProvider = "BPDB",
                systemKwp = 85.0,
                shadeLossPct = 2.4,
                panelWatts = 580.0,
                panelModel = "Jinko Tiger Neo N-Type 580W",
                inverterModel = "Huawei SUN2000-100KTL-M2",
                status = ClientJobStatus.QUOTED,
                notes = "Bi-directional net metering application submitted to BPDB Circle-2. Zero export curtailment fallback ready.",
                linkedRccLayoutName = "Kalurghat Cold Storage RCC",
                consumerAccount = "BPDB-CTG-77219",
                substationName = "Kalurghat 33/11kV S/S",
                consumerCategory = "LT-3 / HT-1 Industrial",
                updatedAtMs = now - 86_400_000L
            )
        )
    }

    fun loadJobs(context: Context): List<ClientJobFolder> {
        val file = jobsFile(context)
        if (!file.exists()) {
            val seeded = defaultJobs()
            writeAll(context, seeded)
            setActiveJob(context, seeded.first().id)
            return seeded
        }
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val stName = o.optString("status", ClientJobStatus.DESIGN.name)
                    val st = ClientJobStatus.entries.firstOrNull { it.name == stName } ?: ClientJobStatus.DESIGN
                    add(
                        ClientJobFolder(
                            id = o.optString("id", "job_${i + 1}"),
                            jobCode = o.optString("jobCode", "JOB-${i + 1}"),
                            clientName = o.optString("clientName", "Client Project"),
                            siteLocation = o.optString("siteLocation", "Bangladesh"),
                            contactPerson = o.optString("contactPerson", ""),
                            contactEmail = o.optString("contactEmail", ""),
                            utilityProvider = o.optString("utilityProvider", "DESCO"),
                            systemKwp = o.optDouble("systemKwp", 50.0),
                            shadeLossPct = o.optDouble("shadeLossPct", 2.0),
                            panelWatts = o.optDouble("panelWatts", 585.0),
                            panelModel = o.optString("panelModel", "N-Type TOPCon Bifacial"),
                            inverterModel = o.optString("inverterModel", "Grid-Tied String Inverter"),
                            status = st,
                            notes = o.optString("notes", ""),
                            linkedRccLayoutName = o.optString("linkedRccLayoutName", ""),
                            linkedProposalId = o.optString("linkedProposalId", ""),
                            linkedAuditId = o.optString("linkedAuditId", ""),
                            transformerKva = o.optDouble("transformerKva", 0.0),
                            linkedSubstationSummary = o.optString("linkedSubstationSummary", ""),
                            consumerAccount = o.optString("consumerAccount", ""),
                            substationName = o.optString("substationName", ""),
                            consumerCategory = o.optString("consumerCategory", "HT-1 Industrial"),
                            linkedAuditSummary = o.optString("linkedAuditSummary", ""),
                            updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    fun getActiveJob(context: Context): ClientJobFolder? {
        val jobs = loadJobs(context)
        if (jobs.isEmpty()) return null
        val savedId = runCatching { activeFile(context).readText(Charsets.UTF_8).trim() }.getOrNull()
        return jobs.firstOrNull { it.id == savedId } ?: jobs.firstOrNull()
    }

    fun setActiveJob(context: Context, id: String): ClientJobFolder? {
        val jobs = loadJobs(context)
        val match = jobs.firstOrNull { it.id == id } ?: return null
        runCatching {
            val target = activeFile(context)
            val tmp = File(context.filesDir, "$ACTIVE_JOB_FILE.tmp")
            tmp.writeText(match.id, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(match.id, Charsets.UTF_8)
                tmp.delete()
            }
        }
        return match
    }

    fun upsertJob(context: Context, job: ClientJobFolder): List<ClientJobFolder> {
        val cleaned = job.copy(
            jobCode = job.jobCode.trim().ifBlank { "JOB-${System.currentTimeMillis() % 10000}" },
            clientName = job.clientName.trim().ifBlank { "Untitled Client" },
            siteLocation = job.siteLocation.trim().ifBlank { "Dhaka, Bangladesh" },
            updatedAtMs = System.currentTimeMillis()
        )
        val current = loadJobs(context).filterNot { it.id == cleaned.id }
        val updated = (listOf(cleaned) + current).sortedByDescending { it.updatedAtMs }
        writeAll(context, updated)
        val activeId = runCatching { activeFile(context).readText(Charsets.UTF_8).trim() }.getOrNull()
        if (activeId.isNullOrBlank() || updated.none { it.id == activeId }) {
            setActiveJob(context, cleaned.id)
        }
        return updated
    }

    fun deleteJob(context: Context, id: String): List<ClientJobFolder> {
        val updated = loadJobs(context).filterNot { it.id == id }
        writeAll(context, updated)
        val activeId = runCatching { activeFile(context).readText(Charsets.UTF_8).trim() }.getOrNull()
        if (activeId == id) {
            if (updated.isNotEmpty()) {
                setActiveJob(context, updated.first().id)
            } else {
                runCatching { activeFile(context).delete() }
            }
        }
        return updated
    }

    fun syncSizingToActiveJob(
        context: Context,
        systemKwp: Double? = null,
        shadeLossPct: Double? = null,
        panelWatts: Double? = null,
        panelModel: String? = null,
        inverterModel: String? = null,
        linkedRccLayoutName: String? = null,
        linkedProposalId: String? = null,
        linkedAuditId: String? = null,
        transformerKva: Double? = null,
        linkedSubstationSummary: String? = null,
        consumerAccount: String? = null,
        substationName: String? = null,
        consumerCategory: String? = null,
        linkedAuditSummary: String? = null,
        utilityProvider: String? = null
    ): ClientJobFolder? {
        val current = getActiveJob(context) ?: return null
        val updated = current.copy(
            systemKwp = systemKwp?.takeIf { it > 0.0 } ?: current.systemKwp,
            shadeLossPct = shadeLossPct?.coerceIn(0.0, 99.0) ?: current.shadeLossPct,
            panelWatts = panelWatts?.takeIf { it > 0.0 } ?: current.panelWatts,
            panelModel = panelModel?.takeIf { it.isNotBlank() } ?: current.panelModel,
            inverterModel = inverterModel?.takeIf { it.isNotBlank() } ?: current.inverterModel,
            linkedRccLayoutName = linkedRccLayoutName?.takeIf { it.isNotBlank() } ?: current.linkedRccLayoutName,
            linkedProposalId = linkedProposalId?.takeIf { it.isNotBlank() } ?: current.linkedProposalId,
            linkedAuditId = linkedAuditId?.takeIf { it.isNotBlank() } ?: current.linkedAuditId,
            transformerKva = transformerKva?.takeIf { it > 0.0 } ?: current.transformerKva,
            linkedSubstationSummary = linkedSubstationSummary?.takeIf { it.isNotBlank() } ?: current.linkedSubstationSummary,
            consumerAccount = consumerAccount?.takeIf { it.isNotBlank() } ?: current.consumerAccount,
            substationName = substationName?.takeIf { it.isNotBlank() } ?: current.substationName,
            consumerCategory = consumerCategory?.takeIf { it.isNotBlank() } ?: current.consumerCategory,
            linkedAuditSummary = linkedAuditSummary?.takeIf { it.isNotBlank() } ?: current.linkedAuditSummary,
            utilityProvider = utilityProvider?.takeIf { it.isNotBlank() } ?: current.utilityProvider,
            updatedAtMs = System.currentTimeMillis()
        )
        upsertJob(context, updated)
        setActiveJob(context, updated.id)
        return updated
    }

    fun recommendTransformerKva(solarKwp: Double): Double {
        val std = listOf(50.0, 100.0, 150.0, 200.0, 250.0, 315.0, 500.0, 630.0, 800.0, 1000.0, 1250.0, 1600.0, 2000.0, 2500.0, 3150.0)
        val minKva = (solarKwp / 0.70).coerceAtLeast(50.0)
        return std.firstOrNull { it >= minKva } ?: std.last()
    }

    fun buildPrefillMap(job: ClientJobFolder): Map<String, String> {
        val city = job.siteLocation.substringBefore(",").trim().ifBlank { job.siteLocation }
        val plan = com.example.domain.reference.SolarEquipmentCatalog.recommendStringAndInverterForArray(
            targetKwp = job.systemKwp,
            panelWatts = job.panelWatts
        )
        val txKva = if (job.transformerKva > 0.0) job.transformerKva else recommendTransformerKva(job.systemKwp)
        val isThreePhase = plan.totalAcKw >= 8.0 || plan.inverter.phaseLabel.startsWith("3")
        val acV = if (isThreePhase) 400.0 else 230.0
        val totalAcCurrent = if (isThreePhase) {
            (plan.totalAcKw * 1000.0) / (kotlin.math.sqrt(3.0) * acV * 0.99)
        } else {
            (plan.totalAcKw * 1000.0) / (acV * 0.99)
        }
        return buildMap {
            put("jobId", job.id)
            put("jobCode", job.jobCode)
            put("clientName", job.clientName)
            put("siteLocation", job.siteLocation)
            put("city", city)
            put("arrayKw", fmt1(job.systemKwp))
            put("solarKwp", fmt1(job.systemKwp))
            put("kva", fmt0(txKva))
            put("shadeLossPct", fmt1(job.shadeLossPct))
            put("panelWatts", fmt0(job.panelWatts))
            put("ns", plan.nsPerString.toString())
            put("np", plan.stringsPerInverter.toString())
            put("npTotal", plan.totalStrings.toString())
            put("modVoc", fmt1(plan.panel.vocV))
            put("modVmp", fmt1(plan.panel.vmpV))
            put("modIsc", fmt1(plan.panel.iscA))
            put("modImp", fmt1(plan.panel.impA))
            put("modPmax", fmt0(plan.panel.pmaxW))
            put("voc", fmt1(plan.panel.vocV))
            put("isc", fmt1(plan.panel.iscA))
            put("betaVoc", fmt2(plan.panel.tempCoeffVocPctPerC))
            put("gammaPmp", fmt2(plan.panel.tempCoeffPmpPctPerC))
            put("invStart", fmt0(plan.inverter.startupV))
            put("invMin", fmt0(plan.inverter.mpptMinV))
            put("invMax", fmt0(plan.inverter.mpptMaxV))
            put("invAbsMax", fmt0(plan.inverter.maxDcInputV))
            put("invMaxI", fmt1(plan.inverter.maxInputCurrentPerMpptA))
            put("invKw", fmt1(plan.inverter.ratedAcKw))
            put("totalAcKw", fmt1(plan.totalAcKw))
            put("inverterCount", plan.inverterCount.toString())
            put("isThreePhase", isThreePhase.toString())
            put("voltageV", fmt0(acV))
            put("currentA", fmt1(totalAcCurrent))
            put("tab", "CABLE")
            put("panelModel", job.panelModel.ifBlank { "${plan.panel.brand} ${plan.panel.model}" })
            put("invModel", job.inverterModel.ifBlank { plan.inverterDisplayName })
            if (job.utilityProvider.isNotBlank()) put("utility", job.utilityProvider)
            if (job.contactEmail.isNotBlank()) put("contactEmail", job.contactEmail)
            if (job.consumerAccount.isNotBlank()) put("consumerAccount", job.consumerAccount)
            if (job.substationName.isNotBlank()) put("substationName", job.substationName)
            if (job.consumerCategory.isNotBlank()) put("consumerCategory", job.consumerCategory)
        }
    }

    fun formatJobSummary(job: ClientJobFolder): String {
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(job.updatedAtMs))
        return buildString {
            appendLine("CLIENT JOB DOSSIER [${job.jobCode}]")
            appendLine("Client: ${job.clientName}")
            appendLine("Site: ${job.siteLocation}  •  Utility: ${job.utilityProvider}")
            if (job.consumerAccount.isNotBlank() || job.substationName.isNotBlank()) {
                appendLine("Meter A/C: ${job.consumerAccount.ifBlank { "TBD" }}  •  Substation: ${job.substationName.ifBlank { "TBD" }}")
            }
            appendLine("Stage: ${job.status.label}  •  Updated: $dateStr")
            if (job.contactPerson.isNotBlank() || job.contactEmail.isNotBlank()) {
                appendLine("Contact: ${listOf(job.contactPerson, job.contactEmail).filter { it.isNotBlank() }.joinToString(" | ")}")
            }
            appendLine("PV Sizing: ${fmt2(job.systemKwp)} kWp (${fmt0(job.panelWatts)} Wp)  •  Shade Loss: ${fmt1(job.shadeLossPct)}%")
            if (job.panelModel.isNotBlank()) appendLine("Module: ${job.panelModel}")
            if (job.inverterModel.isNotBlank()) appendLine("Inverter: ${job.inverterModel}")
            if (job.transformerKva > 0.0) appendLine("Substation TX: ${fmt0(job.transformerKva)} kVA${if (job.linkedSubstationSummary.isNotBlank()) " (${job.linkedSubstationSummary})" else ""}")
            if (job.linkedAuditSummary.isNotBlank()) appendLine("Site Audit: ${job.linkedAuditSummary}")
            if (job.linkedRccLayoutName.isNotBlank()) appendLine("RCC Layout: ${job.linkedRccLayoutName}")
            if (job.notes.isNotBlank()) appendLine("Engineering Notes: ${job.notes}")
        }.trim()
    }

    fun shareJobEmailIntent(context: Context, job: ClientJobFolder): Result<Unit> = runCatching {
        val subject = "Solar Project Summary [${job.jobCode}] - ${job.clientName}"
        val body = formatJobSummary(job)
        val recipient = job.contactEmail.trim()
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(recipient)}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        }
        val pm = context.packageManager
        val chooser = if (emailIntent.resolveActivity(pm) != null) {
            Intent.createChooser(emailIntent, "Email Client Job Dossier")
        } else {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
            Intent.createChooser(fallback, "Share Client Job Dossier")
        }
        context.startActivity(chooser)
    }

    private fun writeAll(context: Context, list: List<ClientJobFolder>) {
        val arr = JSONArray()
        list.forEach { j ->
            arr.put(
                JSONObject().apply {
                    put("id", j.id)
                    put("jobCode", j.jobCode)
                    put("clientName", j.clientName)
                    put("siteLocation", j.siteLocation)
                    put("contactPerson", j.contactPerson)
                    put("contactEmail", j.contactEmail)
                    put("utilityProvider", j.utilityProvider)
                    put("systemKwp", j.systemKwp)
                    put("shadeLossPct", j.shadeLossPct)
                    put("panelWatts", j.panelWatts)
                    put("panelModel", j.panelModel)
                    put("inverterModel", j.inverterModel)
                    put("status", j.status.name)
                    put("notes", j.notes)
                    put("linkedRccLayoutName", j.linkedRccLayoutName)
                    put("linkedProposalId", j.linkedProposalId)
                    put("linkedAuditId", j.linkedAuditId)
                    put("transformerKva", j.transformerKva)
                    put("linkedSubstationSummary", j.linkedSubstationSummary)
                    put("consumerAccount", j.consumerAccount)
                    put("substationName", j.substationName)
                    put("consumerCategory", j.consumerCategory)
                    put("linkedAuditSummary", j.linkedAuditSummary)
                    put("updatedAtMs", j.updatedAtMs)
                }
            )
        }
        val target = jobsFile(context)
        val tmp = File(context.filesDir, "$JOBS_FILE.tmp")
        tmp.writeText(arr.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(arr.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun fmt0(v: Double): String = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
}
