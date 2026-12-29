package dev.aums.blink.data.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SitesParserTest {

    private val base = "https://aumsam.amrita.edu"

    @Test
    fun `parseSites groups by term and skips Home and OTHER`() {
        val html = """
            <div class="fav-sites-term">
              <h3 class="favorites-term-header">2026-2027 Odd Semester</h3>
              <ul class="favoriteSiteList">
                <li class="fav-sites-entry my-workspace">
                  <div class="fav-title"><a href="/portal/site/~73352AM.SC.U4AIE26122" title="Home">Home</a></div>
                </li>
                <li class="fav-sites-entry">
                  <div class="fav-title"><a href="/portal/site/65835" title="B.Tech..2026.R.AIE.2.26AIE111">B.Tech..2026.R.AIE.2.26AIE111</a></div>
                </li>
                <li class="fav-sites-entry">
                  <div class="fav-title"><a href="/portal/site/65197" title="Institutional Survey">Survey</a></div>
                </li>
              </ul>
            </div>
            <div class="fav-sites-term">
              <h3 class="favorites-term-header">2026-2027 Even Semester</h3>
              <ul class="favoriteSiteList">
                <li class="fav-sites-entry">
                  <div class="fav-title"><a href="$base/portal/site/65024" title="B.Tech..2026.R.AIE.4.26AIE215">B.Tech..2026.R.AIE.4.26AIE215</a></div>
                </li>
              </ul>
            </div>
            <div class="fav-sites-term">
              <h3 class="favorites-term-header">OTHER</h3>
              <ul class="favoriteSiteList">
                <li class="fav-sites-entry">
                  <div class="fav-title"><a href="/portal/site/99999" title="Other Site">Other</a></div>
                </li>
              </ul>
            </div>
        """.trimIndent()

        val terms = SitesParser.parseSites(html)
        assertNotNull(terms)
        terms!!
        assertEquals(listOf("2026-2027 Even Semester", "2026-2027 Odd Semester"), terms.map { it.title })

        val even = terms[0].sites
        assertEquals("65024", even.single().id)
        assertEquals("26AIE215", even.single().courseCode)

        val odd = terms[1].sites
        assertEquals(listOf("65835", "65197"), odd.map { it.id })
        assertEquals("B.Tech..2026.R.AIE.2.26AIE111", odd[0].title)
        assertEquals("26AIE111", odd[0].courseCode)
        assertEquals("26AIE111", odd[0].displayTitle)
        assertEquals("2026-2027 Odd Semester", odd[0].termTitle)
        assertNull(odd[1].courseCode)
        assertEquals("Institutional Survey", odd[1].displayTitle)
    }

    @Test
    fun `SiteTermOrder puts newer years first and even before odd`() {
        val ordered = SiteTermOrder.order(
            listOf(
                SiteTerm("2025-2026 Even Semester", emptyList()),
                SiteTerm("2026-2027 Odd Semester", emptyList()),
                SiteTerm("2025-2026 Odd Semester", emptyList()),
                SiteTerm("2026-2027 Summer Semester", emptyList()),
                SiteTerm("2026-2027 Even Semester", emptyList()),
                SiteTerm("Unsynced Term", emptyList()),
            ),
        )
        assertEquals(
            listOf(
                "2026-2027 Summer Semester",
                "2026-2027 Even Semester",
                "2026-2027 Odd Semester",
                "2025-2026 Even Semester",
                "2025-2026 Odd Semester",
                "Unsynced Term",
            ),
            ordered.map { it.title },
        )
    }

    @Test
    fun `parseSites returns null when portal markup is missing`() {
        assertNull(SitesParser.parseSites("<html><body><div class=\"other\">x</div></body></html>"))
    }

    @Test
    fun `parseTools finds Resources and Assignments by exact label`() {
        val html = """
            <nav id="toolMenu">
              <ul>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65024/tool/res-uuid">Resources</a></li>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65024/tool/asn-uuid">Assignments</a></li>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65024/tool/forum-uuid">Resources discussions</a></li>
              </ul>
            </nav>
        """.trimIndent()

        val tools = SitesParser.parseTools(html, "$base/portal/site/65024")
        assertNotNull(tools)
        assertEquals("$base/portal/site/65024/tool/res-uuid", tools!!.resourcesUrl)
        assertEquals("$base/portal/site/65024/tool/asn-uuid", tools.assignmentsUrl)

        val partial = SitesParser.parseTools(
            """<div id="toolMenu"><a href="/portal/site/1/tool/a">Resources</a></div>""",
            "$base/portal/site/1",
        )
        assertEquals("$base/portal/site/1/tool/a", partial!!.resourcesUrl)
        assertNull(partial.assignmentsUrl)
        assertNull(SitesParser.parseTools("<html><body></body></html>", base))
    }

    @Test
    fun `parseTools recovers the current tool omitted from the menu`() {
        val html = """
            <nav id="toolMenu">
              <ul>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65835/tool/home">Home</a></li>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65835/tool/res">Resources</a></li>
              </ul>
              <script>
                var menuMessage = {
                  pageTitle: "Assignments",
                  pageLink: "https://aumsam.amrita.edu/portal/site/65835/tool/asn",
                  iconMenuClass: "icon-sakai--sakai-assignment-grades"
                }
              </script>
            </nav>
        """.trimIndent()

        val tools = SitesParser.parseTools(html, "$base/portal/site/65835/tool/asn")
        assertNotNull(tools)
        assertEquals("$base/portal/site/65835/tool/res", tools!!.resourcesUrl)
        assertEquals("$base/portal/site/65835/tool/asn", tools.assignmentsUrl)
    }

    @Test
    fun `parseTools recovers a current Resources tool from the menu script`() {
        val html = """
            <nav id="toolMenu">
              <ul>
                <li><a class="Mrphs-toolsNav__menuitem--link" href="/portal/site/65024/tool/asn">Assignments</a></li>
              </ul>
              <script>
                var menuMessage = { pageTitle: "Resources", pageLink: "/portal/site/65024/tool/res" }
              </script>
            </nav>
        """.trimIndent()

        val tools = SitesParser.parseTools(html, "$base/portal/site/65024/tool/res")
        assertNotNull(tools)
        assertEquals("$base/portal/site/65024/tool/res", tools!!.resourcesUrl)
        assertEquals("$base/portal/site/65024/tool/asn", tools.assignmentsUrl)
    }

    @Test
    fun `assignment list URL resets the Sakai tool view`() {
        val url = SitesEndpoints.assignmentListUrl(
            "$base/portal/site/65835/tool/asn?panel=Main",
        )
        assertEquals(
            "$base/portal/site/65835/tool/asn?panel=Main&sakai_action=doView_student",
            url,
        )
        assertNull(SitesEndpoints.assignmentListUrl("not a url"))
    }

    @Test
    fun `parseResourceDirectory lists only direct children and detects folders`() {
        val html = """
            <div class="directoryIndex">
              <h3>Course Resources</h3>
              <p id="toggle"><a id="toggler" href="#">Hide</a></p>
              <ul>
                <li style="display:none"> </li>
                <li class="file"><a href="Lab2.png"><span class="faicon"></span>Lab2.png</a></li>
                <li class="folder">
                  <a class="folder" href="Week%201/">Week 1</a>
                  <ul>
                    <li class="file"><a href="Week%201/notes.pdf">notes.pdf</a></li>
                  </ul>
                </li>
                <li class="tree-item" data-url="/access/content/group/65024/Assets/">
                  <a href="#">Assets</a>
                </li>
              </ul>
            </div>
        """.trimIndent()

        val root = SitesParser.parseResourceDirectory(
            html = html,
            baseUrl = "$base/access/content/group/65024/",
            path = "",
            fetchedAt = 123L,
        )
        assertNotNull(root)
        root!!
        assertEquals("", root.path)
        assertEquals("$base/access/content/group/65024/", root.url)
        assertEquals(123L, root.fetchedAt)
        assertEquals(listOf("Lab2.png", "Week 1", "Assets"), root.entries.map { it.name })

        val file = root.entries[0]
        assertEquals("$base/access/content/group/65024/Lab2.png", file.url)
        assertEquals("Lab2.png", file.relativePath)
        assertFalse(file.isFolder)

        val folder = root.entries[1]
        assertEquals("$base/access/content/group/65024/Week%201/", folder.url)
        assertEquals("Week 1", folder.relativePath)
        assertTrue(folder.isFolder)

        val lazyFolder = root.entries[2]
        assertEquals("$base/access/content/group/65024/Assets/", lazyFolder.url)
        assertEquals("Assets", lazyFolder.relativePath)
        assertTrue(lazyFolder.isFolder)

        val nested = SitesParser.parseResourceDirectory(
            html = """
                <div class="directoryIndex">
                  <ul><li class="file"><a href="notes.pdf">notes.pdf</a></li></ul>
                </div>
            """.trimIndent(),
            baseUrl = "$base/access/content/group/65024/Week%201/",
            path = "Week 1",
        )!!
        assertEquals("Week 1", nested.path)
        assertEquals("notes.pdf", nested.entries.single().name)
        assertEquals("Week 1/notes.pdf", nested.entries.single().relativePath)
        assertFalse(nested.entries.single().isFolder)
    }

    @Test
    fun `parseResourceDirectory drops cleartext links`() {
        val html = """
            <div class="directoryIndex">
              <ul>
                <li class="file"><a href="http://aumsam.amrita.edu/access/content/group/65024/secret.pdf">secret.pdf</a></li>
                <li class="file"><a href="https://aumsam.amrita.edu/access/content/group/65024/ok.pdf">ok.pdf</a></li>
              </ul>
            </div>
        """.trimIndent()
        val root = SitesParser.parseResourceDirectory(
            html = html,
            baseUrl = "$base/access/content/group/65024/",
        )!!
        assertEquals(listOf("ok.pdf"), root.entries.map { it.name })
        assertTrue(root.entries.all { it.url.startsWith("https://") })
    }

    @Test
    fun `parseResourceDirectory returns empty entries for empty folder`() {
        val empty = SitesParser.parseResourceDirectory(
            html = """
                <div class="directoryIndex">
                  <h3>Course Resources</h3>
                  <ul><li style="display:none"></li></ul>
                </div>
            """.trimIndent(),
            baseUrl = "$base/access/content/group/65024/",
        )
        assertNotNull(empty)
        assertTrue(empty!!.entries.isEmpty())

        val invalid = SitesParser.parseResourceDirectory(
            html = "<html><body>Not a directory</body></html>",
            baseUrl = "$base/access/content/group/65024/",
        )
        assertNull(invalid)
    }

    @Test
    fun `parseAssignments reads table rows with title link and metadata`() {
        val html = """
            <div class="portletBody">
              <table class="table table-hover table-striped table-bordered">
                <thead>
                  <tr><th>Attachments</th><th>Assignment Title</th><th>Status</th><th>Open Date</th><th>Due Date</th></tr>
                </thead>
                <tbody>
                  <tr>
                    <td><a href="$base/access/content/attachment/65024/x/file.pdf">file.pdf</a></td>
                    <td><a href="/portal/site/65024/tool/asn-uuid?assignmentReference=/assignment/a/65024/abc&amp;sakai_action=doView_submission">Lab 4</a></td>
                    <td>Draft - In progress</td>
                    <td>1 Dec 2026 10:00 AM</td>
                    <td>21 Dec 2026 10:50 PM</td>
                  </tr>
                  <tr>
                    <td></td>
                    <td><a href="/portal/site/65024/tool/asn-uuid?assignmentReference=/assignment/a/65024/def&amp;sakai_action=doView_submission">Lab 3</a></td>
                    <td>Submitted</td>
                    <td>24 Nov 2026 9:00 AM</td>
                    <td>14 Dec 2026 6:00 PM</td>
                  </tr>
                </tbody>
              </table>
            </div>
        """.trimIndent()

        val assignments = SitesParser.parseAssignments(html, "$base/portal/site/65024/tool/asn-uuid")
        assertNotNull(assignments)
        assignments!!
        assertEquals(2, assignments.size)
        assertEquals("Lab 4", assignments[0].title)
        assertEquals("Draft - In progress", assignments[0].status)
        assertEquals("1 Dec 2026 10:00 AM", assignments[0].openDate)
        assertEquals("21 Dec 2026 10:50 PM", assignments[0].dueDate)
        assertEquals(
            "$base/portal/site/65024/tool/asn-uuid?assignmentReference=/assignment/a/65024/abc&sakai_action=doView_submission",
            assignments[0].detailUrl,
        )
        assertTrue(assignments[0].isDraft)
        assertFalse(assignments[0].isSubmitted)
        assertTrue(assignments[1].isSubmitted)
    }

    @Test
    fun `parseAssignments returns empty list for the portal empty state`() {
        val html = """
            <div class="portletBody">
              <div class="sak-banner-info">There are currently no assignments at this location.</div>
            </div>
        """.trimIndent()
        val assignments = SitesParser.parseAssignments(html, "$base/portal/site/65024/tool/asn-uuid")
        assertEquals(emptyList<AssignmentSummary>(), assignments)
    }

    @Test
    fun `parseAssignments returns null when no assignment table or empty state exists`() {
        assertNull(
            SitesParser.parseAssignments(
                "<html><body><div class=\"portletBody\"><p>Changed page</p></div></body></html>",
                base,
            ),
        )
    }

    @Test
    fun `parseAssignmentDetail reads draft summary, instructions, attachments and form`() {
        val html = """
            <div class="portletBody">
              <h3>Lab 4 <span class="highlight"> - Draft - In progress</span></h3>
              <p class="instruction">Complete the form, then choose the appropriate button at the bottom.</p>
              <div class="itemSummary">
                <div class="row"><div class="col"><div class="itemSummaryHeader">Title</div></div><div class="col"><div class="itemSummaryValue">Lab 4</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Due</div></div><div class="col"><div class="itemSummaryValue">21 Dec 2026 10:50 PM</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Number of resubmissions allowed</div></div><div class="col"><div class="itemSummaryValue">1</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Accept Resubmission Until</div></div><div class="col"><div class="itemSummaryValue">28 Dec 2026 10:50 PM</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Status</div></div><div class="col"><div class="itemSummaryValue">Draft - In progress</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Grade Scale</div></div><div class="col"><div class="itemSummaryValue">Letter</div></div></div>
              </div>
              <div class="sak-banner-warn">Don't forget to save or submit!</div>
              <div class="sak-banner-error">Error removing image</div>
              <div class="sak-banner-error">Error uploading image</div>
              <h4>Instructions</h4>
              <h4>Additional resources for assignment</h4>
              <ul class="attachList">
                <li><a href="$base/access/content/attachment/65024/Assignments/u1/Brief.pdf">Brief.pdf</a><span class="textPanelFooter">(34 KB)</span></li>
              </ul>
              <h4>Assignment Text</h4>
              <p class="instruction">Write your report and upload the PDF.</p>
              <hr/>
              <h3>Submission</h3>
              <form name="addSubmissionForm" id="addSubmissionForm" action="$base/portal/site/65024/tool/asn-uuid?panel=Main" method="post" enctype="multipart/form-data">
                <div id="attachmentspanel">
                  <table class="attachList">
                    <tr>
                      <td><a href="$base/access/content/attachment/65024/Assignments/u2/Draft.docx">Draft.docx</a></td>
                      <td><span class="textPanelFooter">(12 KB)</span></td>
                      <td><a href="javascript:void(0)" onclick="SPNR.insertSpinnerAfter( this, null, null ); ASN.doStudentViewSubmissionAction( 'addSubmissionForm', 'removeAttachment', 'attach-42', 'attachmentspanel' ); return false;">Remove</a></td>
                    </tr>
                  </table>
                </div>
                <input type="hidden" name="eventSubmit_doRead_add_submission_form" value="x" />
                <input type="hidden" name="option" id="option" value="cancel" />
                <input type="hidden" name="currentAttachment" value="" />
                <input type="hidden" name="assignmentId" value="${'$'}assignmentReference" />
                <input type="hidden" name="submissionFileCount" value="1" />
                <input type="hidden" name="sakai_csrf_token" value="csrf-token" />
                <input type="file" name="upload" />
                <textarea name="Assignment.view_submission_text">My draft text</textarea>
                <input type="submit" name="save" value="Save Draft" />
                <input type="submit" name="confirm" value="Submit" />
              </form>
            </div>
        """.trimIndent()

        val detail = SitesParser.parseAssignmentDetail(
            html = html,
            baseUrl = "$base/portal/site/65024/tool/asn-uuid?panel=Main",
            sourceUrl = "$base/portal/site/65024/tool/asn-uuid?assignmentReference=/assignment/a/65024/abc&sakai_action=doView_submission",
        )
        assertNotNull(detail)
        detail!!
        assertEquals("Lab 4", detail.title)
        assertEquals("Draft - In progress", detail.status)
        assertEquals("21 Dec 2026 10:50 PM", detail.dueDate)
        assertEquals("1", detail.resubmissionsAllowed)
        assertEquals("28 Dec 2026 10:50 PM", detail.acceptResubmissionUntil)
        assertEquals("Letter", detail.gradeScale)
        assertNull(detail.submittedDate)
        assertNull(detail.submittedBy)
        assertEquals("Write your report and upload the PDF.", detail.instructions)

        assertEquals(1, detail.additionalResources.size)
        assertEquals("Brief.pdf", detail.additionalResources[0].name)
        assertEquals("34 KB", detail.additionalResources[0].meta)
        assertEquals("$base/access/content/attachment/65024/Assignments/u1/Brief.pdf", detail.additionalResources[0].url)

        assertEquals(1, detail.submissionAttachments.size)
        assertEquals("Draft.docx", detail.submissionAttachments[0].name)
        assertEquals("12 KB", detail.submissionAttachments[0].meta)
        assertEquals("$base/access/content/attachment/65024/Assignments/u2/Draft.docx", detail.submissionAttachments[0].url)
        assertEquals("attach-42", detail.submissionAttachments[0].removeId)

        assertEquals("My draft text", detail.submissionText)
        assertTrue(detail.allowTextSubmission)
        assertTrue(detail.canSubmit)
        assertTrue(detail.actionErrors.isEmpty())

        val form = detail.submissionForm
        assertNotNull(form)
        form!!
        assertEquals("$base/portal/site/65024/tool/asn-uuid?panel=Main", form.actionUrl)
        assertEquals("x", form.fields["eventSubmit_doRead_add_submission_form"])
        assertEquals("${'$'}assignmentReference", form.fields["assignmentId"])
        assertEquals("1", form.fields["submissionFileCount"])
        assertEquals("csrf-token", form.csrfToken)
        assertTrue(form.hasTextarea)
        assertEquals("Assignment.view_submission_text", form.textareaName)
        assertEquals("My draft text", form.textareaValue)
        assertTrue(form.hasFileInput)
        assertFalse(form.isConfirmation)
    }

    @Test
    fun `parseAssignmentDetail keeps real anchor links inside instructions`() {
        val html = """
            <div class="portletBody">
              <h3>Lab Exercise 3 <span class="highlight"> - Not Started</span></h3>
              <div class="itemSummary">
                <div class="row"><div class="col"><div class="itemSummaryHeader">Title</div></div><div class="col"><div class="itemSummaryValue">Lab Exercise 3 - CSS Basics</div></div></div>
                <div class="row"><div class="col"><div class="itemSummaryHeader">Status</div></div><div class="col"><div class="itemSummaryValue">Not Started</div></div></div>
              </div>
              <h4>Instructions</h4>
              <p><a href="https://forms.gle/AbC123" target="_blank" rel="noopener">Questions here</a></p>
              <h4>Additional resources for assignment</h4>
              <p>No attachments yet</p>
            </div>
        """.trimIndent()

        val detail = SitesParser.parseAssignmentDetail(
            html = html,
            baseUrl = "$base/portal/site/65024/tool/asn-uuid?panel=Main",
            sourceUrl = "detail-url",
        )
        assertNotNull(detail)
        detail!!
        assertEquals("Questions here", detail.instructions)
        assertEquals(
            listOf(InstructionLink(text = "Questions here", url = "https://forms.gle/AbC123")),
            detail.instructionLinks,
        )
    }

    @Test
    fun `parseAssignmentDetail resolves relative instruction links and upgrades portal http links`() {
        val html = """
            <div class="portletBody">
              <h3>Lab 5 - Not Started</h3>
              <div class="itemSummary">
                <div class="row"><div class="col"><div class="itemSummaryHeader">Title</div></div><div class="col"><div class="itemSummaryValue">Lab 5</div></div></div>
              </div>
              <h4>Instructions</h4>
              <div class="instruction">
                <p>Download <a href="/access/content/attachment/65024/Assignments/q1/Questions.pdf">the questions</a> and read <a href="http://aumsam.amrita.edu/access/content/group/65024/brief.pdf">the brief</a>.</p>
                <p>Ignore <a href="javascript:void(0)">this</a> and <a href="mailto:teacher@amrita.edu">email</a>; see also www.example.org/help.</p>
              </div>
              <h4>Additional resources for assignment</h4>
            </div>
        """.trimIndent()

        val detail = SitesParser.parseAssignmentDetail(
            html = html,
            baseUrl = "$base/portal/site/65024/tool/asn-uuid?panel=Main",
            sourceUrl = "detail-url",
        )
        assertNotNull(detail)
        detail!!
        assertEquals(
            "Download the questions and read the brief. " +
                "Ignore this and email; see also www.example.org/help.",
            detail.instructions,
        )
        assertEquals(
            listOf(
                InstructionLink(
                    text = "the questions",
                    url = "$base/access/content/attachment/65024/Assignments/q1/Questions.pdf",
                ),
                InstructionLink(
                    text = "the brief",
                    url = "$base/access/content/group/65024/brief.pdf",
                ),
            ),
            detail.instructionLinks,
        )
    }

    @Test
    fun `parseAssignmentDetail keeps instruction links when instructions fall back to assignment text`() {
        val html = """
            <div class="portletBody">
              <h3>Lab 6 - Not Started</h3>
              <div class="itemSummary">
                <div class="row"><div class="col"><div class="itemSummaryHeader">Title</div></div><div class="col"><div class="itemSummaryValue">Lab 6</div></div></div>
              </div>
              <h4>Instructions</h4>
              <h4>Additional resources for assignment</h4>
              <h4>Assignment Text</h4>
              <p class="instruction">Read <a href="https://example.com/guide">the guide</a> first.</p>
            </div>
        """.trimIndent()

        val detail = SitesParser.parseAssignmentDetail(
            html = html,
            baseUrl = "$base/portal/site/65024/tool/asn-uuid?panel=Main",
            sourceUrl = "detail-url",
        )
        assertNotNull(detail)
        detail!!
        assertEquals("Read the guide first.", detail.instructions)
        assertEquals(
            listOf(InstructionLink(text = "the guide", url = "https://example.com/guide")),
            detail.instructionLinks,
        )
    }

    @Test
    fun `parseAssignmentDetail handles submitted summary table and submitted attachments`() {
        val html = """
            <div class="portletBody">
              <h3>Lab 3 - Submitted</h3>
              <table class="itemSummary">
                <tr><th>Title</th><td>Lab 3</td></tr>
                <tr><th>Student</th><td>Student Name</td></tr>
                <tr><th>Submitted Date</th><td>14 Dec 2026 6:37 PM</td></tr>
                <tr><th>Grade Scale</th><td>Letter</td></tr>
              </table>
              <h4>Instructions</h4>
              <h4>Additional resources for assignment</h4>
              <ul class="attachList">
                <li><a href="$base/access/content/attachment/65024/Assignments/r1/Template.docx">Template.docx</a><span class="textPanelFooter">(50 KB)</span></li>
              </ul>
              <h4>Submitted Attachments</h4>
              <div class="textPanel borderPanel">
                <ul class="attachList indnt1">
                  <li><a href="$base/access/content/attachment/65024/Assignments/u3/Answer.pdf">Answer.pdf</a><span class="textPanelFooter">(2 MB)</span></li>
                </ul>
              </div>
              <form action="$base/portal/site/65024/tool/asn-uuid?panel=Main" method="post">
                <input type="submit" name="eventSubmit_doCancel_view_grade" value="Back" />
              </form>
            </div>
        """.trimIndent()

        val detail = SitesParser.parseAssignmentDetail(
            html = html,
            baseUrl = "$base/portal/site/65024/tool/asn-uuid?submissionId=/assignment/s/65024/def",
            sourceUrl = "detail-url",
        )
        assertNotNull(detail)
        detail!!
        assertEquals("Lab 3", detail.title)
        assertEquals("Submitted", detail.status)
        assertEquals("14 Dec 2026 6:37 PM", detail.submittedDate)
        assertEquals("Student Name", detail.submittedBy)
        assertEquals("Letter", detail.gradeScale)
        assertEquals("", detail.instructions)
        assertEquals(1, detail.additionalResources.size)
        assertEquals("Template.docx", detail.additionalResources[0].name)
        assertEquals(1, detail.submissionAttachments.size)
        assertEquals("Answer.pdf", detail.submissionAttachments[0].name)
        assertEquals("2 MB", detail.submissionAttachments[0].meta)
        assertEquals("$base/access/content/attachment/65024/Assignments/u3/Answer.pdf", detail.submissionAttachments[0].url)
        assertFalse(detail.allowTextSubmission)
        assertFalse(detail.canSubmit)
        assertNull(detail.submissionForm)
    }

    @Test
    fun `parseSubmissionForm recognizes the confirmation form`() {
        val html = """
            <div class="portletBody">
              <h3>Submission Confirmation</h3>
              <div class="act sak-banner-warn">If you are ready to submit the completed assignment, click "Submit". Otherwise, click "Edit".</div>
              <table class="itemSummary">
                <tr><th>Title</th><td>Lab 4</td></tr>
                <tr><th>Due:</th><td>21 Dec 2026 10:50 PM</td></tr>
                <tr><th>Status</th><td>Draft - In progress</td></tr>
              </table>
              <form id="addSubmissionForm" name="addSubmissionForm" action="/portal/site/65024/tool/asn-uuid?panel=Main" method="post">
                <input type="hidden" name="assignmentId" value="/assignment/a/65024/abc" />
                <input type="hidden" name="eventSubmit_doRead_add_submission_form" value="x" />
                <input type="hidden" name="option" value="cancel" />
                <input type="hidden" name="sakai_csrf_token" value="confirm-token" />
                <input type="submit" name="post" value="Submit" />
                <input type="submit" name="revise" value="Edit" />
              </form>
            </div>
        """.trimIndent()

        val form = SitesParser.parseSubmissionForm(html, "$base/portal/site/65024/tool/asn-uuid?panel=Main")
        assertNotNull(form)
        form!!
        assertEquals("$base/portal/site/65024/tool/asn-uuid?panel=Main", form.actionUrl)
        assertEquals("/assignment/a/65024/abc", form.fields["assignmentId"])
        assertEquals("confirm-token", form.csrfToken)
        assertFalse(form.hasFileInput)
        assertFalse(form.hasTextarea)
        assertTrue(form.isConfirmation)
        assertTrue(SitesParser.parseActionErrors(html).isEmpty())
    }

    @Test
    fun `parseActionErrors ignores placeholder and modal messages but keeps real errors`() {
        val html = """
            <div class="sak-banner-error">Error removing image</div>
            <div class="sak-banner-error" id="upload-error">Error uploading image</div>
            <div class="modal"><div class="sak-banner-error">Are you sure you want to cancel?</div></div>
            <div class="sak-banner-warn">Don't forget to save or submit!</div>
            <div class="sak-banner-info">There are currently no assignments at this location.</div>
            <div class="sak-banner-error">The file is too large.</div>
            <div class="alertMessage">Please fix the highlighted fields.</div>
        """.trimIndent()

        assertEquals(
            listOf("The file is too large.", "Please fix the highlighted fields."),
            SitesParser.parseActionErrors(html),
        )
        assertTrue(SitesParser.parseActionErrors("<html><body></body></html>").isEmpty())
    }
}
