package dev.aums.blink.data.sites

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficeToPdfConverterTest {

    @Test
    fun canConvertRecognizesDocxAndPptx() {
        assertTrue(OfficeToPdfConverter.canConvert("notes.docx", null))
        assertTrue(OfficeToPdfConverter.canConvert("DECK.PPTX", null))
        assertTrue(
            OfficeToPdfConverter.canConvert(
                "document",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            ),
        )
        assertTrue(
            OfficeToPdfConverter.canConvert(
                "slides",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            ),
        )
        assertFalse(OfficeToPdfConverter.canConvert("report.pdf", "application/pdf"))
        assertFalse(OfficeToPdfConverter.canConvert("sheet.xlsx", null))
    }

    @Test
    fun pdfNameReplacesOfficeExtension() {
        assertEquals("notes.pdf", OfficeToPdfConverter.pdfName("notes.docx"))
        assertEquals("slides.pdf", OfficeToPdfConverter.pdfName("slides.pptx"))
        assertEquals("My report.pdf", OfficeToPdfConverter.pdfName("My report.DOCX"))
        assertEquals("document.pdf", OfficeToPdfConverter.pdfName(""))
    }

    @Test
    fun extractDocxReadsParagraphRunsTabsBreaksAndSkipsDeletedText() {
        val bytes = zip(
            "word/document.xml" to """
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p><w:pPr><w:tabs><w:tab w:val="left" w:pos="720"/></w:tabs></w:pPr><w:r><w:t>Hello</w:t></w:r><w:r><w:tab/><w:t>world</w:t></w:r></w:p>
                    <w:p><w:r><w:t>Line</w:t><w:br/><w:t>two</w:t></w:r></w:p>
                    <w:p><w:r><w:delText>gone</w:delText></w:r><w:del><w:r><w:t>deleted</w:t></w:r></w:del><w:r><w:t>Kept</w:t></w:r></w:p>
                    <w:p/>
                  </w:body>
                </w:document>
            """.trimIndent(),
        )
        assertEquals(
            listOf("Hello    world", "Line\ntwo", "Kept", ""),
            OfficeDocumentText.extractDocx(bytes),
        )
    }

    @Test
    fun extractPptxOrdersSlidesNumericallyAndReadsParagraphs() {
        val bytes = zip(
            "ppt/slides/slide10.xml" to slideXml("Tenth"),
            "ppt/slides/slide2.xml" to slideXml("Second", "Second body"),
            "ppt/slides/slide1.xml" to slideXml("First", "First body"),
            "ppt/slides/_rels/slide1.xml.rels" to "<Relationships/>",
        )
        assertEquals(
            listOf(
                listOf("First", "First body"),
                listOf("Second", "Second body"),
                listOf("Tenth"),
            ),
            OfficeDocumentText.extractPptx(bytes),
        )
    }


    @Test
    fun extractorRejectsXmlDoctypeAndEntityDeclarations() {
        val doctype = zip(
            "word/document.xml" to """
                <!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body><w:p><w:r><w:t>&xxe;</w:t></w:r></w:p></w:body>
                </w:document>
            """.trimIndent(),
        )
        val failed = runCatching { OfficeDocumentText.extractDocx(doctype) }.isFailure
        assertTrue("DOCTYPE/ENTITY XML must be rejected", failed)
    }

    private fun slideXml(vararg paragraphs: String): String = buildString {
        append(
            """<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"><p:cSld><p:spTree>""",
        )
        paragraphs.forEach { text ->
            append("<a:p><a:r><a:t>")
            append(text)
            append("</a:t></a:r></a:p>")
        }
        append("</p:spTree></p:cSld></p:sld>")
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
