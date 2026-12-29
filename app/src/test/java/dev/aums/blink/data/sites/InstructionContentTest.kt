package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstructionContentTest {

    @Test
    fun `plain instructions without links stay a single text segment`() {
        val text = "Read chapters 1-3 and submit the PDF."
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `empty instructions produce no segments`() {
        assertEquals(emptyList<InstructionSegment>(), InstructionContent.segments(""))
    }

    @Test
    fun `anchored link label becomes a clickable link with its destination`() {
        val links = listOf(InstructionLink("Questions here", "https://forms.gle/AbC123"))
        assertEquals(
            listOf(InstructionSegment.WebLink("Questions here", "https://forms.gle/AbC123")),
            InstructionContent.segments("Questions here", links),
        )
    }

    @Test
    fun `anchored link inside a sentence keeps surrounding text`() {
        val links = listOf(
            InstructionLink("Questions here", "https://docs.google.com/document/d/abc/edit"),
        )
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Read the lab handout. "),
                InstructionSegment.WebLink(
                    "Questions here",
                    "https://docs.google.com/document/d/abc/edit",
                ),
                InstructionSegment.PlainText(" before you start."),
            ),
            InstructionContent.segments(
                "Read the lab handout. Questions here before you start.",
                links,
            ),
        )
    }

    @Test
    fun `repeated anchored labels map to their own destinations in order`() {
        val links = listOf(
            InstructionLink("open this", "https://example.com/one"),
            InstructionLink("open this", "https://example.com/two"),
        )
        val segments = InstructionContent.segments(
            "First open this, then open this again.",
            links,
        )
        assertEquals(
            listOf(
                InstructionSegment.PlainText("First "),
                InstructionSegment.WebLink("open this", "https://example.com/one"),
                InstructionSegment.PlainText(", then "),
                InstructionSegment.WebLink("open this", "https://example.com/two"),
                InstructionSegment.PlainText(" again."),
            ),
            segments,
        )
    }

    @Test
    fun `anchored link whose label is a url is not duplicated by bare url detection`() {
        val links = listOf(InstructionLink("https://forms.gle/AbC123", "https://forms.gle/AbC123"))
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Open "),
                InstructionSegment.WebLink("https://forms.gle/AbC123", "https://forms.gle/AbC123"),
                InstructionSegment.PlainText(" now."),
            ),
            InstructionContent.segments("Open https://forms.gle/AbC123 now.", links),
        )
    }

    @Test
    fun `anchored label not present in the text is ignored and bare urls still work`() {
        val links = listOf(InstructionLink("Missing label", "https://example.com/hidden"))
        assertEquals(
            listOf(
                InstructionSegment.PlainText("See "),
                InstructionSegment.WebLink("https://example.com/visible", "https://example.com/visible"),
            ),
            InstructionContent.segments("See https://example.com/visible", links),
        )
    }

    @Test
    fun `anchored links with non-http urls stay plain text`() {
        val links = listOf(InstructionLink("Bad", "javascript:alert(1)"))
        assertEquals(
            listOf(InstructionSegment.PlainText("Bad")),
            InstructionContent.segments("Bad", links),
        )
    }

    @Test
    fun `detects an https link in a sentence and leaves trailing punctuation as text`() {
        val text = "Submit your form at https://forms.gle/AbC123, and upload the PDF."
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Submit your form at "),
                InstructionSegment.WebLink(
                    text = "https://forms.gle/AbC123",
                    url = "https://forms.gle/AbC123",
                ),
                InstructionSegment.PlainText(", and upload the PDF."),
            ),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `detects http and www links and normalises www to https`() {
        val text = "Old: http://example.com/a?b=1&c=2 and www.example.org/help."
        assertEquals(
            listOf(
                InstructionSegment.PlainText("Old: "),
                InstructionSegment.WebLink(
                    text = "http://example.com/a?b=1&c=2",
                    url = "http://example.com/a?b=1&c=2",
                ),
                InstructionSegment.PlainText(" and "),
                InstructionSegment.WebLink(
                    text = "www.example.org/help",
                    url = "https://www.example.org/help",
                ),
                InstructionSegment.PlainText("."),
            ),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `keeps balanced parentheses in the link and drops unmatched closing brackets`() {
        val text = "(see https://en.wikipedia.org/wiki/Python_(programming_language)) " +
            "and [https://example.com/docs]"
        assertEquals(
            listOf(
                InstructionSegment.PlainText("(see "),
                InstructionSegment.WebLink(
                    text = "https://en.wikipedia.org/wiki/Python_(programming_language)",
                    url = "https://en.wikipedia.org/wiki/Python_(programming_language)",
                ),
                InstructionSegment.PlainText(") and ["),
                InstructionSegment.WebLink(
                    text = "https://example.com/docs",
                    url = "https://example.com/docs",
                ),
                InstructionSegment.PlainText("]"),
            ),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `detects multiple links without losing any original characters`() {
        val text = "A https://one.example.com/x, B www.two.example.com/y?z=1. " +
            "C https://three.example.com"
        val segments = InstructionContent.segments(text)
        val rebuilt = segments.joinToString(separator = "") { segment ->
            when (segment) {
                is InstructionSegment.PlainText -> segment.text
                is InstructionSegment.WebLink -> segment.text
            }
        }
        assertEquals(text, rebuilt)
        assertEquals(
            listOf(
                "https://one.example.com/x",
                "https://www.two.example.com/y?z=1",
                "https://three.example.com",
            ),
            segments.filterIsInstance<InstructionSegment.WebLink>().map { it.url },
        )
    }

    @Test
    fun `unsafe or unsupported schemes stay plain text`() {
        val text = "javascript:alert(1) mailto:student@example.com ftp://files.example.com/data"
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `malformed or hostless urls stay plain text`() {
        val text = "Not a link: https:// or https://localhost/path or www."
        assertEquals(
            listOf(InstructionSegment.PlainText(text)),
            InstructionContent.segments(text),
        )
    }

    @Test
    fun `does not linkify a url glued to a preceding word or an email`() {
        val text = "abchttps://example.com and user@www.example.com"
        val segments = InstructionContent.segments(text)
        assertTrue(segments.none { it is InstructionSegment.WebLink })
        assertEquals(listOf(InstructionSegment.PlainText(text)), segments)
    }

    @Test
    fun `portal content urls are recognised only on the https aums host`() {
        assertTrue(
            InstructionContent.isPortalContentUrl(
                "https://aumsam.amrita.edu/access/content/attachment/65024/Assignments/q1/Questions.pdf",
            ),
        )
        assertFalse(
            InstructionContent.isPortalContentUrl(
                "http://aumsam.amrita.edu/access/content/attachment/65024/q1/Questions.pdf",
            ),
        )
        assertFalse(
            InstructionContent.isPortalContentUrl("https://forms.gle/AbC123"),
        )
        assertFalse(
            InstructionContent.isPortalContentUrl("https://aumsam.amrita.edu/portal/site/65024"),
        )
    }
}
