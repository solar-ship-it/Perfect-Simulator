package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.ClientJobFolder
import com.example.data.storage.ClientJobStatus
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingProfile
import com.example.data.storage.MarkupDiscipline
import com.example.data.storage.MarkupSeverity
import com.example.data.storage.ProjectMarkupItem
import com.example.data.storage.ProjectReviewSession
import com.example.data.storage.ReviewMarkupPdfExporter
import com.example.data.storage.ReviewSignOffStatus
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.registry.CircuitTemplates
import com.example.ui.screens.CalculatorsScreen
import com.example.ui.screens.ClientJobsHubPane
import com.example.ui.screens.CloudSyncMarkupPane
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.PerfectSimulatorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", shadows = [TestShadowPdfDocument::class])
class ClientJobsAndReviewMarkupTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clientJobStore_crudSyncPrefillAndSummaryWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val created = ClientJobFolder(
            id = "job_test_99",
            jobCode = "JOB-TEST-099",
            clientName = "Noor Pharma Rooftop",
            siteLocation = "Savar, Dhaka",
            contactEmail = "plant@noorpharma.example",
            utilityProvider = "BREB",
            systemKwp = 120.0,
            shadeLossPct = 4.2,
            panelWatts = 585.0,
            status = ClientJobStatus.DESIGN
        )
        ClientJobStore.upsertJob(context, created)
        ClientJobStore.setActiveJob(context, created.id)

        val synced = ClientJobStore.syncSizingToActiveJob(
            context = context,
            systemKwp = 135.4,
            shadeLossPct = 3.1,
            linkedRccLayoutName = "Savar Main Shed"
        )
        assertNotNull(synced)
        assertEquals(135.4, synced!!.systemKwp, 0.01)
        assertEquals(3.1, synced.shadeLossPct, 0.01)

        val prefill = ClientJobStore.buildPrefillMap(synced)
        assertEquals("Noor Pharma Rooftop", prefill["clientName"])
        assertEquals("135.4", prefill["arrayKw"])
        assertEquals("3.1", prefill["shadeLossPct"])

        val summary = ClientJobStore.formatJobSummary(synced)
        assertTrue(summary.contains("JOB-TEST-099"))
        assertTrue(summary.contains("Noor Pharma Rooftop"))
        assertTrue(summary.contains("135.40 kWp"))

        ClientJobStore.deleteJob(context, created.id)
    }

    @Test
    fun clientJobsHubPane_createsJobCopiesSummaryAndLaunchesPrefilledTool() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var launchedTarget: String? = null
        var launchedPrefill: Map<String, String> = emptyMap()

        composeRule.setContent {
            PerfectSimulatorTheme {
                ClientJobsHubPane(
                    onHandoffToLab = { target, prefill ->
                        launchedTarget = target
                        launchedPrefill = prefill
                    }
                )
            }
        }
        composeRule.onNodeWithTag("client_jobs_hub_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("active_client_job_card").assertIsDisplayed()

        composeRule.onNodeWithTag("job_create_btn").performClick()
        composeRule.onNodeWithTag("job_editor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("job_client_input").performScrollTo().performTextInput("Delta Apparel Ltd")
        composeRule.onNodeWithTag("job_save_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("job_status_banner").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("job_copy_summary_btn").performScrollTo().performClick()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(clip.contains("Delta Apparel Ltd"))

        composeRule.onNodeWithTag("job_launch_solar_roi_lab").performScrollTo().performClick()
        assertEquals("solar_roi_lab", launchedTarget)
        assertEquals("Delta Apparel Ltd", launchedPrefill["clientName"])
        assertTrue(!launchedPrefill["arrayKw"].isNullOrBlank())
        assertTrue(!launchedPrefill["shadeLossPct"].isNullOrBlank())
    }

    @Test
    fun homeAndSearch_launchClientJobsHub() {
        assertTrue(GlobalAppSearch.search("Client Job").any { it.payloadId == "client_jobs_hub" })
        var openedKey: String? = null
        composeRule.setContent {
            PerfectSimulatorTheme {
                HomeScreen(
                    activeProject = CircuitTemplates.solarBatterySystem(),
                    recentProjects = emptyList(),
                    onOpenToolKey = { openedKey = it },
                    onNewBlankProject = {},
                    onOpenDesigner = {},
                    onOpenTemplate = { _, _ -> },
                    onOpenProject = {},
                    onOpenTemplatesGallery = {},
                    onNavigateRoute = {}
                )
            }
        }
        composeRule.onNodeWithTag("home_nav_client_jobs").performScrollTo().performClick()
        assertEquals("calc:client_jobs_hub", openedKey)
    }

    @Test
    fun reviewMarkupPdfExporter_buildsSummaryAndGeneratesBrandedPdf() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val session = ProjectReviewSession(
            projectName = "Gazipur 250 kWp Textile PV",
            jobCode = "JOB-2026-014",
            revision = "Rev C",
            reviewerName = "Engr. Atikul Islam",
            recipientEmail = "client@textile.example",
            signOffStatus = ReviewSignOffStatus.APPROVED_WITH_COMMENTS
        )
        val items = listOf(
            ProjectMarkupItem(
                id = "t1",
                drawingRef = "SLD-01",
                discipline = MarkupDiscipline.PROTECTION,
                severity = MarkupSeverity.BLOCKER,
                comment = "Upgrade main ACB to 65 kA.",
                resolved = false
            ),
            ProjectMarkupItem(
                id = "t2",
                drawingRef = "RCC-02",
                discipline = MarkupDiscipline.SOLAR_PV,
                severity = MarkupSeverity.MINOR,
                comment = "Add walkway clearance around NW stairhead.",
                resolutionNote = "Updated row pitch to 2.55 m.",
                resolved = true
            )
        )
        ReviewMarkupPdfExporter.save(context, session, items)
        val reloaded = ReviewMarkupPdfExporter.load(context)
        assertEquals("Rev C", reloaded.session.revision)
        assertEquals(2, reloaded.items.size)

        val summary = ReviewMarkupPdfExporter.buildTextSummary(session, items)
        assertTrue(summary.contains("Gazipur 250 kWp Textile PV"))
        assertTrue(summary.contains("SLD-01"))
        assertTrue(summary.contains("Approved w/ Comments"))

        val pdf = ReviewMarkupPdfExporter.exportPdfToFile(
            context = context,
            session = session,
            items = items,
            branding = CompanyBrandingProfile(companyName = "Apex Solar EPC"),
            logoBitmap = null
        )
        assertTrue(pdf.exists() && pdf.length() > 0L)
    }

    @Test
    fun cloudSyncMarkupPane_logsResolvesCopiesAndExportsPdf() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            PerfectSimulatorTheme {
                CloudSyncMarkupPane()
            }
        }
        composeRule.onNodeWithTag("cloud_sync_markup_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("markup_signoff_approved_for_construction").performScrollTo().performClick()
        composeRule.onNodeWithTag("markup_add_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("markup_editor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cloud_markup_input").performScrollTo().performTextInput("Confirm SPD Type I+II surge clamping rating")
        composeRule.onNodeWithTag("markup_save_btn").performScrollTo().performClick()

        composeRule.onNodeWithTag("markup_copy_summary_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("markup_status_banner").performScrollTo().assertIsDisplayed()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip: ClipData? = cm.primaryClip
        assertTrue((clip?.getItemAt(0)?.text?.toString() ?: "").contains("Confirm SPD Type I+II"))

        composeRule.onNodeWithTag("markup_export_pdf_btn").performScrollTo().performClick()
    }

    @Test
    fun calculatorsScreen_opensClientJobsAndReviewLog() {
        composeRule.setContent {
            PerfectSimulatorTheme {
                CalculatorsScreen(initialToolId = "client_jobs_hub")
            }
        }
        composeRule.onNodeWithTag("client_jobs_hub_pane").assertIsDisplayed()
    }
}
