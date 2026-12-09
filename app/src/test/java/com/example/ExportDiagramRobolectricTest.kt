package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import com.example.data.storage.DiagramExportRenderer
import com.example.data.storage.DiagramExportStyle
import com.example.data.storage.ReportExporter
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.CircuitSimulationEngine
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationMode
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import java.io.OutputStream

@Implements(PdfDocument::class)
class TestShadowPdfDocument {
    @RealObject
    lateinit var realDoc: PdfDocument

    private var closed = false
    val finishedPages = mutableListOf<PdfDocument.PageInfo>()

    @Implementation
    fun __constructor__() {
        closed = false
    }

    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        val bmp = Bitmap.createBitmap(pageInfo.pageWidth.coerceAtLeast(1), pageInfo.pageHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val ctor = PdfDocument.Page::class.java.getDeclaredConstructor(Canvas::class.java, PdfDocument.PageInfo::class.java)
        ctor.isAccessible = true
        return ctor.newInstance(canvas, pageInfo)
    }

    @Implementation
    fun finishPage(page: PdfDocument.Page) {
        finishedPages.add(page.info)
    }

    @Implementation
    fun writeTo(out: OutputStream) {
        val header = "%PDF-1.4\n% Perfect Simulator Test PDF (${finishedPages.size} pages)\n%%EOF\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
    }

    @Implementation
    fun close() {
        closed = true
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [TestShadowPdfDocument::class])
class ExportDiagramRobolectricTest {

    @Test
    fun `png and multi-page pdf circuit exports generate valid files with full details`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val project = CircuitTemplates.bessContainerUtilitySystem()
        val simResult = CircuitSimulationEngine.simulate(
            project,
            SimulationConfig(mode = SimulationMode.TRANSIENT, durationSec = 0.04, timeStepSec = 0.0005)
        )
        assertTrue(simResult.converged)

        // 1. PNG exports in both Light Print & Dark Blueprint styles
        val pngLight = ReportExporter.exportSchematicPng(ctx, project, simResult, "main", DiagramExportStyle.PRINT_LIGHT)
        assertTrue("PNG light file should exist", pngLight.exists())
        val pngBytes = pngLight.readBytes()
        assertTrue("PNG file should contain full diagram (${pngBytes.size} bytes)", pngBytes.size > 5000)
        assertEquals(0x89.toByte(), pngBytes[0])
        assertEquals('P'.code.toByte(), pngBytes[1])
        assertEquals('N'.code.toByte(), pngBytes[2])
        assertEquals('G'.code.toByte(), pngBytes[3])

        val pngDark = ReportExporter.exportSchematicPng(ctx, project, simResult, "main", DiagramExportStyle.BLUEPRINT_DARK)
        assertTrue(pngDark.exists() && pngDark.length() > 5000)

        // 2. Direct PDF-sized landscape canvas render check
        val pdfPreviewBmp = Bitmap.createBitmap(842, 595, Bitmap.Config.ARGB_8888)
        DiagramExportRenderer.drawSchematicSheet(
            canvas = Canvas(pdfPreviewBmp),
            project = project,
            sheetId = "main",
            result = simResult,
            bounds = RectF(0f, 0f, 842f, 595f),
            exportStyle = DiagramExportStyle.PRINT_LIGHT,
            includeTitleBlock = true
        )
        pdfPreviewBmp.recycle()

        // 3. Full multi-page PDF generation & device save helpers
        val pdfFile = ReportExporter.exportPdfReport(ctx, project, simResult, DiagramExportStyle.PRINT_LIGHT)
        assertTrue("PDF file should exist", pdfFile.exists())
        val pdfBytes = pdfFile.readBytes()
        assertEquals("%PDF-", String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII))

        val savedPng = ReportExporter.savePngToDevice(ctx, project, simResult)
        assertTrue(savedPng.fileName.endsWith(".png"))
        assertTrue(savedPng.displayLocation.contains("PerfectSimulator"))

        val savedPdf = ReportExporter.savePdfToDevice(ctx, project, simResult)
        assertTrue(savedPdf.fileName.endsWith(".pdf"))
        assertTrue(savedPdf.displayLocation.contains("PerfectSimulator"))

        // 4. Verify BBT schematic renders cleanly to PNG export
        val bbtProj = CircuitTemplates.bbtFactoryDistribution()
        val bbtSim = CircuitSimulationEngine.simulate(bbtProj, SimulationConfig(mode = SimulationMode.TRANSIENT))
        val bbtPng = ReportExporter.exportSchematicPng(ctx, bbtProj, bbtSim, "main", DiagramExportStyle.PRINT_LIGHT)
        assertTrue(bbtPng.exists() && bbtPng.length() > 5000)

        // 5. Verify hardened manifest & AppSecurityVerifier posture
        val secReport = com.example.data.security.AppSecurityVerifier.inspect(ctx)
        assertTrue("Zero permissions should be requested", secReport.zeroDangerousPermissions)
        assertTrue("Auto-backup extraction should be disabled", secReport.backupDisabled)
        assertEquals(5, secReport.checks.size)
    }
}
