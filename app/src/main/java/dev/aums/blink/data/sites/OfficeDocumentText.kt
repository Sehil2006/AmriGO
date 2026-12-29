package dev.aums.blink.data.sites

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Extracts readable text from OOXML (DOCX/PPTX) packages without any external
 * office library. The text is later laid out into a PDF by [OfficeToPdfConverter].
 */
internal object OfficeDocumentText {

    private const val WORD_NS =
        "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val DRAWING_NS =
        "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val MAX_XML_BYTES = 32 * 1024 * 1024
    private const val MAX_TOTAL_XML_BYTES = 64 * 1024 * 1024
    private val SLIDE_NAME = Regex("""^ppt/slides/slide(\d+)\.xml$""")
    private val FORBIDDEN_XML_DECLARATION = Regex("""<!\s*(DOCTYPE|ENTITY)\b""", RegexOption.IGNORE_CASE)

    fun extractDocx(bytes: ByteArray): List<String> {
        val entries = readZipEntries(bytes) { name -> name == "word/document.xml" }
        val xml = entries["word/document.xml"]
            ?: throw IllegalArgumentException("This Word file has no document body.")
        val document = parseXml(xml)
        val paragraphs = document.getElementsByTagNameNS(WORD_NS, "p")
        val result = ArrayList<String>(paragraphs.length)
        for (index in 0 until paragraphs.length) {
            val element = paragraphs.item(index) as? Element ?: continue
            result += collectParagraph(
                element = element,
                namespace = WORD_NS,
                textTag = "t",
                allowTabs = true,
                skipTag = "del",
            )
        }
        return result
    }

    fun extractPptx(bytes: ByteArray): List<List<String>> {
        val entries = readZipEntries(bytes) { name -> SLIDE_NAME.matches(name) }
        val slides = entries.entries
            .mapNotNull { (name, xml) ->
                val number = SLIDE_NAME.matchEntire(name)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                    ?: return@mapNotNull null
                number to xml
            }
            .sortedBy { (number, _) -> number }
        return slides.map { (_, xml) ->
            val document = parseXml(xml)
            val paragraphs = document.getElementsByTagNameNS(DRAWING_NS, "p")
            val lines = ArrayList<String>(paragraphs.length)
            for (index in 0 until paragraphs.length) {
                val element = paragraphs.item(index) as? Element ?: continue
                val text = collectParagraph(
                    element = element,
                    namespace = DRAWING_NS,
                    textTag = "t",
                    allowTabs = false,
                    skipTag = null,
                )
                if (text.isNotBlank()) lines += text
            }
            lines
        }
    }

    private fun collectParagraph(
        element: Element,
        namespace: String,
        textTag: String,
        allowTabs: Boolean,
        skipTag: String?,
    ): String {
        val out = StringBuilder()
        fun walk(node: Node) {
            if (node is Element) {
                val elementNamespace = node.namespaceURI
                val localName = node.localName ?: node.nodeName.substringAfter(':')
                if (elementNamespace == namespace) {
                    when {
                        localName == skipTag -> return
                        allowTabs && (localName == "pPr" || localName == "rPr") -> return
                        localName == textTag -> {
                            out.append(node.textContent.orEmpty())
                            return
                        }
                        allowTabs && localName == "tab" -> {
                            out.append("    ")
                            return
                        }
                        localName == "br" || localName == "cr" -> {
                            out.append('\n')
                            return
                        }
                    }
                }
            }
            var child = node.firstChild
            while (child != null) {
                walk(child)
                child = child.nextSibling
            }
        }
        walk(element)
        return out.toString().trimEnd()
    }

    private fun readZipEntries(
        bytes: ByteArray,
        include: (String) -> Boolean,
    ): Map<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        var extractedTotal = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && include(entry.name)) {
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var entryTotal = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        entryTotal += read
                        extractedTotal += read
                        if (entryTotal > MAX_XML_BYTES || extractedTotal > MAX_TOTAL_XML_BYTES) {
                            throw IllegalArgumentException("This document is too large to convert.")
                        }
                        out.write(buffer, 0, read)
                    }
                    result[entry.name] = out.toByteArray()
                }
                zip.closeEntry()
            }
        }
        return result
    }

    private fun parseXml(bytes: ByteArray): Document {
        // Reject DOCTYPE/ENTITY declarations outright before handing the XML to
        // the platform parser, even if a vendor build ignores a SAX feature flag.
        if (FORBIDDEN_XML_DECLARATION.containsMatchIn(
                String(bytes, Charsets.UTF_8),
            )
        ) {
            throw IllegalArgumentException("This document contains unsupported XML declarations.")
        }
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isExpandEntityReferences = false
        runCatching { factory.isXIncludeAware = false }
        runCatching { factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching {
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        runCatching {
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false)
        }
        runCatching {
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        }
        runCatching {
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }
}
