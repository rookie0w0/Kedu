package com.rylan.kedu

import android.net.Uri
import java.io.File
import androidx.test.platform.app.InstrumentationRegistry
import com.rylan.kedu.ui.screens.importDocument
import com.rylan.kedu.ui.screens.readPage
import org.junit.Test
import org.junit.Assert.*

class PdfDeviceTest {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun twoPagePdf() {
        val file = File(ctx.cacheDir,"test.pdf")
        // Minimal two-page document. The first page is blue, the second red.
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        fun obj(body: String) {
            offsets.add(pdf.length)
            pdf.append("${offsets.size} 0 obj\n$body\nendobj\n")
        }
        obj("<< /Type /Catalog /Pages 2 0 R >>")
        obj("<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>")
        for (n in 5..6) obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 400] /Resources << >> /Contents $n 0 R >>")
        for (rgb in listOf("0 0 1", "1 0 0")) {
            val paint = "$rgb rg 0 0 300 400 re f\n"
            obj("<< /Length ${paint.length} >>\nstream\n${paint}endstream")
        }
        val xref = pdf.length
        pdf.append("xref\n0 7\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(it.toString().padStart(10,'0') + " 00000 n \n") }
        pdf.append("trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        file.writeText(pdf.toString())
        val data = importDocument(ctx, Uri.fromFile(file), true)
        val imported = File(ctx.filesDir,"pictures/" + data.substringBefore('\n'))
        try {
            val second = readPage(imported,1)
            assertEquals(2,second.count)
            assertEquals(2200,second.image.height)
            assertEquals(android.graphics.Color.RED,second.image.getPixel(500,500))
            second.image.recycle()
        } finally {
            imported.delete()
            file.delete()
        }
    }
}
